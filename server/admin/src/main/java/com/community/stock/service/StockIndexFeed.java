package com.community.stock.service;

import com.community.aimember.entity.AiNewsSourceKind;
import com.community.aimember.service.AiNewsBreakingWriter;
import com.community.aimember.service.AiNewsCollector;
import com.community.aimember.service.AiNewsFeeds;
import com.community.stock.entity.StockChatIndexPostEntity;
import com.community.stock.entity.StockChatMessageEntity;
import com.community.stock.repository.master.StockChatMessageRepository;
import com.community.stock.repository.master.StockChatStore;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 주식 채팅 지수 소식 한 바퀴(사용자 2026-12-16 「이대로 개발해」) — 관리자 서버의 {@code StockIndexFeedScheduler} 가 1분마다 부른다(api 에는 예약이 없다).
 * 연합뉴스 증권 피드(market.xml)에서 지수 줄(코스피 · 코스닥 개장 · 장종료, 뉴욕증시 마감 — {@link StockIndexHeadlines})을 골라 채팅방에 인용 카드
 * ({@link StockChatMessageEntity#QUOTE_INDEX})로 올린다.
 *
 * <ul>
 *   <li>피드 받기는 뉴스 수집과 같은 길({@link AiNewsCollector#fetchFeed} — 시간 제한 · User-Agent · 크기 제한, 트랜잭션 밖). 앞에서부터 {@value #ITEMS}개.</li>
 *   <li>발행 시각이 {@value #FRESH_MINUTES}분보다 오래됐거나 없는 항목은 올리지 않는다(처음 켤 때 지난 줄이 몰려 올라가지 않게). 오래된 것부터 본다 — 같은 종류 · 날짜면 먼저 온 것.</li>
 *   <li>종류 키 · 한국 날짜마다 한 번만 — {@code stock_chat_index_posts} PK 를 메시지 넣기와 같은 트랜잭션에서 {@code ON CONFLICT DO NOTHING} 으로 잡는다(서버 여러 대 · 다시 띄워도).</li>
 *   <li>글쓴이 = 속보 글을 쓰는 「속보 계정」 AI 회원({@link AiNewsBreakingWriter#reporterUserId}). 못 찾으면 올리지 않고 경고 로그(같은 일로는 한 번).</li>
 *   <li>메시지는 글자 없이 카드만 — 제목 = 기사 제목, 출처 = 「{@value #SOURCE}」, 주소 = 기사 원문, 색 = {@link StockIndexHeadlines#tone}. 회원 보내기 규칙(간격 · 금칙어 · 하루 제한)은
 *       적용하지 않는다(시스템 글). 넣은 트랜잭션에서 {@code pg_notify(m:<ID>)} — 공개 사이트 서버들이 SSE 로 바로 보낸다.</li>
 * </ul>
 */
@Service
public class StockIndexFeed {

    private static final Logger log = LoggerFactory.getLogger(StockIndexFeed.class);

    /** 상시 작업 키({@code worker_heartbeats} · {@code worker_switches} · 잠금) */
    public static final String WORKER_KEY = "stock-index-feed";
    static final String SOURCE = "연합뉴스";
    /** 피드에서 읽는 최대 항목 수(앞쪽 = 최신 — 장 마감 무렵 표 기사가 몰려도 지수 줄을 놓치지 않게 넉넉히) */
    static final int ITEMS = 60;
    /** 이보다 오래 전에 나온 기사는 올리지 않는다 */
    static final int FRESH_MINUTES = 30;
    static final int TITLE_MAX = 300;
    static final int URL_MAX = 500;

    /** 올릴 후보 하나 */
    record Candidate(StockIndexHeadlines.Kind kind, LocalDate tradeDate, AiNewsFeeds.FeedItem item) {
    }

    private final AiNewsCollector collector;
    private final AiNewsBreakingWriter reporter;
    private final StockChatStore store;
    private final StockChatMessageRepository messages;
    private final SnowflakeIdGenerator ids;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final String feedUrl;
    /** 글쓴이를 못 찾았다고 마지막으로 경고한 후보(같은 일로 바퀴마다 경고하지 않게) */
    private volatile String warnedFor;

    public StockIndexFeed(AiNewsCollector collector, AiNewsBreakingWriter reporter, StockChatStore store, StockChatMessageRepository messages, SnowflakeIdGenerator ids,
                          PlatformTransactionManager transactions, ObjectProvider<Clock> clocks,
                          @Value("${irobit.stock.index-feed-url:https://www.yna.co.kr/rss/market.xml}") String feedUrl) {
        this.collector = collector;
        this.reporter = reporter;
        this.store = store;
        this.messages = messages;
        this.ids = ids;
        this.tx = new TransactionTemplate(transactions);
        this.clock = clocks.getIfUnique(Clock::systemUTC);
        this.feedUrl = feedUrl;
    }

    /** 한 바퀴 — 올린 카드 수 */
    public int runOnce() {
        AiNewsCollector.Fetched fetched = collector.fetchFeed(feedUrl, AiNewsSourceKind.RSS, SOURCE, false, ITEMS);
        if (fetched.error() != null) {
            log.warn("지수 소식 피드 받기 실패 사유={}", fetched.error());
            return 0;
        }
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        List<Candidate> candidates = candidates(fetched.items(), now);
        if (candidates.isEmpty()) {
            return 0;
        }
        Set<StockChatIndexPostEntity.Key> posted = store.indexPosted(candidates.stream().map(Candidate::tradeDate).distinct().toList());
        List<Candidate> todo = candidates.stream().filter(c -> !posted.contains(new StockChatIndexPostEntity.Key(c.kind().name(), c.tradeDate()))).toList();
        if (todo.isEmpty()) {
            return 0;
        }
        Optional<Long> author = reporter.reporterUserId();
        if (author.isEmpty()) {
            String what = todo.get(0).kind() + "@" + todo.get(0).tradeDate();
            if (!what.equals(warnedFor)) {
                warnedFor = what;
                log.warn("지수 소식을 올릴 글쓴이(AI 회원 설정 「속보 계정」)가 없어 올리지 않았다 후보={}", what);
            }
            return 0;
        }
        warnedFor = null;
        int added = 0;
        for (Candidate c : todo) {
            if (post(c, author.get())) {
                added++;
                log.info("주식 채팅 지수 카드 올림 종류={} 날짜={}", c.kind(), c.tradeDate());
            }
        }
        return added;
    }

    /** 피드 항목 → 올릴 후보(순수) — 지수 줄 · {@value #FRESH_MINUTES}분 안 · 종류와 날짜마다 먼저 나온 것 하나, 오래된 것부터 */
    static List<Candidate> candidates(List<AiNewsFeeds.FeedItem> items, Instant now) {
        Instant fresh = now.minus(Duration.ofMinutes(FRESH_MINUTES));
        List<AiNewsFeeds.FeedItem> sorted = new ArrayList<>(items.stream()
                .filter(i -> i.publishedAt() != null && !i.publishedAt().isBefore(fresh) && i.link().length() <= URL_MAX).toList());
        sorted.sort(Comparator.comparing(AiNewsFeeds.FeedItem::publishedAt));
        Map<String, Candidate> out = new LinkedHashMap<>();
        for (AiNewsFeeds.FeedItem it : sorted) {
            StockIndexHeadlines.Kind kind = StockIndexHeadlines.classify(it.title(), it.publishedAt());
            if (kind != null) {
                LocalDate day = StockIndexHeadlines.tradeDate(it.publishedAt());
                out.putIfAbsent(kind.name() + "|" + day, new Candidate(kind, day, it));
            }
        }
        return List.copyOf(out.values());
    }

    /** 기록 잡기 + 메시지 넣기 + 알림(한 트랜잭션) — 이미 올렸으면 false */
    private boolean post(Candidate c, long authorId) {
        long id = ids.nextId();
        String title = cut(c.item().title().strip());
        Boolean done = tx.execute(status -> {
            Instant at = clock.instant().truncatedTo(ChronoUnit.MICROS);
            if (!store.claimIndexPost(c.kind().name(), c.tradeDate(), id, title, at)) {
                return false;
            }
            StockChatMessageEntity row = StockChatMessageEntity.member(id, authorId, null, "", "", null, null, at)
                    .quote(StockChatMessageEntity.QUOTE_INDEX, c.kind().name(), title, SOURCE, c.item().link(), StockIndexHeadlines.tone(title), null);
            messages.persist(row);
            store.notify("m:" + id);
            return true;
        });
        return Boolean.TRUE.equals(done);
    }

    private static String cut(String s) {
        return s.length() > TITLE_MAX ? s.substring(0, TITLE_MAX) : s;
    }
}
