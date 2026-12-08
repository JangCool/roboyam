package com.community.stock.service;

import com.community.stock.dto.response.StockSentimentView;
import com.community.stock.entity.StockKospiFgiEntity;
import com.community.stock.repository.master.StockKospiFgiStore;
import com.community.stock.repository.master.StockMarketStore;
import com.community.stock.repository.master.StockMarketStore.FearGreedRow;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * 공포·탐욕({@code GET /api/stock/sentiment}) — 관리자 배치 {@code stock-daily} 가 받아 둔 값을 읽기만 한다.
 *
 * <ul>
 *   <li>코인(alternative.me) — 가장 최근 날의 값과 그 하루 전 · 7일 전 값이 다 있어야 싣는다(하나라도 없으면 빈 목록 — 값을 채워 넣지 않는다).</li>
 *   <li>코스피 자체 지수(shared V308) — 지수가 있는 가장 최근 시점. {@value #KOSPI_STALE_DAYS}일 넘게 묵었으면(배치가 멈춤 · 하이퍼리퀴드 끔) 싣지 않는다.</li>
 * </ul>
 */
@Service
public class StockSentimentService {

    static final String COIN = "COIN";
    static final int KOSPI_STALE_DAYS = 7;
    static final List<String> FACTOR_KEYS = List.of("momentum", "volatility", "strength", "funding", "fx");

    private final StockMarketStore store;
    private final StockKospiFgiStore kospiStore;
    private final Clock clock;

    public StockSentimentService(StockMarketStore store, StockKospiFgiStore kospiStore, ObjectProvider<Clock> clocks) {
        this.store = store;
        this.kospiStore = kospiStore;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    public StockSentimentView sentiment() {
        return new StockSentimentView(coin(), List.of(), kospi());
    }

    private List<StockSentimentView.FearGreed> coin() {
        List<FearGreedRow> rows = store.fearGreed(COIN, 8);
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<LocalDate, Integer> byDate = rows.stream().collect(Collectors.toMap(FearGreedRow::date, FearGreedRow::value));
        LocalDate latest = rows.getFirst().date();
        Integer yesterday = byDate.get(latest.minusDays(1));
        Integer weekAgo = byDate.get(latest.minusDays(7));
        if (yesterday == null || weekAgo == null) {
            return List.of();
        }
        return List.of(new StockSentimentView.FearGreed(COIN, rows.getFirst().value(), yesterday, weekAgo));
    }

    private StockSentimentView.Kospi kospi() {
        List<StockKospiFgiEntity> latest = kospiStore.latestWithValue(1);
        if (latest.isEmpty()) {
            return null;
        }
        StockKospiFgiEntity row = latest.getFirst();
        LocalDate date = row.getSessionDate();
        if (date.isBefore(StockSessions.kstDate(clock.instant()).minusDays(KOSPI_STALE_DAYS))) {
            return null;
        }
        boolean night = StockKospiFgiCollector.NIGHT.equals(row.getSession());
        List<StockKospiFgiEntity> days = kospiStore.daysWithValue(date.minusDays(21), date);
        Double previous = days.stream().filter(d -> night ? !d.getSessionDate().isAfter(date) : d.getSessionDate().isBefore(date)).reduce((a, b) -> b)
                .map(d -> d.getValue().doubleValue()).orElse(null);
        Double weekAgo = days.stream().filter(d -> !d.getSessionDate().isAfter(date.minusDays(7))).reduce((a, b) -> b).map(d -> d.getValue().doubleValue()).orElse(null);
        Instant asOf = night ? date.plusDays(1).atTime(StockSessions.NIGHT_TO).atZone(StockSessions.KST).toInstant()
                : date.atTime(StockSessions.KR_CLOSE).atZone(StockSessions.KST).toInstant();
        Short[] scores = {row.getMomentumScore(), row.getVolatilityScore(), row.getStrengthScore(), row.getFundingScore(), row.getFxScore()};
        List<StockSentimentView.Factor> factors = new java.util.ArrayList<>();
        for (int i = 0; i < FACTOR_KEYS.size(); i++) {
            factors.add(new StockSentimentView.Factor(FACTOR_KEYS.get(i), scores[i] == null ? null : scores[i].intValue()));
        }
        BigDecimal value = row.getValue();
        return new StockSentimentView.Kospi(row.getSession(), date, asOf, value.doubleValue(), previous, weekAgo, List.copyOf(factors));
    }
}
