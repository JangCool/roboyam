package com.community.stock.service;

import com.community.emoticon.service.EmoticonGuard;
import com.community.media.service.ImageStorage;
import com.community.pointshop.service.AvatarLooks;
import com.community.stock.dto.request.StockChatStickerSendRequest;
import com.community.stock.dto.response.StockChatMessageView;
import com.community.stock.dto.response.StockChatSentView;
import com.community.stock.dto.response.StockChatStickerPinnedView;
import com.community.stock.dto.response.StockChatStickerRankView;
import com.community.stock.dto.response.StockChatStickersView;
import com.community.stock.entity.StockChatMessageEntity;
import com.community.stock.entity.StockChatStickerEntity;
import com.community.stock.entity.StockSettingsEntity;
import com.community.stock.exception.StockChatRateLimitException;
import com.community.stock.exception.StockChatRejectedException;
import com.community.stock.repository.master.StockChatMessageRepository;
import com.community.stock.repository.master.StockChatStickerRepository;
import com.community.stock.repository.master.StockChatStore;
import com.community.stock.repository.master.StockChatStore.StickerFavorite;
import com.community.stock.repository.master.StockChatStore.StickerTotal;
import com.community.stock.repository.master.StockSettingsRepository;
import com.community.zconfiguration.crypto.BlindIndex;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ErrorCode;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.message.MessageRef;
import com.community.zconfiguration.time.ServiceTime;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 채팅 스티커(stock-chat-sticker-contract) — 상품 목록 · 보내기 · 위 띠 · 순위. 스티커는 채팅 메시지 한 줄({@code stock_chat_messages} 의 {@code sticker_*} 칸, shared V354)이라
 * 기록 · 이전/이후 조회 · SSE {@code message} 이벤트 · 가리기/삭제 · 인용이 보통 메시지와 같은 길을 탄다.
 *
 * <p><b>보내기 검사 차례</b>(회원만 — 손님은 보안 설정에서 401):
 * <ol>
 *   <li>회원 쓰기 자격(보통 메시지와 같다 — {@link StockChatService#requireMemberWriter}: 401 · 403 {@code ACCOUNT_RESTRICTED} · 403 {@code BOARD_RESTRICTED}) → 채팅 강퇴 · 차단 403 {@code CHAT_RESTRICTED}.</li>
 *   <li>내용(400 {@code VALIDATION}): 켠 상품이 아님 {@code fields.stickerId} · 수량이 1 · 3 · 5 · 10 이 아님 {@code fields.qty} · 한 마디 {@value #MESSAGE_MAX}자 초과 {@code fields.message}.</li>
 *   <li>한 마디: 링크 400 {@code CHAT_LINK} → 가지지 않은 로보티콘 409 {@code EMOTICON_NOT_OWNED} → 홍보 낱말 400 {@code CHAT_BLOCKED_WORD}.</li>
 *   <li>간격 429 {@code CHAT_STICKER_TOO_FAST}(설정 {@code sendIntervalSec}, DB 의 그 회원 마지막 스티커 시각 — 서버 여러 대에서 같다. 보통 메시지 간격과 따로).</li>
 *   <li>트랜잭션: 작성자 잠금(보통 메시지와 같은 키) → 간격 다시 → 넣기 → 로보티콘 「사용함」 → {@code pg_notify}.</li>
 * </ol>
 * 포인트 차감은 없다(지금은 무료 — 결제 기능 때 이 트랜잭션 안에 넣는다). 보낸 메시지에 상품 이름 · 그림 · 가격 × 수량을 스냅숏으로 남긴다.
 */
@Service
public class StockChatStickerService {

    /** 수량 */
    static final Set<Integer> QTYS = Set.of(1, 3, 5, 10);
    /** 한 마디 글자 수(코드 포인트) */
    static final int MESSAGE_MAX = 30;
    /** 위 띠 최대 칩 수 */
    static final int PINNED_MAX = 20;
    /** 순위 줄 수 */
    static final int RANK_TOP = 10;
    /** 순위 계산을 서버 메모리에 두는 시간(🏆 를 여러 사람이 눌러도 몇 초에 한 번만 센다) */
    static final Duration RANK_TTL = Duration.ofSeconds(5);
    /** 위 띠 조회의 시각 하한 — 머무는 시간 설정의 최댓값(색인 범위) */
    static final Duration PIN_MAX = Duration.ofSeconds(3600);

    private static final Pattern SPACES = Pattern.compile("[\\p{Cntrl}\\s\\u00A0\\u2028\\u2029\\u3000\\uFEFF]+");

    /** 순위 기간 */
    public enum Period { DAY, WEEK, MONTH }

    private final StockChatStore store;
    private final StockChatMessageRepository messages;
    private final StockChatStickerRepository stickers;
    private final StockSettingsRepository settings;
    private final StockChatService chat;
    private final StockChatRestrictionService restrictions;
    private final StockChatViews views;
    private final EmoticonGuard emoticons;
    private final AvatarLooks avatarLooks;
    private final ImageStorage storage;
    private final BlindIndex index;
    private final SnowflakeIdGenerator ids;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final Map<String, Board> boards = new ConcurrentHashMap<>();

    public StockChatStickerService(StockChatStore store, StockChatMessageRepository messages, StockChatStickerRepository stickers, StockSettingsRepository settings,
                                   StockChatService chat, StockChatRestrictionService restrictions, StockChatViews views, EmoticonGuard emoticons, AvatarLooks avatarLooks,
                                   ImageStorage storage, BlindIndex index, SnowflakeIdGenerator ids, ObjectProvider<Clock> clocks, PlatformTransactionManager transactions) {
        this.store = store;
        this.messages = messages;
        this.stickers = stickers;
        this.settings = settings;
        this.chat = chat;
        this.restrictions = restrictions;
        this.views = views;
        this.emoticons = emoticons;
        this.avatarLooks = avatarLooks;
        this.storage = storage;
        this.index = index;
        this.ids = ids;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
        this.tx = new TransactionTemplate(transactions);
    }

    /** 켠 상품(순서대로) + 설정 + 로그인 회원의 다음 보낼 수 있는 시각 */
    @Transactional(readOnly = true)
    public StockChatStickersView list(Long userId) {
        StockSettingsEntity s = row();
        List<StockChatStickersView.Item> items = stickers.findByEnabledTrueOrderBySortOrderAscIdAsc().stream()
                .map(st -> new StockChatStickersView.Item(Long.toString(st.getId()), st.getName(), StockStickerImages.url(st.getImagePath(), storage), st.getPricePoints()))
                .toList();
        Instant next = null;
        if (userId != null) {
            Instant now = clock.instant();
            next = store.lastStickerAt(userId).map(last -> last.plusSeconds(s.getStickerSendIntervalSec())).filter(at -> at.isAfter(now)).orElse(null);
        }
        return new StockChatStickersView(items, s.getStickerSendIntervalSec(), s.getStickerPinSec(), next);
    }

    /** 보내기(검사 차례는 클래스 설명) — 만든 메시지(보통 메시지 응답 모양 + {@code sticker}, {@code mine} true) */
    public StockChatSentView send(Long userId, StockChatStickerSendRequest body, String ip) {
        if (userId == null) {
            throw new CommonException(ErrorCode.UNAUTHENTICATED);
        }
        chat.requireMemberWriter(userId);
        restrictions.requireCanWrite(userId, null); // 강퇴 · 영구 차단 403 CHAT_RESTRICTED
        StockSettingsEntity s = row();

        Map<String, MessageRef> fields = new LinkedHashMap<>();
        StockChatStickerEntity sticker = body == null ? null : enabledSticker(body.stickerId()).orElse(null);
        if (sticker == null) {
            fields.put("stickerId", new MessageRef("stock.sticker.invalid"));
        }
        Integer qty = body == null ? null : body.qty();
        if (qty == null || !QTYS.contains(qty)) {
            fields.put("qty", new MessageRef("stock.sticker.qty.invalid"));
        }
        String message = body == null ? null : normalize(body.message());
        if (message != null && message.codePointCount(0, message.length()) > MESSAGE_MAX) {
            fields.put("message", new MessageRef("stock.sticker.message.tooLong", MESSAGE_MAX));
        }
        if (!fields.isEmpty()) {
            throw new ValidationException(fields);
        }
        if (message != null) {
            if (StockChatHtml.hasLink(message)) {
                throw new StockChatRejectedException(StockChatRejectedException.LINK);
            }
            emoticons.requireOwned(userId, message);
            if (StockChatWords.find(message, StockChatWords.parse(s.getChatBlockedWords())).isPresent()) {
                throw new StockChatRejectedException(StockChatRejectedException.BLOCKED_WORD);
            }
        }
        int gap = s.getStickerSendIntervalSec();
        requireGap(store.lastStickerAt(userId), clock.instant(), gap); // 먼저 한 번(잠그기 전에)

        String ipHash = ip == null || ip.isBlank() || !index.isConfigured() ? null : index.hash(StockChatService.IP_PURPOSE, ip);
        String text = text(sticker.getName(), qty, message);
        String html = StockChatHtml.toHtml(List.of(new StockChatHtml.Run(text, false, null)));
        long id = ids.nextId();
        int pinSec = s.getStickerPinSec();
        long stickerId = sticker.getId();
        String name = sticker.getName();
        String image = sticker.getImagePath();
        int points = Math.multiplyExact(sticker.getPricePoints(), qty);
        tx.executeWithoutResult(st -> {
            Instant at = clock.instant();
            store.lockWriter("send:m:" + userId); // 보통 메시지 보내기와 같은 잠금 — 같은 회원의 동시 요청을 줄 세운다
            requireGap(store.lastStickerAt(userId), at, gap);
            StockChatMessageEntity row = StockChatMessageEntity.member(id, userId, null, html, text, null, ipHash, at)
                    .sticker(stickerId, name, image, qty, points, message, at.plusSeconds(pinSec));
            messages.persist(row);
            if (message != null) {
                emoticons.recordUse(userId, message);
            }
            store.notify("m:" + id);
        });
        StockChatMessageView view = chat.broadcast(id).map(b -> b.message().withMine(true))
                .orElseThrow(() -> new IllegalStateException("방금 넣은 스티커 메시지가 없다 id=" + id));
        return new StockChatSentView(view, null);
    }

    /** 지금 위 띠에 머무는 스티커 메시지 — 새것부터 {@value #PINNED_MAX} 줄 */
    @Transactional(readOnly = true)
    public StockChatStickerPinnedView pinned() {
        Instant now = clock.instant();
        List<StockChatStore.MessageRow> rows = store.pinnedStickers(now, now.minus(PIN_MAX), PINNED_MAX);
        List<StockChatMessageView> shown = views.views(rows, null, null);
        List<StockChatStickerPinnedView.Item> items = new ArrayList<>();
        for (StockChatMessageView v : shown) {
            if (v.sticker() != null) {
                items.add(new StockChatStickerPinnedView.Item(v.id(), v.nickname(), v.avatarUrl(), v.avatarStillUrl(), v.sticker(), v.createdAt()));
            }
        }
        return new StockChatStickerPinnedView(items);
    }

    /**
     * 순위 — 기간 안 가리지 않은 스티커 메시지의 회원별 합계. 1~10위 줄은 몇 초 동안 서버 메모리에 두고({@value #RANK_TOP}줄 · {@link #RANK_TTL}), 내 줄은 요청마다 붙인다.
     *
     * @param periodText DAY · WEEK · MONTH(없으면 DAY) — 그 밖은 400 {@code fields.period}
     */
    @Transactional(readOnly = true)
    public StockChatStickerRankView rank(String periodText, Long userId) {
        Period period = period(periodText);
        Instant now = clock.instant();
        LocalDate today = ServiceTime.today(clock);
        LocalDate start = switch (period) {
            case DAY -> today;
            case WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> today.withDayOfMonth(1);
        };
        LocalDate end = switch (period) {
            case DAY -> start.plusDays(1);
            case WEEK -> start.plusWeeks(1);
            case MONTH -> start.plusMonths(1);
        };
        Instant from = start.atStartOfDay(ServiceTime.ZONE).toInstant();
        Instant resetsAt = end.atStartOfDay(ServiceTime.ZONE).toInstant();
        Board board = board(period, from, now);

        StockChatStickerRankView.Member me = null;
        if (userId != null) {
            int at = -1;
            for (int i = 0; i < board.sorted().size(); i++) {
                if (board.sorted().get(i).authorId() == userId) {
                    at = i;
                    break;
                }
            }
            if (at >= 0) {
                int rank = at + 1;
                me = at < board.top().size() ? board.top().get(at) : members(List.of(board.sorted().get(at)), rank, from, board).getFirst();
            }
        }
        return new StockChatStickerRankView(period.name(), board.basis(), board.top(), board.sorted().size(), me, resetsAt);
    }

    // ── 안쪽 ──

    /** 한 기간의 계산 — 정렬한 모든 회원 합계 · 1~10위 줄 · 합계 기준 */
    private record Board(Instant from, Instant computedAt, List<StickerTotal> sorted, List<StockChatStickerRankView.Member> top, String basis) {
    }

    private Board board(Period period, Instant from, Instant now) {
        Board cached = boards.get(period.name());
        if (cached != null && cached.from().equals(from) && cached.computedAt().plus(RANK_TTL).isAfter(now)) {
            return cached;
        }
        List<StickerTotal> sorted = new ArrayList<>(store.stickerTotals(from));
        sorted.sort(Comparator.comparingLong(StickerTotal::points).reversed()
                .thenComparing(Comparator.comparingLong(StickerTotal::count).reversed())
                .thenComparing(StickerTotal::lastAt, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparingLong(StickerTotal::authorId));
        String basis = sorted.stream().anyMatch(t -> t.points() > 0) ? "POINTS" : "COUNT";
        Board partial = new Board(from, now, List.copyOf(sorted), List.of(), basis);
        List<StockChatStickerRankView.Member> top = members(sorted.subList(0, Math.min(RANK_TOP, sorted.size())), 1, from, partial);
        Board board = new Board(from, now, List.copyOf(sorted), top, basis);
        boards.put(period.name(), board);
        return board;
    }

    /** 합계 줄 → 화면 줄(닉네임 · 아바타 · 대표 상품 · 1위까지 남은 양). {@code firstRank} = 첫 줄의 순번 */
    private List<StockChatStickerRankView.Member> members(List<StickerTotal> totals, int firstRank, Instant from, Board board) {
        if (totals.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = new LinkedHashSet<>();
        totals.forEach(t -> userIds.add(t.authorId()));
        Map<Long, StockChatStore.Member> profiles = new HashMap<>();
        store.members(userIds).forEach(m -> profiles.put(m.userId(), m));
        Map<Long, String> images = new HashMap<>();
        for (Long id : userIds) {
            StockChatStore.Member m = profiles.get(id);
            images.put(id, m == null ? null : m.profileImage());
        }
        Map<Long, AvatarLooks.Look> avatars = avatarLooks.of(images);
        Map<Long, StickerFavorite> favorites = new HashMap<>();
        for (StickerFavorite f : store.stickerFavorites(from, userIds)) {
            favorites.merge(f.authorId(), f, (a, b) -> b.count() > a.count() || (b.count() == a.count() && b.lastAt().isAfter(a.lastAt())) ? b : a);
        }
        Map<Long, StockChatStickerEntity> products = new HashMap<>();
        stickers.findAllById(favorites.values().stream().map(StickerFavorite::stickerId).distinct().toList()).forEach(p -> products.put(p.getId(), p));
        StickerTotal first = board.sorted().isEmpty() ? null : board.sorted().getFirst();
        boolean byPoints = "POINTS".equals(board.basis());
        List<StockChatStickerRankView.Member> out = new ArrayList<>();
        int rank = firstRank;
        for (StickerTotal t : totals) {
            StockChatStore.Member m = profiles.get(t.authorId());
            AvatarLooks.Look look = avatars.get(t.authorId());
            StickerFavorite f = favorites.get(t.authorId());
            StockChatStickerEntity p = f == null ? null : products.get(f.stickerId());
            StockChatStickerRankView.Favorite favorite = p == null ? null
                    : new StockChatStickerRankView.Favorite(Long.toString(p.getId()), p.getName(), StockStickerImages.url(p.getImagePath(), storage));
            Long toFirst = null;
            if (rank > 1 && first != null) {
                long lead = byPoints ? first.points() - t.points() : first.count() - t.count();
                toFirst = Math.max(1, lead + 1);
            }
            out.add(new StockChatStickerRankView.Member(rank, Long.toString(t.authorId()), m == null ? "" : Objects.requireNonNullElse(m.nickname(), ""),
                    look == null ? null : look.url(), look == null ? null : look.stillUrl(), t.count(), t.points(), favorite, toFirst));
            rank++;
        }
        return out;
    }

    private Optional<StockChatStickerEntity> enabledSticker(String raw) {
        if (raw == null || !raw.strip().matches("\\d{1,19}")) {
            return Optional.empty();
        }
        long id;
        try {
            id = Long.parseLong(raw.strip());
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        return stickers.findById(id).filter(StockChatStickerEntity::isEnabled);
    }

    /** 「🎁 상품명 x3 한 마디」 — 스티커를 모르는 화면(홈 가젯 · 관리자 목록)에도 한 줄로 보이게 */
    static String text(String name, int qty, String message) {
        StringBuilder sb = new StringBuilder("🎁 ").append(name);
        if (qty > 1) {
            sb.append(" x").append(qty);
        }
        if (message != null) {
            sb.append(' ').append(message);
        }
        return sb.toString();
    }

    /** 한 마디 정리 — 줄바꿈 · 제어 글자 · 겹친 공백을 한 칸으로, 앞뒤 공백을 뗀다. 비면 null */
    static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String s = SPACES.matcher(raw).replaceAll(" ").strip();
        return s.isEmpty() ? null : s;
    }

    private static Period period(String text) {
        if (text == null || text.isBlank()) {
            return Period.DAY;
        }
        try {
            return Period.valueOf(text.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ValidationException.of("period", new MessageRef("stock.sticker.period.invalid"));
        }
    }

    private static void requireGap(Optional<Instant> last, Instant now, int gapSeconds) {
        long wait = StockChatRules.sendWaitMillis(last.orElse(null), now, gapSeconds);
        if (wait > 0) {
            throw StockChatRateLimitException.stickerTooFast(StockChatRules.ceilSeconds(wait));
        }
    }

    private StockSettingsEntity row() {
        return settings.findById(StockSettingsEntity.ID).orElseThrow(() -> new IllegalStateException("stock_settings 한 줄이 없다(V300)"));
    }
}
