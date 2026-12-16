package com.community.stock.service;

import com.community.audit.dto.AuditActions;
import com.community.audit.dto.AuditEvent;
import com.community.audit.entity.AuditResult;
import com.community.audit.service.AuditLogService;
import com.community.board.dto.BoardActor;
import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.EffectiveBoard;
import com.community.board.entity.BoardStaffEntity;
import com.community.board.repository.master.BoardStaffRepository;
import com.community.board.service.BoardActorResolver;
import com.community.board.service.BoardCatalog;
import com.community.operator.service.OperatorMemberAccountService;
import com.community.stock.dto.request.StockChatRestrictRequest;
import com.community.stock.dto.response.StockChatRestrictResultView;
import com.community.stock.dto.response.StockChatRestrictionView;
import com.community.stock.dto.response.StockChatView;
import com.community.stock.entity.StockChatMessageEntity;
import com.community.stock.entity.StockChatRestrictionEntity;
import com.community.stock.entity.StockSettingsEntity;
import com.community.stock.exception.StockChatRestrictException;
import com.community.stock.exception.StockChatRestrictedException;
import com.community.stock.repository.master.StockChatMessageRepository;
import com.community.stock.repository.master.StockChatRestrictionRepository;
import com.community.stock.repository.master.StockChatRestrictionStore;
import com.community.stock.repository.master.StockChatStore;
import com.community.stock.repository.master.StockSettingsRepository;
import com.community.zconfiguration.crypto.BlindIndex;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ErrorCode;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.message.MessageRef;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 주식 채팅 강퇴 · 영구 차단(stock-page-contract 「채팅 강퇴·차단」, 사용자 2026-12-13).
 *
 * <ul>
 *   <li><b>권한</b>: 강퇴 = 운영진(힘이 살아 있는 운영자 회원 계정 — {@link OperatorMemberAccountService#isActiveOperatorAccount}) + 주식 게시판(이야기 {@code stock} ·
 *       정보 게시판(설정) · 강좌 {@code stock-lecture} · 멘탈회복센터 1층(설정 {@code rest_board_slugs}, 사용자 2026-12-16))의 매니저·스텝({@link BoardActor#staffOf}). 영구 차단 = 운영진만. 정지 · 탈퇴 진행 회원은 둘 다 못 한다.</li>
 *   <li><b>대상</b>: 메시지 ID 로 정한다 — 회원 메시지면 그 회원 ID, 손님 메시지면 그 메시지의 IP 해시({@code stock_chat_messages.ip_hash}, 손님 코드는 기준이 아니다).
 *       대상이 운영자와 이어진 회원이거나 주식 게시판 매니저·스텝이면 403 {@code CHAT_RESTRICT_PROTECTED}(자기 자신도 여기에 걸린다).</li>
 *   <li><b>다시 막기</b>: 대상 잠금 아래에서 유효한 줄이 있으면 더 긴 쪽으로만 고친다(영구 차단 &gt; 강퇴, 강퇴끼리는 끝 시각이 늦은 쪽). 바뀌었을 때만 감사
 *       {@code STOCK_CHAT_RESTRICT}(행위자 회원) · 알림 {@code r:<제한 ID>}(받은 서버가 대상의 SSE 연결에 {@code restriction} 이벤트를 보낸다).</li>
 *   <li><b>판단</b>: 늘 DB(api 서버 여러 대) — 보내기 · 이미지 올리기마다 부분 색인 조회 한 번.</li>
 * </ul>
 */
@Service
public class StockChatRestrictionService {

    static final String AUDIT_TARGET = "STOCK";
    static final Set<Integer> KICK_MINUTES = Set.of(10, 60, 1440);

    private final StockChatRestrictionStore restrictions;
    private final StockChatRestrictionRepository rows;
    private final StockChatMessageRepository messages;
    private final StockChatStore store;
    private final StockSettingsRepository settings;
    private final BoardActorResolver actors;
    private final BoardCatalog catalog;
    private final BoardStaffRepository boardStaff;
    private final OperatorMemberAccountService operatorAccounts;
    private final AuditLogService audit;
    private final BlindIndex index;
    private final SnowflakeIdGenerator ids;
    private final Clock clock;
    private final TransactionTemplate tx;

    public StockChatRestrictionService(StockChatRestrictionStore restrictions, StockChatRestrictionRepository rows, StockChatMessageRepository messages, StockChatStore store,
                                       StockSettingsRepository settings, BoardActorResolver actors, BoardCatalog catalog, BoardStaffRepository boardStaff,
                                       OperatorMemberAccountService operatorAccounts, AuditLogService audit, BlindIndex index, SnowflakeIdGenerator ids,
                                       ObjectProvider<Clock> clocks, PlatformTransactionManager transactions) {
        this.restrictions = restrictions;
        this.rows = rows;
        this.messages = messages;
        this.store = store;
        this.settings = settings;
        this.actors = actors;
        this.catalog = catalog;
        this.boardStaff = boardStaff;
        this.operatorAccounts = operatorAccounts;
        this.audit = audit;
        this.index = index;
        this.ids = ids;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
        this.tx = new TransactionTemplate(transactions);
    }

    /** 요청 IP 의 해시 — 채팅 메시지에 적는 값과 같은 방식(BlindIndex, 용도 {@code stock.chat.ip}). IP 가 없거나 키가 없으면 null */
    public String ipHash(String ip) {
        return ip == null || ip.isBlank() || !index.isConfigured() ? null : index.hash(StockChatService.IP_PURPOSE, ip);
    }

    /** 지금 걸린 쓰기 제한 — 회원은 회원 ID, 손님은 IP 해시(없으면 빈 값) */
    public Optional<StockChatRestrictionView> current(Long userId, String ipHash) {
        Instant now = clock.instant();
        Optional<StockChatRestrictionEntity> row = userId != null ? restrictions.activeForMember(userId, now)
                : ipHash == null ? Optional.empty() : restrictions.activeForGuest(ipHash, now);
        return row.map(StockChatRestrictionService::view);
    }

    /** 쓰기(메시지 · 이미지) 전에 — 막혀 있으면 403 {@code CHAT_RESTRICTED}({@code chatRestriction} 에 종류 · 끝 시각) */
    public void requireCanWrite(Long userId, String ipHash) {
        Optional<StockChatRestrictionView> found = current(userId, ipHash);
        if (found.isPresent()) {
            throw new StockChatRestrictedException(found.get());
        }
    }

    /** 첫 조회의 {@code me} — 내 제한 상태 · 강퇴 · 차단 가능 여부 */
    public StockChatView.Me me(Long userId, String ipHash) {
        StockChatRestrictionView restriction = current(userId, ipHash).orElse(null);
        if (userId == null) {
            return new StockChatView.Me(restriction, false, false, false);
        }
        Powers p = powers(userId);
        return new StockChatView.Me(restriction, p.canKick(), p.canBan(), p.canBan());
    }

    /**
     * 남의 채팅 메시지를 지울 수 있다(stock-page-contract 「채팅 메시지 삭제」) — 영구 차단과 같은 기준: 힘이 살아 있는 운영자 회원 계정, 정지 · 탈퇴 진행이면 아니다.
     * 주식 게시판 스텝은 지울 수 없다.
     */
    public boolean canDeleteAny(Long userId) {
        return userId != null && powers(userId).canBan();
    }

    /**
     * 강퇴 · 영구 차단 — 검사 차례: 회원 아님 401 → 종류 · 기간 400({@code fields.kind} · {@code fields.minutes}) → 권한 없음 403 {@code FORBIDDEN} →
     * 메시지 없음 404 {@code STOCK_CHAT_NOT_FOUND} → 보호 대상 403 {@code CHAT_RESTRICT_PROTECTED} → 손님인데 IP 해시 없음 409 {@code CHAT_RESTRICT_NO_IP}.
     */
    public StockChatRestrictResultView restrict(Long actorId, String messageIdText, StockChatRestrictRequest body, String ip) {
        if (actorId == null) {
            throw new CommonException(ErrorCode.UNAUTHENTICATED);
        }
        String kind = body == null || body.kind() == null ? null : body.kind().strip().toUpperCase(java.util.Locale.ROOT);
        if (!StockChatRestrictionEntity.KICK.equals(kind) && !StockChatRestrictionEntity.BAN.equals(kind)) {
            throw ValidationException.of("kind", new MessageRef("stock.chat.restrict.kind.invalid"));
        }
        boolean kick = StockChatRestrictionEntity.KICK.equals(kind);
        Integer minutes = kick ? body.minutes() : null;
        if (kick && (minutes == null || !KICK_MINUTES.contains(minutes))) {
            throw ValidationException.of("minutes", new MessageRef("stock.chat.restrict.minutes.invalid"));
        }
        Powers p = powers(actorId);
        if (kick ? !p.canKick() : !p.canBan()) {
            throw new CommonException(ErrorCode.FORBIDDEN);
        }
        Long messageId = parseId(messageIdText);
        StockChatMessageEntity m = (messageId == null ? Optional.<StockChatMessageEntity>empty() : messages.findById(messageId))
                .orElseThrow(StockChatRestrictException::messageNotFound);
        Long targetUser = m.getAuthorId();
        if (targetUser != null) {
            if (isProtected(targetUser, p.stockBoardIds())) {
                throw StockChatRestrictException.protectedTarget();
            }
        } else if (m.getIpHash() == null) {
            throw StockChatRestrictException.noIp();
        }
        String targetIp = targetUser == null ? m.getIpHash() : null;
        String role = p.operator() ? "OPERATOR" : "STAFF";

        return tx.execute(st -> {
            Instant now = clock.instant();
            Instant endsAt = kick ? now.plus(Duration.ofMinutes(minutes)) : null;
            store.lockWriter(targetUser != null ? "restrict:m:" + targetUser : "restrict:g:" + targetIp);
            Optional<StockChatRestrictionEntity> existing = targetUser != null ? restrictions.activeForMember(targetUser, now) : restrictions.activeForGuest(targetIp, now);
            StockChatRestrictionEntity row;
            boolean changed;
            boolean extended = existing.isPresent();
            if (existing.isPresent()) {
                row = existing.get();
                changed = row.extend(kind, endsAt, actorId, m.getId(), now);
                if (changed) {
                    rows.update(row);
                }
            } else {
                long id = ids.nextId();
                row = targetUser != null ? StockChatRestrictionEntity.member(id, targetUser, kind, endsAt, actorId, m.getId(), now)
                        : StockChatRestrictionEntity.guest(id, targetIp, m.getGuestCode(), m.getGuestIp(), kind, endsAt, actorId, m.getId(), now);
                rows.persist(row);
                changed = true;
            }
            if (changed) {
                audit.record(AuditEvent.byMember(actorId, ip, AuditActions.STOCK_CHAT_RESTRICT, AuditResult.SUCCESS).target(AUDIT_TARGET, "chat-restriction:" + row.getId())
                        .with("kind", row.getKind()).with("minutes", minutes).with("until", row.getEndsAt() == null ? null : row.getEndsAt().toString())
                        .with("messageId", Long.toString(m.getId())).with("target", targetUser != null ? "member:" + targetUser : "guest:" + m.getGuestCode())
                        .with("role", role).with("extended", extended));
                store.notify("r:" + row.getId());
            }
            return new StockChatRestrictResultView(Long.toString(row.getId()), row.getKind(), row.getEndsAt(), changed);
        });
    }

    /** SSE 로 알릴 대상 — 회원 ID 또는 손님 IP 해시와, 그 대상의 지금 제한(풀렸으면 null) */
    public record Notice(Long userId, String ipHash, StockChatRestrictionView restriction) {
    }

    /** 알림 {@code r:<제한 ID>} 를 받은 서버가 — 그 제한의 대상과 대상의 지금 상태(새로 막음 · 늘림 · 관리자 해제 모두) */
    public Optional<Notice> notice(long restrictionId) {
        return tx.execute(st -> rows.findById(restrictionId)
                .map(r -> new Notice(r.getUserId(), r.getIpHash(), current(r.getUserId(), r.getUserId() == null ? r.getIpHash() : null).orElse(null))));
    }

    // ── 안쪽 ──

    /** 누르는 사람의 힘 — 운영진 · 주식 게시판 매니저·스텝(정지 · 탈퇴 진행이면 둘 다 없음) */
    private record Powers(boolean operator, boolean staff, Set<Long> stockBoardIds) {

        boolean canKick() {
            return operator || staff;
        }

        boolean canBan() {
            return operator;
        }
    }

    private Powers powers(long userId) {
        BoardCatalogSnapshot snapshot = catalog.snapshot();
        Set<Long> boards = stockBoardIds(snapshot);
        BoardActor actor = actors.resolve(userId, snapshot);
        if (actor.guest() || actor.restricted()) {
            return new Powers(false, false, boards);
        }
        boolean operator = operatorAccounts.isActiveOperatorAccount(userId);
        boolean staff = boards.stream().anyMatch(actor::staffOf);
        return new Powers(operator, staff, boards);
    }

    /** 대상 보호 — 운영자와 이어진 회원(힘과 상관없이) · 주식 게시판 매니저·스텝 */
    private boolean isProtected(long userId, Set<Long> stockBoardIds) {
        if (operatorAccounts.isLinked(userId)) {
            return true;
        }
        return boardStaff.findByUserId(userId).stream().map(BoardStaffEntity::getBoardId).anyMatch(stockBoardIds::contains);
    }

    /** 주식 페이지가 쓰는 게시판 — 이야기({@code stock}) · 정보 게시판(설정 {@code info_board_slug}) · 강좌({@code stock-lecture}) · 멘탈회복센터 1층(설정 {@code rest_board_slugs}). 2층(영상 등)은 일반 게시판이라 넣지 않는다 */
    private Set<Long> stockBoardIds(BoardCatalogSnapshot snapshot) {
        StockSettingsEntity s = settings.findById(StockSettingsEntity.ID).orElse(null);
        String info = s == null ? null : s.getInfoBoardSlug();
        String rest = s == null ? null : s.getRestBoardSlugs();
        List<String> slugs = new ArrayList<>(List.of(StockCommunityService.TALK_SLUG, StockCommunityService.LECTURE_SLUG));
        if (info != null) {
            slugs.add(info);
        }
        if (rest != null) {
            slugs.addAll(Arrays.asList(rest.split(",")));
        }
        Set<Long> out = new HashSet<>();
        for (String slug : slugs) {
            if (slug != null && !slug.isBlank()) {
                snapshot.board(slug.strip()).map(EffectiveBoard::id).ifPresent(out::add);
            }
        }
        return out;
    }

    private static StockChatRestrictionView view(StockChatRestrictionEntity r) {
        return new StockChatRestrictionView(r.getKind(), r.getEndsAt());
    }

    private static Long parseId(String raw) {
        if (raw == null || !raw.strip().matches("\\d{1,19}")) {
            return null;
        }
        try {
            return Long.parseLong(raw.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
