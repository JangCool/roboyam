package com.community.stock.service;

import com.community.board.dto.BoardActor;
import com.community.board.exception.BoardWriteBlockedException;
import com.community.board.service.AuthorViews;
import com.community.board.service.BoardAccessPolicy;
import com.community.board.service.BoardActorResolver;
import com.community.board.service.BoardCatalog;
import com.community.captcha.CaptchaVerifier;
import com.community.emoticon.service.EmoticonGuard;
import com.community.permission.entity.MemberPermission;
import com.community.stock.dto.request.StockChatSendRequest;
import com.community.stock.dto.response.StockChatMessageView;
import com.community.stock.dto.response.StockChatPageView;
import com.community.stock.dto.response.StockChatView;
import com.community.stock.entity.StockChatImageEntity;
import com.community.stock.entity.StockChatMessageEntity;
import com.community.stock.entity.StockSettingsEntity;
import com.community.stock.exception.StockChatForbiddenException;
import com.community.stock.exception.StockChatRateLimitException;
import com.community.stock.exception.StockChatRejectedException;
import com.community.stock.repository.master.StockChatImageRepository;
import com.community.stock.repository.master.StockChatMessageRepository;
import com.community.stock.repository.master.StockChatStore;
import com.community.stock.repository.master.StockChatStore.MessageRow;
import com.community.stock.repository.master.StockSettingsRepository;
import com.community.zconfiguration.crypto.BlindIndex;
import com.community.zconfiguration.crypto.DataPurpose;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ErrorCode;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.message.MessageRef;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 주식 페이지 실시간 채팅(stock-page-contract 「3차 실시간 채팅 서버」) — 읽기(첫 조회 · before · after)와 보내기. 실시간 전달은 {@link StockChatHub}(SSE) +
 * {@link StockChatListener}(LISTEN) 가 맡고, 이 서비스는 보내기 트랜잭션 안에서 {@code pg_notify} 만 한다(커밋될 때만 나간다).
 *
 * <p><b>보내기 검사 차례</b>(오류 코드가 화면 계약):
 * <ol>
 *   <li>회원: 탈퇴·없어짐 401 → 정지·탈퇴 진행(기존 쓰기 제재 — 게시판 글쓰기와 같은 {@link BoardActorResolver} 판정) 403 {@code ACCOUNT_RESTRICTED} →
 *       회원 역할에 댓글 쓰기 권한 없음 403 {@code BOARD_RESTRICTED} → 채팅 강퇴 · 영구 차단 403 {@code CHAT_RESTRICTED}({@link StockChatRestrictionService}, 회원 ID).
 *       비회원: 쓰기 꺼짐 403 {@code CHAT_GUEST_DISABLED} → 채팅 강퇴 · 영구 차단 403 {@code CHAT_RESTRICTED}(IP 해시) → 브라우저 ID 꼴 400 {@code fields.guestId} → 이미지 403 {@code CHAT_IMAGE_MEMBER_ONLY} →
 *       통과 기록이 없는데 토큰 없음 400 {@code CAPTCHA_REQUIRED}.</li>
 *   <li>내용(400 {@code VALIDATION}): 서버 정화({@link StockChatHtml}) 뒤 글자도 이미지도 없음 {@code fields.html} · 보이는 글자 200자 초과 {@code fields.html} ·
 *       로보티콘 21개 이상 {@code fields.html} · 인용 대상이 없거나 볼 수 없음 {@code fields.quote}({@link StockChatQuotes}) · 이미지가 없거나 남의 것·이미 붙음·하루 지남 {@code fields.imageId} · 꺼졌거나 없는 종목(켜진 시세 항목도, 상장 중인 국내 상장사 {@code kr:종목코드} 도 아님 — {@link StockChatStockService#selectable}) {@code fields.stockKey}.</li>
 *   <li>링크 400 {@code CHAT_LINK} → 가지지 않은 팩의 로보티콘(비회원은 모든 로보티콘) 409 {@code EMOTICON_NOT_OWNED} → 홍보 낱말 400 {@code CHAT_BLOCKED_WORD}.</li>
 *   <li>간격 429 {@code CHAT_TOO_FAST}(회원 3초 · 비회원 5초, DB 의 마지막 시각 — 비회원은 같은 브라우저 ID 또는 같은 IP 해시) → 비회원 자동입력 방지 확인(트랜잭션 밖,
 *       기존 비회원 글쓰기와 같은 {@link CaptchaVerifier} — 거절 400 {@code fields.captchaToken}).</li>
 *   <li>트랜잭션: 작성자 잠금 → 간격 다시 → 넣기 → 이미지 붙이기(조건부) → 로보티콘 「사용함」 → {@code pg_notify}.</li>
 * </ol>
 */
@Service
public class StockChatService {

    /** IP 해시 용도(BlindIndex HMAC — 원본 IP 를 두지 않는다) */
    static final DataPurpose IP_PURPOSE = DataPurpose.of("stock.chat.ip");

    private final StockChatStore store;
    private final StockChatMessageRepository messages;
    private final StockChatImageRepository images;
    private final StockSettingsRepository settings;
    private final StockChatStockService stocks;
    private final StockChatViews views;
    private final StockChatQuotes quotes;
    private final BoardActorResolver actors;
    private final BoardCatalog catalog;
    private final EmoticonGuard emoticons;
    private final CaptchaVerifier captcha;
    private final BlindIndex index;
    private final SnowflakeIdGenerator ids;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final StockChatRestrictionService restrictions;

    public StockChatService(StockChatStore store, StockChatMessageRepository messages, StockChatImageRepository images, StockSettingsRepository settings,
                            StockChatStockService stocks, StockChatViews views, StockChatQuotes quotes, BoardActorResolver actors, BoardCatalog catalog, EmoticonGuard emoticons,
                            CaptchaVerifier captcha, BlindIndex index, SnowflakeIdGenerator ids, ObjectProvider<Clock> clocks, PlatformTransactionManager transactions,
                            StockChatRestrictionService restrictions) {
        this.restrictions = restrictions;
        this.store = store;
        this.messages = messages;
        this.images = images;
        this.settings = settings;
        this.stocks = stocks;
        this.views = views;
        this.quotes = quotes;
        this.actors = actors;
        this.catalog = catalog;
        this.emoticons = emoticons;
        this.captcha = captcha;
        this.index = index;
        this.ids = ids;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
        this.tx = new TransactionTemplate(transactions);
    }

    /** 보내기 결과 — 보낸 메시지(받는 사람 = 보낸 사람이라 {@code mine} true) · 이번에 자동입력 방지를 통과했는가(부르는 쪽이 통과 기록을 세션에 둔다) */
    public record Sent(StockChatMessageView message, boolean guestVerifiedNow) {
    }

    /** SSE 로 보낼 메시지 — 받는 사람 기준 {@code mine} 은 {@link StockChatViews#mine} 으로 */
    public record Broadcast(StockChatMessageView message, Long authorId, String guestId) {
    }

    /**
     * 첫 조회 — 최근 {@value StockChatRules#PAGE} 줄(오래된 차례) · 접속 수 · 최근 24시간 종목 태그 · 설정.
     *
     * @param guestId          비회원 브라우저 ID(선택 — {@code mine} 판단에만, 꼴이 틀리면 없는 것으로)
     * @param guestPassUntil   세션의 자동입력 방지 통과 끝 시각(없으면 null)
     * @param ip               요청 IP — 손님의 강퇴·차단 상태(IP 해시로 본다)
     */
    @Transactional(readOnly = true)
    public StockChatView first(Long userId, String guestId, Instant guestPassUntil, String ip) {
        Instant now = clock.instant();
        StockSettingsEntity s = row();
        List<MessageRow> rows = store.latest(StockChatRules.PAGE + 1);
        boolean hasMore = rows.size() > StockChatRules.PAGE;
        List<MessageRow> page = oldestFirst(rows.subList(0, Math.min(rows.size(), StockChatRules.PAGE)));
        String viewerGuest = userId == null && StockChatRules.validGuestId(guestId) ? guestId : null;
        List<String> tagged = store.taggedSince(now.minus(StockChatRules.STOCKS_WINDOW), StockChatRules.STOCKS_MAX);
        StockChatView.ImageLimit limit = new StockChatView.ImageLimit(s.isChatImageLimitEnabled(), s.getChatImageWindowMinutes(), s.getChatImageCount());
        List<Instant> used = userId == null ? List.of() : store.imageTimes(userId, now.minusSeconds(s.getChatImageWindowMinutes() * 60L));
        Instant pass = userId == null && guestPassUntil != null && guestPassUntil.isAfter(now) ? guestPassUntil : null;
        return new StockChatView(store.onlineTotal(now.minus(StockChatRules.PRESENCE_WINDOW)), List.copyOf(views.stocks(tagged).values()),
                views.views(page, userId, viewerGuest), hasMore, new StockChatView.Settings(s.isChatGuestWriteEnabled(), pass, limit, used),
                restrictions.me(userId, userId == null ? restrictions.ipHash(ip) : null));
    }

    /** 이전 메시지 — {@code before} 앞의 한 쪽(오래된 차례). 모르는 ID 면 빈 쪽 */
    @Transactional(readOnly = true)
    public StockChatPageView before(String before, Long userId, String guestId) {
        long id = parseId("before", before);
        Optional<Instant> at = store.createdAt(id);
        if (at.isEmpty()) {
            return new StockChatPageView(List.of(), false, List.of());
        }
        List<MessageRow> rows = store.before(at.get(), id, StockChatRules.PAGE + 1);
        boolean hasMore = rows.size() > StockChatRules.PAGE;
        List<MessageRow> page = oldestFirst(rows.subList(0, Math.min(rows.size(), StockChatRules.PAGE)));
        return new StockChatPageView(views.views(page, userId, viewer(userId, guestId)), hasMore, List.of());
    }

    /**
     * 빠진 새 메시지 — 기준 메시지 시각 − 10초부터 {@value StockChatRules#AFTER_MAX} 줄(겹쳐 준다 — 화면이 ID 로 거른다), 넘으면 {@code hasMore}.
     * 그 구간(같은 시각부터) 운영자가 가린 ID 도 함께. 모르는 ID(정리됨 · 틀린 값)면 빈 쪽 + {@code hasMore}(화면이 첫 조회를 다시).
     */
    @Transactional(readOnly = true)
    public StockChatPageView after(String after, Long userId, String guestId) {
        long id = parseId("after", after);
        Optional<Instant> at = store.createdAt(id);
        if (at.isEmpty()) {
            return new StockChatPageView(List.of(), true, List.of());
        }
        Instant from = at.get().minus(StockChatRules.AFTER_OVERLAP);
        List<MessageRow> rows = store.since(from, StockChatRules.AFTER_MAX + 1);
        boolean hasMore = rows.size() > StockChatRules.AFTER_MAX;
        List<MessageRow> page = rows.subList(0, Math.min(rows.size(), StockChatRules.AFTER_MAX));
        List<StockChatStore.HiddenRow> hiddenRows = store.hiddenRowsSince(from, StockChatRules.HIDDEN_MAX);
        List<String> hidden = hiddenRows.stream().map(h -> Long.toString(h.id())).toList();
        Map<String, String> hiddenBy = new LinkedHashMap<>();
        hiddenRows.forEach(h -> hiddenBy.put(Long.toString(h.id()), h.hiddenBy()));
        return new StockChatPageView(views.views(page, userId, viewer(userId, guestId)), hasMore, hidden, hiddenBy);
    }

    /** SSE {@code hidden} 이벤트의 가린 쪽({@code AUTHOR} · {@code STAFF}) — 줄이 없으면(그사이 정리됨) {@code STAFF} */
    @Transactional(readOnly = true)
    public String hiddenBy(long id) {
        return store.publicHiddenBy(id).orElse(StockChatMessageEntity.HIDDEN_STAFF);
    }

    /**
     * 화면이 채팅을 떠났다(연결 번호 — 사용자 2026-12-12 「나간 사람은 바로 빠지게」). 서버 여러 대 가운데 그 연결을 가진 서버가 받도록 알림({@code l:<번호>})으로 보낸다 —
     * 받은 서버가 연결을 닫고, 그 사람의 마지막 연결이었으면 접속 줄을 지운다({@code StockChatListener}). 모양이 틀리면 조용히 무시한다(나가는 화면은 답을 보지 않는다).
     */
    @Transactional
    public void leave(String connection) {
        if (StockChatRules.validConnection(connection)) {
            store.notify("l:" + connection);
        }
    }

    /**
     * 채팅 창이 보이기 시작했다(참여) · 가려졌다(받기만) — 사용자 2026-12-12 「채팅방 참여할 때만 세야지」. 나감 알림처럼 그 연결을 가진 서버가 받도록
     * 알림({@code a:<번호>} · {@code p:<번호>})으로 보낸다. 모양이 틀리면 조용히 무시한다.
     */
    @Transactional
    public void setActive(String connection, boolean active) {
        if (StockChatRules.validConnection(connection)) {
            store.notify((active ? "a:" : "p:") + connection);
        }
    }

    /** 지금 접속 수(최근 60초 안에 적힌 사람 수 — V324, 탭·연결 수가 아니다) */
    @Transactional(readOnly = true)
    public int online() {
        return store.onlineTotal(clock.instant().minus(StockChatRules.PRESENCE_WINDOW));
    }

    /** SSE 로 보낼 메시지 한 줄(없으면 빈 값 — 그사이 정리됨) */
    @Transactional(readOnly = true)
    public Optional<Broadcast> broadcast(long id) {
        return store.one(id).map(r -> new Broadcast(views.views(List.of(r), null, null).getFirst(), r.authorId(), r.guestId()));
    }

    /**
     * 보내기(검사 차례는 클래스 설명).
     *
     * @param userId      로그인한 회원(비회원 null)
     * @param guestPassed 비회원의 자동입력 방지 통과 기록(세션, 1시간)이 살아 있다
     * @param ip          요청한 사람의 IP(해시로만 저장)
     */
    public Sent send(Long userId, StockChatSendRequest body, boolean guestPassed, String ip) {
        if (body == null) {
            throw ValidationException.of("html", new MessageRef("stock.chat.html.required"));
        }
        StockSettingsEntity s = settings.findById(StockSettingsEntity.ID).orElseThrow(StockChatService::missingSettings);
        String guestId = null;
        String ipHash = ip == null || ip.isBlank() || !index.isConfigured() ? null : index.hash(IP_PURPOSE, ip);
        if (userId != null) {
            requireMemberWriter(userId);
            restrictions.requireCanWrite(userId, null); // 강퇴 · 영구 차단(회원 ID 기준) 403 CHAT_RESTRICTED
        } else {
            if (!s.isChatGuestWriteEnabled()) {
                throw new StockChatForbiddenException(StockChatForbiddenException.GUEST_DISABLED);
            }
            restrictions.requireCanWrite(null, ipHash); // 강퇴 · 영구 차단(손님 IP 해시 기준) 403 CHAT_RESTRICTED
            if (!StockChatRules.validGuestId(body.guestId())) {
                throw ValidationException.of("guestId", new MessageRef("stock.chat.guestId.invalid"));
            }
            guestId = body.guestId();
            if (present(body.imageId())) {
                throw new StockChatForbiddenException(StockChatForbiddenException.IMAGE_MEMBER_ONLY);
            }
            if (!guestPassed && !present(body.captchaToken())) {
                throw new StockChatRejectedException(StockChatRejectedException.CAPTCHA_REQUIRED);
            }
        }

        Instant now = clock.instant();
        Map<String, MessageRef> fields = new LinkedHashMap<>();
        String raw = body.html() == null ? "" : body.html();
        List<StockChatHtml.Run> runs = List.of();
        if (raw.length() > StockChatHtml.RAW_MAX) {
            fields.put("html", new MessageRef("stock.chat.html.tooLong", StockChatHtml.TEXT_MAX));
        } else {
            runs = StockChatHtml.runs(raw);
        }
        String text = StockChatHtml.plain(runs);
        String html = StockChatHtml.toHtml(runs);
        Long imageId = null;
        if (userId != null && present(body.imageId())) {
            imageId = attachable(body.imageId(), userId, now);
            if (imageId == null) {
                fields.put("imageId", new MessageRef("stock.chat.image.gone"));
            }
        }
        StockChatStore.Quote quote = null;
        if (present(body.quote())) {
            quote = quotes.resolve(body.quote(), now).orElse(null);
            if (quote == null) {
                fields.put("quote", new MessageRef("stock.chat.quote.invalid"));
            }
        }
        if (!fields.containsKey("html") && text.isEmpty() && imageId == null && quote == null && !fields.containsKey("imageId") && !fields.containsKey("quote")) {
            fields.put("html", new MessageRef("stock.chat.html.required"));
        }
        if (!fields.containsKey("html") && StockChatHtml.length(text) > StockChatHtml.TEXT_MAX) {
            fields.put("html", new MessageRef("stock.chat.html.tooLong", StockChatHtml.TEXT_MAX));
        }
        EmoticonGuard.countInto(text, "html", fields);
        String stockKey = present(body.stockKey()) ? body.stockKey().strip() : null;
        if (stockKey != null && !stocks.selectable(stockKey)) {
            fields.put("stockKey", new MessageRef("stock.chat.stockKey.invalid"));
        }
        if (!fields.isEmpty()) {
            throw new ValidationException(fields);
        }
        if (StockChatHtml.hasLink(text)) {
            throw new StockChatRejectedException(StockChatRejectedException.LINK);
        }
        emoticons.requireOwned(userId, text);
        if (StockChatWords.find(text, StockChatWords.parse(s.getChatBlockedWords())).isPresent()) {
            throw new StockChatRejectedException(StockChatRejectedException.BLOCKED_WORD);
        }
        int gap = userId != null ? StockChatRules.MEMBER_GAP_SECONDS : StockChatRules.GUEST_GAP_SECONDS;
        requireGap(store.lastAt(userId, guestId, ipHash), now, gap); // 먼저 한 번(자동입력 방지 토큰을 쓰기 전에)

        boolean verifiedNow = false;
        if (userId == null && !guestPassed) {
            CaptchaVerifier.Outcome outcome = captcha.outcome(body.captchaToken(), ip);
            if (outcome != CaptchaVerifier.Outcome.PASSED) {
                throw ValidationException.of("captchaToken", new MessageRef(outcome.messageKey()));
            }
            verifiedNow = true;
        }

        long id = ids.nextId();
        String gid = guestId;
        Long img = imageId;
        StockChatStore.Quote q = quote;
        tx.executeWithoutResult(st -> {
            Instant at = clock.instant();
            store.lockWriter(userId != null ? "send:m:" + userId : "send:g:" + gid);
            requireGap(store.lastAt(userId, gid, ipHash), at, gap);
            StockChatMessageEntity row = userId != null ? StockChatMessageEntity.member(id, userId, stockKey, html, text, img, ipHash, at)
                    : StockChatMessageEntity.guest(id, gid, AuthorViews.maskIp(ip), stockKey, html, text, ipHash, at);
            if (q != null) {
                row.quote(q.kind(), q.ref(), q.title(), q.source(), q.url(), q.tone(), q.chart());
            }
            messages.persist(row);
            if (img != null && store.attachImage(img, userId, id, at.minus(StockChatRules.IMAGE_ATTACH_WINDOW)) != 1) {
                throw ValidationException.of("imageId", new MessageRef("stock.chat.image.gone"));
            }
            emoticons.recordUse(userId, text);
            store.notify("m:" + id);
        });
        StockChatMessageView view = broadcast(id).map(b -> b.message().withMine(true)).orElseThrow(() -> new IllegalStateException("방금 넣은 채팅 줄이 없다 id=" + id));
        return new Sent(view, verifiedNow);
    }

    /** 인용 미리 보기(입력 줄 위 카드) — 보내기와 같은 확인, 못 찾으면 빈 값 */
    @Transactional(readOnly = true)
    public Optional<StockChatMessageView.Quote> quote(String ref) {
        return quotes.resolve(ref, clock.instant()).map(StockChatViews::of);
    }

    /** 회원 쓰기 자격 — 게시판 글쓰기와 같은 판정 재료({@link BoardActorResolver}): 없어짐 401 · 정지·탈퇴 진행 403 · 회원 역할에 댓글 쓰기 권한 없음 403 */
    void requireMemberWriter(long userId) {
        BoardActor actor = actors.resolve(userId, catalog.snapshot());
        if (actor.guest()) {
            throw new CommonException(ErrorCode.UNAUTHENTICATED);
        }
        if (actor.restricted()) {
            throw new BoardWriteBlockedException(BoardAccessPolicy.ACCOUNT_RESTRICTED);
        }
        if (!actor.can(MemberPermission.COMMENT_WRITE.code())) {
            throw new BoardWriteBlockedException(BoardAccessPolicy.BOARD_RESTRICTED);
        }
    }

    /** 회원의 채팅 강퇴 · 영구 차단 — 막혀 있으면 403 {@code CHAT_RESTRICTED}(이미지 올리기가 쓴다) */
    void requireMemberNotRestricted(long userId) {
        restrictions.requireCanWrite(userId, null);
    }

    /** 붙일 수 있는 이미지 ID — 이 회원이 하루 안에 올렸고 아직 안 붙은 것. 아니면 null */
    private Long attachable(String raw, long userId, Instant now) {
        Long id = parseLongOrNull(raw);
        if (id == null) {
            return null;
        }
        Optional<StockChatImageEntity> image = images.findById(id);
        return image.filter(i -> i.getUserId() == userId && i.getMessageId() == null && !i.getCreatedAt().isBefore(now.minus(StockChatRules.IMAGE_ATTACH_WINDOW)))
                .map(StockChatImageEntity::getId).orElse(null);
    }

    private static void requireGap(Optional<Instant> last, Instant now, int gapSeconds) {
        long wait = StockChatRules.sendWaitMillis(last.orElse(null), now, gapSeconds);
        if (wait > 0) {
            throw StockChatRateLimitException.tooFast(gapSeconds, StockChatRules.ceilSeconds(wait));
        }
    }

    private StockSettingsEntity row() {
        return settings.findById(StockSettingsEntity.ID).orElseThrow(StockChatService::missingSettings);
    }

    private static IllegalStateException missingSettings() {
        return new IllegalStateException("stock_settings 한 줄이 없다(V300)");
    }

    private static String viewer(Long userId, String guestId) {
        return userId == null && StockChatRules.validGuestId(guestId) ? guestId : null;
    }

    private static List<MessageRow> oldestFirst(List<MessageRow> newestFirst) {
        List<MessageRow> out = new ArrayList<>(newestFirst);
        Collections.reverse(out);
        return out;
    }

    private static long parseId(String field, String raw) {
        Long id = parseLongOrNull(raw);
        if (id == null) {
            throw ValidationException.of(field, new MessageRef("stock.chat.cursor.invalid"));
        }
        return id;
    }

    private static Long parseLongOrNull(String raw) {
        if (raw == null || !raw.strip().matches("\\d{1,19}")) {
            return null;
        }
        try {
            return Long.parseLong(raw.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean present(String s) {
        return s != null && !s.isBlank();
    }
}
