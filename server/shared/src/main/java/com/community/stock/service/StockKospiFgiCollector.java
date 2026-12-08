package com.community.stock.service;

import com.community.holiday.service.BusinessDayCalendar;
import com.community.stock.client.StockCandleSources;
import com.community.stock.client.StockCandleSources.Candle;
import com.community.stock.client.StockCandleSources.Funding;
import com.community.stock.entity.StockItemEntity;
import com.community.stock.entity.StockKospiFgiEntity;
import com.community.stock.entity.StockSettingsEntity;
import com.community.stock.repository.master.StockKospiFgiStore;
import com.community.stock.repository.master.StockKospiFgiStore.FgiWrite;
import com.community.stock.repository.master.StockMarketStore;
import com.community.stock.repository.master.StockSettingsRepository;
import com.community.stock.service.StockDailyCollector.StepResult;
import com.community.stock.service.StockKospiFgiCalculator.Point;
import com.community.stock.service.StockKospiFgiCalculator.Result;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 코스피 공포·탐욕 자체 지수 수집(관리자 배치 {@code stock-daily} 의 {@code kospi-fgi} 단계 — shared V308). 키 없는 하이퍼리퀴드 코스피200 선물({@code k200-est} 항목의
 * 심볼)의 캔들·펀딩비와 하루 배치가 받아 둔 ECB 원/달러로, 국내 업무일마다 두 시점을 계산한다 — 정규장 마감(DAY, 15:30 한국) · 그날 밤 야간 끝(NIGHT, 다음 날 06:00 한국).
 * 계산식은 {@link StockKospiFgiCalculator}.
 *
 * <ul>
 *   <li>시점 가격 — 15분봉(마감 순간에 끝나는 칸의 종가: 15:15~15:30 · 05:45~06:00). 15분봉은 한 번에 약 52일까지라, 처음 채울 때 그보다 오래된 날은 1시간봉으로 —
 *       DAY 는 15:00~16:00 칸의 시가(15:00, 장중 값), NIGHT 는 05:00~06:00 칸의 종가(06:00).</li>
 *   <li>펀딩비 — 시점까지 24시간 평균(하이퍼리퀴드는 시간마다 낸다).</li>
 *   <li>처음(마감 시점이 {@value #MIN_STORED_DAYS}개보다 적을 때) — 1시간봉 한도(5000칸 ≈ {@value #BACKFILL_DAYS}일) 안의 업무일을 한꺼번에 채운다.
 *       그 뒤엔 최근 {@value #RECENT_DAYS}일만 다시 받아 덮어쓴다(멱등 — 늦게 고쳐진 캔들도 따라간다). 지난 흐름은 표에 남은 가격을 읽는다.</li>
 * </ul>
 * 받기는 트랜잭션 밖, 쓰기는 한 트랜잭션. 가격 캔들이 없는 시점은 줄을 만들지 않는다(값을 지어내지 않는다).
 */
@Service
public class StockKospiFgiCollector {

    public static final String DAY = "DAY";
    public static final String NIGHT = "NIGHT";
    static final int BACKFILL_DAYS = 205;
    static final int RECENT_DAYS = 10;
    static final int MIN_STORED_DAYS = 60;
    /** 지난 흐름을 읽는 길이(백분위 250개 + 이동평균 125개를 담는 업무일) */
    static final int HISTORY_READ_DAYS = 600;
    static final Duration FIFTEEN_MIN = Duration.ofMinutes(15);
    static final Duration ONE_HOUR = Duration.ofHours(1);
    static final Duration FUNDING_WINDOW = Duration.ofHours(24);
    /** 15분봉 한 번 요청 한도 안(5000칸 ≈ 52일)에서 쓰는 길이 */
    static final int FIFTEEN_MIN_DAYS = 50;
    /** 환율 점수가 보는 길이 — 지난 10년 ECB 고시 속 위치(「장기 환율 수준」) · 고시가 이만큼 있어야 점수를 낸다 */
    static final int FX_RANK_DAYS = 3650;
    static final int MIN_FX_RATES = 500;

    private final StockMarketStore market;
    private final StockKospiFgiStore store;
    private final StockSettingsRepository settings;
    private final StockCandleSources candles;
    private final StockCalendar calendar;
    private final TransactionTemplate tx;
    private final Clock clock;

    public StockKospiFgiCollector(StockMarketStore market, StockKospiFgiStore store, StockSettingsRepository settings, StockCandleSources candles, StockCalendar calendar,
                                  PlatformTransactionManager transactions, ObjectProvider<Clock> clocks) {
        this.market = market;
        this.store = store;
        this.settings = settings;
        this.candles = candles;
        this.calendar = calendar;
        this.tx = new TransactionTemplate(transactions);
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /** 한 시점의 순간과 그 순간까지의 가격 */
    private record Slot(LocalDate date, boolean night, Instant at) {

        String session() {
            return night ? NIGHT : DAY;
        }

        String key() {
            return date + "@" + session();
        }
    }

    /** 계산에 넘길 한 줄(표 또는 새로 받은 값) */
    private record Row(LocalDate date, boolean night, double price, Double funding) {
    }

    public StepResult compute() {
        StockSettingsEntity s = settings.findById(StockSettingsEntity.ID).orElseThrow();
        if (!s.isHyperliquidEnabled()) {
            return StepResult.skip("off");
        }
        String symbol = market.items(true).stream().filter(i -> StockLiveCollector.K200_EST.equals(i.getItemKey())).map(StockItemEntity::getHlSymbol)
                .filter(h -> h != null && !h.isBlank()).findFirst().orElse(null);
        if (symbol == null) {
            return StepResult.skip("no-item");
        }
        Instant now = clock.instant();
        LocalDate today = StockSessions.kstDate(now);
        BusinessDayCalendar cal = calendar.get();

        List<StockKospiFgiEntity> stored = store.since(today.minusDays(HISTORY_READ_DAYS));
        long storedDays = stored.stream().filter(r -> DAY.equals(r.getSession())).count();
        boolean backfill = storedDays < MIN_STORED_DAYS;
        LocalDate fetchFrom = today.minusDays(backfill ? BACKFILL_DAYS : RECENT_DAYS);

        // 받을 시점(업무일 × 마감 · 야간 끝) — 지난 순간만
        List<Slot> slots = new ArrayList<>();
        for (LocalDate d = fetchFrom; !d.isAfter(today); d = d.plusDays(1)) {
            if (!cal.businessDay(d)) {
                continue;
            }
            Instant dayAt = d.atTime(StockSessions.KR_CLOSE).atZone(StockSessions.KST).toInstant();
            Instant nightAt = d.plusDays(1).atTime(StockSessions.NIGHT_TO).atZone(StockSessions.KST).toInstant();
            if (!dayAt.isAfter(now)) {
                slots.add(new Slot(d, false, dayAt));
            }
            if (!nightAt.isAfter(now)) {
                slots.add(new Slot(d, true, nightAt));
            }
        }
        if (slots.isEmpty()) {
            return StepResult.skip("none");
        }

        // 가격 — 15분봉(최근) + 처음이면 1시간봉(오래된 날)
        Instant first = slots.getFirst().at();
        Instant recentFrom = now.minus(Duration.ofDays(FIFTEEN_MIN_DAYS));
        Map<Instant, Candle> quarter = new HashMap<>();
        candles.hyperliquid(symbol, "15m", first.isAfter(recentFrom) ? first.minus(ONE_HOUR) : recentFrom, now).forEach(c -> quarter.put(c.openAt(), c));
        Map<Instant, Candle> hourly = new HashMap<>();
        if (first.isBefore(recentFrom)) {
            candles.hyperliquid(symbol, "1h", first.minus(ONE_HOUR), recentFrom.plus(Duration.ofDays(1))).forEach(c -> hourly.put(c.openAt(), c));
        }
        List<Funding> fundings = candles.hyperliquidFunding(symbol, first.minus(FUNDING_WINDOW));
        long read = quarter.size() + hourly.size() + fundings.size();

        Map<String, Double> freshPrice = new HashMap<>();
        Map<String, Double> freshFunding = new HashMap<>();
        for (Slot slot : slots) {
            Double price = priceAt(slot, quarter, hourly);
            if (price == null) {
                continue; // 그 순간 캔들이 없다 — 줄을 만들지 않는다
            }
            freshPrice.put(slot.key(), price);
            freshFunding.put(slot.key(), fundingMean(fundings, slot.at()));
        }

        // 지난 흐름(표) + 새로 받은 시점을 날짜 · DAY → NIGHT 차례로 합친다
        TreeMap<String, Row> merged = new TreeMap<>(); // 키 = 날짜@0(DAY)|1(NIGHT)
        for (StockKospiFgiEntity r : stored) {
            boolean night = NIGHT.equals(r.getSession());
            merged.put(r.getSessionDate() + "@" + (night ? 1 : 0),
                    new Row(r.getSessionDate(), night, r.getPrice().doubleValue(), r.getFunding() == null ? null : r.getFunding().doubleValue()));
        }
        for (Slot slot : slots) {
            Double price = freshPrice.get(slot.key());
            if (price != null) {
                merged.put(slot.date() + "@" + (slot.night() ? 1 : 0), new Row(slot.date(), slot.night(), price, freshFunding.get(slot.key())));
            }
        }
        if (merged.isEmpty()) {
            return new StepResult(read, 0, "none");
        }
        LocalDate oldest = merged.firstEntry().getValue().date();
        NavigableMap<LocalDate, Double> fx = market.usdKrwSince(oldest.minusDays(FX_RANK_DAYS + 10L));

        List<Row> rows = new ArrayList<>(merged.values());
        List<Point> points = new ArrayList<>(rows.size());
        for (Row r : rows) {
            LocalDate d = r.date();
            boolean night = r.night();
            // 그 순간에 알던 ECB 고시 — 한국 밤에 나오므로 마감(15:30)엔 전날 것, 다음 날 06:00 엔 그날 것
            Map.Entry<LocalDate, Double> rate = fx.floorEntry(night ? d : d.minusDays(1));
            Integer fxRank = null;
            if (rate != null) {
                double[] window = fx.subMap(rate.getKey().minusDays(FX_RANK_DAYS), false, rate.getKey(), true).values().stream().mapToDouble(Double::doubleValue).toArray();
                fxRank = StockKospiFgiCalculator.rankIn(rate.getValue(), window, MIN_FX_RATES);
            }
            points.add(new Point(night, r.price(), r.funding(), fxRank));
        }
        List<Result> results = StockKospiFgiCalculator.compute(points);

        List<FgiWrite> writes = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            if (r.date().isBefore(fetchFrom)) {
                continue; // 지난 줄은 그대로 둔다(같은 값으로 다시 나온다)
            }
            Result x = results.get(i);
            writes.add(new FgiWrite(r.date(), r.night() ? NIGHT : DAY, r.price(), r.funding(), x.value(), x.momentum(), x.volatility(), x.strength(), x.funding(), x.fx(), now));
        }
        tx.executeWithoutResult(status -> store.upsert(writes));
        return new StepResult(read, writes.size(), writes.isEmpty() ? "none" : null);
    }

    /** 시점 가격 — 그 순간에 끝나는 15분봉의 종가, 없으면 1시간봉(DAY = 15:00 시가 · NIGHT = 06:00 에 끝나는 칸의 종가) */
    private static Double priceAt(Slot slot, Map<Instant, Candle> quarter, Map<Instant, Candle> hourly) {
        Candle q = quarter.get(slot.at().minus(FIFTEEN_MIN));
        if (q != null) {
            return q.close();
        }
        if (slot.night()) {
            Candle h = hourly.get(slot.at().minus(ONE_HOUR));
            return h == null ? null : h.close();
        }
        Candle h = hourly.get(slot.at().minus(Duration.ofMinutes(30))); // 15:00 에 열린 칸
        return h == null ? null : h.open();
    }

    /** {@code at} 까지 24시간 펀딩비 평균 — 한 번도 없으면 null */
    private static Double fundingMean(List<Funding> fundings, Instant at) {
        Instant from = at.minus(FUNDING_WINDOW);
        double sum = 0;
        int count = 0;
        for (Funding f : fundings) {
            if (f.at().isAfter(from) && !f.at().isAfter(at)) {
                sum += f.rate();
                count++;
            }
        }
        return count == 0 ? null : sum / count;
    }
}
