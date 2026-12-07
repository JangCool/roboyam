package com.community.stock.service;

import com.community.holiday.service.BusinessDayCalendar;
import com.community.stock.dto.response.StockBoardView;
import com.community.stock.entity.StockItemEntity;
import com.community.stock.entity.StockQuoteEntity;
import com.community.stock.repository.master.StockMarketStore;
import com.community.stock.repository.master.StockMarketStore.BarRow;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * 왼쪽 시세 목록({@code GET /api/stock/board})·「전체」 탭({@code GET /api/stock/universe}) — 관리자 서버의 수집기가 쓴 최신 값·일봉을 묶는다(이 서버는 읽기만).
 * 같은 응답을 서버 메모리에 {@value #TTL_SECONDS}초 둔다(API 서버 2~3대가 몇 초마다 같은 표를 읽지 않게 — 수집 간격과 비슷하다).
 *
 * <ul>
 *   <li>묶음 차례: 해외 추정가 · 미국 · 코인(키 없는 공개 API 로 받는 실시간 항목만 — 「전체」도 같은 묶음). 최신 값이 없는 항목은 내지 않고, 빈 묶음도 내지 않는다.</li>
 *   <li>묶음 종류는 모두 {@code LIVE}(기준일 {@code asOf} 없음).</li>
 *   <li>해외 추정가 묶음의 {@code session} = 국내 정규장(업무일 09:00~15:30), 미국 묶음 = 미국 정규장(평일 09:30~16:00 뉴욕).</li>
 *   <li>가격 튐을 거른 항목({@code checking})은 값·등락을 null 로 보낸다(화면은 「확인 중」). 등락 기준(마감 스냅샷)이 아직 없으면 등락만 null.</li>
 * </ul>
 */
@Service
public class StockBoardService {

    static final int TTL_SECONDS = 3;
    static final int SPARK = 30;
    static final String KIND = "LIVE";
    static final List<String> ORDER = List.of("ESTIMATE", "US", "COIN");

    private final StockMarketStore store;
    private final StockCalendar calendar;
    private final Clock clock;
    private volatile Cached board;
    private volatile Cached universe;

    private record Cached(StockBoardView view, Instant until) {
    }

    public StockBoardService(StockMarketStore store, StockCalendar calendar, ObjectProvider<Clock> clocks) {
        this.store = store;
        this.calendar = calendar;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    public StockBoardView board() {
        Instant now = clock.instant();
        Cached c = board;
        if (c == null || now.isAfter(c.until())) {
            c = new Cached(build(false, now), now.plus(Duration.ofSeconds(TTL_SECONDS)));
            board = c;
        }
        return c.view();
    }

    public StockBoardView universe() {
        Instant now = clock.instant();
        Cached c = universe;
        if (c == null || now.isAfter(c.until())) {
            c = new Cached(build(true, now), now.plus(Duration.ofSeconds(TTL_SECONDS)));
            universe = c;
        }
        return c.view();
    }

    /** 켜진 항목 키(관심 항목 검사) */
    public boolean exists(String key) {
        return store.items(true).stream().anyMatch(i -> i.getItemKey().equals(key));
    }

    StockBoardView build(boolean all, Instant now) {
        List<StockItemEntity> items = store.items(true).stream()
                .sorted(Comparator.comparingInt((StockItemEntity i) -> rank(i.getGroupKey())).thenComparingInt(StockItemEntity::getSortOrder)).toList();
        Map<String, StockQuoteEntity> quotes = store.quotes().stream().collect(Collectors.toMap(StockQuoteEntity::getItemKey, Function.identity()));
        List<StockItemEntity> shown = items.stream().filter(i -> quotes.containsKey(i.getItemKey())).toList();
        Map<String, List<Double>> sparks = sparks(shown.stream().map(StockItemEntity::getItemKey).toList(), StockSessions.kstDate(now).minusDays(62));
        BusinessDayCalendar cal = calendar.get();

        Map<String, List<StockItemEntity>> byGroup = new LinkedHashMap<>();
        for (StockItemEntity i : shown) {
            byGroup.computeIfAbsent(i.getGroupKey(), k -> new ArrayList<>()).add(i);
        }
        List<StockBoardView.Group> groups = new ArrayList<>();
        byGroup.forEach((key, list) -> {
            String session = switch (key) {
                case "ESTIMATE" -> StockSessions.krOpen(now, cal) ? "OPEN" : "CLOSED";
                case "US" -> StockSessions.usOpen(now) ? "OPEN" : "CLOSED";
                default -> null;
            };
            List<StockBoardView.Quote> rows = list.stream().map(i -> quote(i, quotes.get(i.getItemKey()), sparks.getOrDefault(i.getItemKey(), List.of()))).toList();
            groups.add(new StockBoardView.Group(key, KIND, null, null, session, rows));
        });
        return new StockBoardView(List.copyOf(groups));
    }

    private Map<String, List<Double>> sparks(List<String> keys, LocalDate from) {
        Map<String, List<Double>> out = new LinkedHashMap<>();
        for (BarRow b : store.barsSince(keys, from)) {
            out.computeIfAbsent(b.key(), k -> new ArrayList<>()).add(b.close().doubleValue());
        }
        out.replaceAll((k, v) -> v.size() > SPARK ? List.copyOf(v.subList(v.size() - SPARK, v.size())) : List.copyOf(v));
        return out;
    }

    static StockBoardView.Quote quote(StockItemEntity i, StockQuoteEntity q, List<Double> spark) {
        boolean checking = q.isChecking();
        return new StockBoardView.Quote(i.getItemKey(), i.getItemType(), i.getName(), i.getNameEn(), i.getCode(), i.getMarket(), i.getExtCode(), q.getSource(),
                i.isEstimate(), checking, checking ? null : round(q.getValue().doubleValue(), i.getDecimals()),
                checking || q.getChangePct() == null ? null : round(q.getChangePct().doubleValue(), 2), i.getUnit(), i.getDecimals(), spark);
    }

    private static int rank(String group) {
        int i = ORDER.indexOf(group);
        return i < 0 ? ORDER.size() : i;
    }

    static double round(double v, int decimals) {
        double f = Math.pow(10, decimals);
        return Math.round(v * f) / f;
    }
}
