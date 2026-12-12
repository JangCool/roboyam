package com.community.stock.service;

import com.community.audit.dto.AuditActions;
import com.community.audit.dto.AuditEvent;
import com.community.audit.entity.AuditResult;
import com.community.audit.service.AuditLogService;
import com.community.media.service.ImageStorage;
import com.community.operator.repository.master.OperatorRepository;
import com.community.stock.dto.StockAdminView;
import com.community.stock.entity.StockChatMessageEntity;
import com.community.stock.entity.StockChatRestrictionEntity;
import com.community.stock.exception.StockAdminNotFoundException;
import com.community.stock.repository.master.StockChatMessageRepository;
import com.community.stock.repository.master.StockChatRestrictionRepository;
import com.community.stock.repository.master.StockChatRestrictionStore;
import com.community.stock.repository.master.StockChatStore;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 주식 채팅 관리(stock-page-contract 「3차 실시간 채팅 서버」 — 관리자 서버, 보기 {@code site.read} · 가리기 {@code site.manage}).
 *
 * <ul>
 *   <li>최근 메시지 목록 — 새것부터, 작성자 · IP 해시(원본 IP 없음) · 가림 사유·운영자·시각 포함. {@code before} = 앞 쪽의 {@code nextBefore}.</li>
 *   <li>가리기 — 내용·이미지를 비우고({@link StockChatMessageEntity#hide}) 붙은 이미지 줄을 지운 뒤 {@code pg_notify}(공개 사이트 서버들이 {@code hidden} 이벤트를 보낸다),
 *       커밋 뒤 이미지 파일을 지운다. 되돌리기 없음. 이미 가렸으면 그대로(감사 · 알림 없음). 감사 {@code STOCK_CHAT_HIDE}(대상 STOCK/{@code chat:<ID>}, 사유).</li>
 *   <li>강퇴 · 차단(shared V332 — 공개 사이트에서 운영진 · 주식 게시판 스텝이 건다) 목록 · 해제 — 해제는 {@code lifted_at} 을 채우고 {@code pg_notify(r:<ID>)}(공개 사이트 서버가 대상 연결에
 *       {@code unrestricted} 를 보낸다). 이미 풀렸으면 그대로(감사 · 알림 없음). 감사 {@code STOCK_CHAT_UNRESTRICT}(대상 STOCK/{@code chat-restriction:<ID>}).</li>
 * </ul>
 */
@Service
public class StockChatAdminService {

    private static final Logger log = LoggerFactory.getLogger(StockChatAdminService.class);

    static final int SIZE_DEFAULT = 50;
    static final int SIZE_MAX = 100;
    static final int REASON_MAX = 200;
    static final int RESTRICTION_MAX = 500;

    private final StockChatStore store;
    private final StockChatMessageRepository messages;
    private final OperatorRepository operators;
    private final ImageStorage storage;
    private final AuditLogService audit;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final StockChatRestrictionStore restrictions;
    private final StockChatRestrictionRepository restrictionRows;

    public StockChatAdminService(StockChatStore store, StockChatMessageRepository messages, OperatorRepository operators, ImageStorage storage, AuditLogService audit,
                                 ObjectProvider<Clock> clocks, PlatformTransactionManager transactions,
                                 StockChatRestrictionStore restrictions, StockChatRestrictionRepository restrictionRows) {
        this.restrictions = restrictions;
        this.restrictionRows = restrictionRows;
        this.store = store;
        this.messages = messages;
        this.operators = operators;
        this.storage = storage;
        this.audit = audit;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
        this.tx = new TransactionTemplate(transactions);
    }

    /** 최근 메시지 — 틀린 {@code before} 400 {@code fields.before}, 모르는 ID 면 빈 쪽 · {@code size} 기본 {@value #SIZE_DEFAULT} · 최대 {@value #SIZE_MAX} */
    public StockAdminView.ChatPage list(String before, Integer size) {
        int limit = size == null || size <= 0 ? SIZE_DEFAULT : Math.min(size, SIZE_MAX);
        Instant at = null;
        Long id = null;
        if (before != null && !before.isBlank()) {
            if (!before.strip().matches("\\d{1,19}")) {
                throw ValidationException.of("before", new MessageRef("stock.chat.cursor.invalid"));
            }
            id = Long.parseLong(before.strip());
            Optional<Instant> found = store.createdAt(id);
            if (found.isEmpty()) {
                return new StockAdminView.ChatPage(List.of(), null);
            }
            at = found.get();
        }
        List<StockChatStore.AdminRow> rows = store.adminPage(at, id, limit + 1);
        boolean more = rows.size() > limit;
        List<StockChatStore.AdminRow> page = rows.subList(0, Math.min(rows.size(), limit));
        Map<Long, String> names = operatorNames(page);
        List<StockAdminView.ChatMessage> items = page.stream().map(r -> view(r, names)).toList();
        return new StockAdminView.ChatPage(items, more && !items.isEmpty() ? items.getLast().id() : null);
    }

    /** 가리기 — 없는 ID 404 {@code STOCK_CHAT_NOT_FOUND}, 사유 {@value #REASON_MAX}자 초과 400 {@code fields.reason} */
    public StockAdminView.ChatMessage hide(long id, StockAdminView.ChatHideRequest body, long operatorId, String ip) {
        String reason = body == null || body.reason() == null || body.reason().isBlank() ? null : body.reason().strip();
        if (reason != null && reason.length() > REASON_MAX) {
            throw ValidationException.of("reason", new MessageRef("stock.admin.chat.reason.tooLong", REASON_MAX));
        }
        String imageKey = tx.execute(st -> {
            StockChatMessageEntity m = messages.findWithLockById(id).orElseThrow(() -> new StockAdminNotFoundException(StockAdminNotFoundException.CHAT));
            Long imageId = m.getImageId();
            if (!m.hide(reason, operatorId, clock.instant())) {
                return null; // 이미 가렸다
            }
            messages.update(m);
            String key = null;
            if (imageId != null) {
                key = store.imageKey(imageId).orElse(null);
                store.deleteImage(imageId);
            }
            AuditEvent event = AuditEvent.byOperator(operatorId, ip, AuditActions.STOCK_CHAT_HIDE, AuditResult.SUCCESS).target(StockAdminService.AUDIT_TARGET, "chat:" + id)
                    .with("image", imageId != null);
            audit.record(reason == null ? event : event.with("reason", reason));
            store.notify("h:" + id);
            return key;
        });
        if (imageKey != null) {
            try {
                storage.delete(imageKey);
            } catch (RuntimeException e) {
                log.warn("가린 주식 채팅 메시지의 이미지 파일을 지우지 못했다 messageId={}", id);
            }
        }
        StockChatStore.AdminRow row = store.adminOne(id).orElseThrow(() -> new StockAdminNotFoundException(StockAdminNotFoundException.CHAT));
        return view(row, operatorNames(List.of(row)));
    }

    /** 지금 유효한 강퇴 · 차단 — 새것부터 {@value #RESTRICTION_MAX} 줄까지 */
    public StockAdminView.ChatRestrictionList restrictions() {
        return new StockAdminView.ChatRestrictionList(restrictions.activeList(clock.instant(), RESTRICTION_MAX).stream().map(StockChatAdminService::restrictionView).toList());
    }

    /** 강퇴 · 차단 풀기 — 없는 ID 404 {@code STOCK_CHAT_RESTRICTION_NOT_FOUND}. 이미 풀었으면 그대로(감사 · 알림 없음). 끝 시각이 지난 강퇴도 풀린 것으로 적는다 */
    public StockAdminView.ChatRestriction lift(long id, long operatorId, String ip) {
        tx.executeWithoutResult(st -> {
            StockChatRestrictionEntity r = restrictionRows.findWithLockById(id)
                    .orElseThrow(() -> new StockAdminNotFoundException(StockAdminNotFoundException.CHAT_RESTRICTION));
            Instant now = clock.instant();
            boolean wasActive = r.activeAt(now);
            if (!r.lift(operatorId, now)) {
                return; // 이미 풀었다
            }
            restrictionRows.update(r);
            audit.record(AuditEvent.byOperator(operatorId, ip, AuditActions.STOCK_CHAT_UNRESTRICT, AuditResult.SUCCESS)
                    .target(StockAdminService.AUDIT_TARGET, "chat-restriction:" + id).with("kind", r.getKind())
                    .with("until", r.getEndsAt() == null ? null : r.getEndsAt().toString())
                    .with("target", r.getUserId() != null ? "member:" + r.getUserId() : "guest:" + r.getGuestCode()).with("wasActive", wasActive));
            if (wasActive) {
                store.notify("r:" + id);
            }
        });
        return restrictions.adminOne(id).map(StockChatAdminService::restrictionView)
                .orElseThrow(() -> new StockAdminNotFoundException(StockAdminNotFoundException.CHAT_RESTRICTION));
    }

    private static StockAdminView.ChatRestriction restrictionView(StockChatRestrictionStore.AdminRow a) {
        StockChatRestrictionEntity r = a.row();
        boolean member = r.getUserId() != null;
        return new StockAdminView.ChatRestriction(Long.toString(r.getId()), member ? "MEMBER" : "GUEST", member ? Long.toString(r.getUserId()) : null, member ? a.nickname() : null,
                r.getGuestCode(), r.getGuestIp(), r.getIpHash(), r.getKind(), r.getEndsAt(), Long.toString(r.getCreatedBy()), a.createdByNickname(), r.getCreatedAt(),
                r.getUpdatedAt(), r.getMessageId() == null ? null : Long.toString(r.getMessageId()), r.getLiftedAt());
    }

    private Map<Long, String> operatorNames(List<StockChatStore.AdminRow> rows) {
        List<Long> ids = rows.stream().map(StockChatStore.AdminRow::hiddenBy).filter(Objects::nonNull).distinct().toList();
        Map<Long, String> out = new HashMap<>();
        if (!ids.isEmpty()) {
            operators.findAllById(ids).forEach(o -> out.put(o.getId(), o.getOperatorName()));
        }
        return out;
    }

    private StockAdminView.ChatMessage view(StockChatStore.AdminRow a, Map<Long, String> names) {
        StockChatStore.MessageRow r = a.message();
        boolean member = r.authorId() != null;
        return new StockAdminView.ChatMessage(Long.toString(r.id()), member ? Long.toString(r.authorId()) : null, member ? r.nickname() : null, member ? r.level() : null,
                r.guestId(), r.guestCode(), r.stockKey(), r.html(), r.text(), r.imageKey() == null ? null : storage.publicUrl(r.imageKey()), r.hidden(), a.hiddenReason(),
                a.hiddenBy() == null ? null : names.get(a.hiddenBy()), a.hiddenAt(), a.ipHash(), r.createdAt());
    }
}
