package com.community.stock.service;

import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.BoardCatalog;
import com.community.post.dto.PostRowData;
import com.community.post.repository.master.PostFeedRepositoryQDSL;
import com.community.post.service.PostTagStore;
import com.community.stock.dto.response.StockBoardView;
import com.community.stock.dto.response.StockNightView;
import com.community.stock.dto.response.StockSentimentView;
import com.community.stock.dto.response.StockVoteView;
import com.community.stock.entity.StockChatMessageEntity;
import com.community.stock.repository.master.StockChatStore.Quote;
import com.community.stock.repository.master.StockDisclosureStore;
import com.community.stock.repository.master.StockEventStore;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * 「채팅에 인용」 대상 확인(사용자 2026-12-09 — 야선지지 뉴스의 「채팅에 인용」처럼). 화면이 보내는 참조 글자는 아래 중 하나다.
 * <ul>
 *   <li>{@code post:글ID} — 누구나 볼 수 있는 글만(사이트 인기글과 같은 거름 {@link PostFeedRepositoryQDSL#visibleRows} — 지움·임시저장·숨김·비밀글·비공개 소모임 글 빠짐,
 *       19금 글 · 켜지지 않았거나 성인 전용인 게시판의 글도 뺀다). 출처 = 게시판 이름, 주소 = {@code /posts/{id}}.</li>
 *   <li>{@code dart:접수번호} — admin 배치가 모은 공시(보관 기간 안). 출처 = 회사 이름, 주소 = DART 원문.</li>
 *   <li>{@code event:일정ID} — 경제 일정(숨긴 줄 제외). 제목 = 일정 이름, 출처 = 날짜·시각(KST)·나라.</li>
 *   <li>{@code market:시세키} — 시세판에 지금 값이 있는 항목(확인 중·값 없음이면 못 찾음). {@code night} · {@code day} — 코스피200 야간 · 주간 추정. 제목 = 이름 · 값 · 등락률(서버가 가진 값 — 화면이 보낸 숫자를 믿지 않는다), 출처 = 보낸 시각(KST).</li>
 *   <li>{@code fg:KR} · {@code fg:COIN} — 공포·탐욕 지수(코스피 자체 산출 · 코인). 제목 = 대상 · 값 · 단계, 출처 = 기준 날짜.</li>
 *   <li>{@code vote:투표ID} — 오늘의 투표(오늘 것만). 제목 = 질문, 출처 = 날짜.</li>
 * </ul>
 * 글 · 공시 밖의 인용(사용자 2026-12-09 「경제 일정 · 인기글 · 공포탐욕 · 지수 · 오늘의 투표도」)은 주소가 {@code /stock}(이 화면)이다.
 * 제목은 보낼 때 그대로 적어 둔다(나중에 글 제목이 바뀌어도 그때의 제목). 못 찾으면 빈 값 — 부르는 쪽이 {@code fields.quote} 로 막는다.
 */
@Component
public class StockChatQuotes {

    public static final String POST = "POST";
    public static final String DISCLOSURE = "DISCLOSURE";
    public static final String EVENT = "EVENT";
    public static final String MARKET = "MARKET";
    public static final String FEAR_GREED = "FEARGREED";
    public static final String VOTE = "VOTE";
    /**
     * 지수 소식(V357) — 회원이 보내는 인용이 아니라 관리자 서버의 상시 작업 {@code stock-index-feed} 가 쓰는 카드(글자 없음). 참조 글자로는 고를 수 없다.
     * 주소 = 연합뉴스 기사 원문(바깥 주소), 출처 = 「연합뉴스」, 색 = RED(오름) · BLUE(내림) · GRAY.
     */
    public static final String INDEX = StockChatMessageEntity.QUOTE_INDEX;
    static final String STOCK_URL = "/stock";
    /** 인용 카드 색 — 대상의 뱃지 색(null = 기본 주 색) */
    static final String RED = "RED";
    static final String AMBER = "AMBER";
    static final String BLUE = "BLUE";
    static final String GRAY = "GRAY";
    /** 라이브 뉴스의 「속보」 태그(화면 UtilStock.BREAKING_TAG 와 같은 글자) */
    static final String BREAKING_TAG = "속보";
    /** 인용 카드 차트에 싣는 선 값 최대 수 */
    static final int CHART_POINTS = 60;
    private static final tools.jackson.databind.json.JsonMapper JSON = tools.jackson.databind.json.JsonMapper.builder().build();
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("M/d HH:mm").withZone(StockSessions.KST);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("M/d");
    static final int TITLE_MAX = 300;
    static final int SOURCE_MAX = 100;
    static final String DART_URL = "https://dart.fss.or.kr/dsaf001/main.do?rcpNo=";

    private final PostFeedRepositoryQDSL feeds;
    private final BoardCatalog catalog;
    private final StockDisclosureStore disclosures;
    private final StockEventStore events;
    private final StockBoardService board;
    private final StockNightService night;
    private final StockSentimentService sentiment;
    private final StockVoteService votes;
    private final PostTagStore tags;

    public StockChatQuotes(PostFeedRepositoryQDSL feeds, BoardCatalog catalog, StockDisclosureStore disclosures, StockEventStore events, StockBoardService board,
                           StockNightService night, StockSentimentService sentiment, StockVoteService votes, PostTagStore tags) {
        this.feeds = feeds;
        this.catalog = catalog;
        this.disclosures = disclosures;
        this.events = events;
        this.board = board;
        this.night = night;
        this.sentiment = sentiment;
        this.votes = votes;
        this.tags = tags;
    }

    /** 참조 글자 → 인용(못 찾거나 꼴이 틀리면 빈 값) */
    public Optional<Quote> resolve(String ref, Instant now) {
        if (ref == null) {
            return Optional.empty();
        }
        String r = ref.strip();
        if (r.matches("post:\\d{1,19}")) {
            return post(Long.parseLong(r.substring(5)), now);
        }
        if (r.matches("dart:\\d{14}")) {
            return disclosure(r.substring(5));
        }
        if (r.matches("event:\\d{1,19}")) {
            return event(Long.parseLong(r.substring(6)));
        }
        if (r.matches("market:[A-Za-z0-9._^=-]{1,32}")) {
            return market(r.substring(7), now);
        }
        if (r.equals("night")) {
            return session(night.night(), "코스피200 야간 추정 ", now);
        }
        if (r.equals("day")) {
            return session(night.day(), "코스피200 주간 ", now);
        }
        if (r.equals("fg:KR") || r.equals("fg:COIN")) {
            return fearGreed(r.substring(3));
        }
        if (r.matches("vote:\\d{1,19}")) {
            return vote(r.substring(5));
        }
        return Optional.empty();
    }

    private Optional<Quote> post(long id, Instant now) {
        List<PostRowData> rows = feeds.visibleRows(List.of(id), false, now);
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        PostRowData row = rows.getFirst();
        if (Boolean.TRUE.equals(row.adult()) || row.groupId() != null || row.title() == null || row.title().isBlank()) {
            return Optional.empty();
        }
        BoardCatalogSnapshot snapshot = catalog.snapshot();
        Optional<EffectiveBoard> board = snapshot.board(row.boardId()).filter(b -> b.active() && !b.adultOnly());
        // 색 — 라이브 뉴스 칩과 같게: 「속보」 태그 빨강 · 말머리 주황 · 그 밖 기본
        String tone = tags.of(List.of(id)).getOrDefault(id, List.of()).contains(BREAKING_TAG) ? RED : row.prefixId() != null ? AMBER : null;
        return board.map(b -> new Quote(POST, Long.toString(id), cut(row.title().strip(), TITLE_MAX), cut(b.name(), SOURCE_MAX), "/posts/" + id, tone, null));
    }

    private Optional<Quote> disclosure(String rcpNo) {
        return disclosures.one(rcpNo).map(d -> new Quote(DISCLOSURE, rcpNo, cut(d.getReportNm().strip(), TITLE_MAX), cut(d.getCorpName(), SOURCE_MAX), DART_URL + rcpNo, GRAY, null));
    }

    private Optional<Quote> event(long id) {
        return events.one(id).map(e -> {
            String when = e.getEventAt() != null ? WHEN.format(e.getEventAt()) : e.getEventDate().format(DAY);
            String source = e.getCountry() == null || e.getCountry().isBlank() ? when : when + " · " + e.getCountry();
            return new Quote(EVENT, Long.toString(id), cut(e.getTitle().strip(), TITLE_MAX), cut(source, SOURCE_MAX), STOCK_URL, eventTone(e.getImportance()), null);
        });
    }

    private Optional<Quote> market(String key, Instant now) {
        for (StockBoardView.Group g : board.board().groups()) {
            for (StockBoardView.Quote q : g.items()) {
                if (q.key().equals(key)) {
                    if (q.checking() || q.value() == null) {
                        return Optional.empty();
                    }
                    String title = q.name() + " " + number(q.value(), q.decimals()) + (q.unit() == null || q.unit().isBlank() ? "" : " " + q.unit()) + pct(q.changePct());
                    return Optional.of(new Quote(MARKET, key, cut(title, TITLE_MAX), WHEN.format(now), STOCK_URL, changeTone(q.changePct()), lineChart(q.spark(), null)));
                }
            }
        }
        return Optional.empty();
    }

    private Optional<Quote> session(StockNightView v, String label, Instant now) {
        if (v == null) {
            return Optional.empty();
        }
        return Optional.of(new Quote(MARKET, v.key(), cut(label + number(v.value(), 2) + pct(v.changePct()), TITLE_MAX), WHEN.format(now), STOCK_URL, changeTone(v.changePct()), lineChart(v.points().stream().map(StockNightView.Point::v).toList(), v.dayClose())));
    }

    private Optional<Quote> fearGreed(String target) {
        StockSentimentView s = sentiment.sentiment();
        if ("KR".equals(target)) {
            StockSentimentView.Kospi k = s.kospi();
            if (k == null) {
                return Optional.empty();
            }
            int value = (int) Math.round(k.value());
            return Optional.of(new Quote(FEAR_GREED, "KR", "코스피 공포·탐욕 " + value + " · " + level(value), k.date().format(DAY), STOCK_URL, moodTone(value), gauge(value)));
        }
        return s.fearGreed().stream().filter(f -> StockSentimentService.COIN.equals(f.target())).findFirst()
                .map(f -> new Quote(FEAR_GREED, "COIN", "코인 공포·탐욕 " + f.value() + " · " + level(f.value()), null, STOCK_URL, moodTone(f.value()), gauge(f.value())));
    }

    private Optional<Quote> vote(String id) {
        StockVoteView v = votes.today(null);
        if (v == null || !v.id().equals(id)) {
            return Optional.empty();
        }
        return Optional.of(new Quote(VOTE, id, cut(v.question().strip(), TITLE_MAX), java.time.LocalDate.parse(v.date()).format(DAY), STOCK_URL, null, null));
    }

    /** 공포·탐욕 단계(화면 {@code UtilStock.fearGreedLevel} 과 같은 경계) */
    /** 선 차트 JSON — 값이 둘 미만이면 없음. 고르게 솎아 최대 {@link #CHART_POINTS}개(마지막 값은 늘 넣는다), 소수 넷째 자리까지 */
    static String lineChart(List<Double> values, Double base) {
        if (values == null) {
            return null;
        }
        List<Double> clean = values.stream().filter(v -> v != null && Double.isFinite(v)).toList();
        if (clean.size() < 2) {
            return null;
        }
        List<Double> picked = new java.util.ArrayList<>();
        int n = clean.size();
        int m = Math.min(n, CHART_POINTS);
        for (int i = 0; i < m; i++) {
            int at = m == 1 ? n - 1 : (int) Math.round((double) i * (n - 1) / (m - 1));
            picked.add(Math.round(clean.get(at) * 10000d) / 10000d);
        }
        java.util.Map<String, Object> chart = new java.util.LinkedHashMap<>();
        chart.put("type", "LINE");
        chart.put("points", picked);
        chart.put("base", base == null || !Double.isFinite(base) ? null : Math.round(base * 10000d) / 10000d);
        return JSON.writeValueAsString(chart);
    }

    /** 계기판 JSON — 0~100 */
    static String gauge(int value) {
        return JSON.writeValueAsString(java.util.Map.of("type", "GAUGE", "value", Math.max(0, Math.min(100, value))));
    }

    /** 경제 일정 중요도 칩 색 — 높음 빨강 · 보통 기본(주 색) · 휴장 회색 */
    static String eventTone(Object importance) {
        String v = importance == null ? "" : importance.toString();
        return switch (v) {
            case "HIGH" -> RED;
            case "HOLIDAY" -> GRAY;
            default -> null;
        };
    }

    /** 등락 색 — 오름 빨강 · 내림 파랑 · 보합 · 기준 없음 회색 */
    static String changeTone(Number changePct) {
        if (changePct == null) {
            return GRAY;
        }
        double v = changePct.doubleValue();
        return v > 0 ? RED : v < 0 ? BLUE : GRAY;
    }

    /** 공포·탐욕 색 — 공포 파랑 · 중립 회색 · 탐욕 빨강(게이지 색과 같은 쪽) */
    static String moodTone(int value) {
        return value < 45 ? BLUE : value <= 55 ? GRAY : RED;
    }

    static String level(int value) {
        if (value < 25) {
            return "극단적 공포";
        }
        if (value < 45) {
            return "공포";
        }
        if (value <= 55) {
            return "중립";
        }
        return value <= 75 ? "탐욕" : "극단적 탐욕";
    }

    static String number(double value, int decimals) {
        return String.format(Locale.ROOT, "%,." + Math.max(0, Math.min(decimals, 6)) + "f", value);
    }

    static String pct(Double changePct) {
        return changePct == null ? "" : String.format(Locale.ROOT, " (%+.2f%%)", changePct);
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
