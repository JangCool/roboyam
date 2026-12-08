package com.community.stock.service;

import com.community.holiday.service.BusinessDayCalendar;
import com.community.stock.client.StockCandleSources;
import com.community.stock.client.StockCandleSources.Candle;
import com.community.stock.client.StockDailySources;
import com.community.stock.client.StockFetchException;
import com.community.stock.entity.StockItemEntity;
import com.community.stock.entity.StockSettingsEntity;
import com.community.stock.entity.StockVoteEntity;
import com.community.stock.repository.master.StockMarketStore;
import com.community.stock.repository.master.StockMarketStore.BarWrite;
import com.community.stock.repository.master.StockMarketStore.SnapRow;
import com.community.stock.repository.master.StockMarketStore.SnapWrite;
import com.community.stock.repository.master.StockMarketStore.TickWrite;
import com.community.stock.repository.master.StockSettingsRepository;
import com.community.stock.repository.master.StockVoteStore;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 하루 단위 수집(Java 배치 {@code stock-daily} 의 단계마다 하나 — stock-page-contract 「수집기 · 하루 단위」). 모두 키 없는 공개 API 만 쓴다(하이퍼리퀴드 · ECB · alternative.me).
 * 받기는 트랜잭션 밖, 쓰기는 단계마다 한 트랜잭션. 모두 멱등이다(같은 날을 다시 받아 덮어쓰거나, 스냅샷은 있는 날을 건너뛴다).
 *
 * <ul>
 *   <li>{@link #fx} 원/달러 — ECB 기준환율(최근 90일, 10년 기록이 모자라면 전체 기록 한 번 — 지난 흐름 환산 · 코스피 공포·탐욕 환율 점수).</li>
 *   <li>{@link #history} 지난 흐름 — 항목의 일봉을 하이퍼리퀴드 캔들로(처음엔 {@value #HISTORY_DAYS}일, 그 뒤엔 최근 며칠). 원화 항목(국내 종목 · 코인)은 그날 또는 그 앞
 *       가장 가까운 ECB 원/달러로 환산하고, 그런 고시가 없는 날은 봉을 내지 않는다. 코스피200 추정은 최근 이틀 5분 칸도 메운다(야간 카드 선).</li>
 *   <li>{@link #snapshots} 빠진 스냅샷 — 최근 {@value #SNAP_DAYS}일 중 국내 업무일 15:30 · 미국 평일 16:00 스냅샷이 없는 날은 5분 캔들(마감 직전 칸의 종가),
 *       코인 매일 09:00(한국 = UTC 00:00) 스냅샷이 없는 날은 그날 일봉의 시가로 메운다.</li>
 *   <li>{@link #settleVotes} 투표 판정 — 판정할 날(다음 국내 거래일)의 코스피200 추정 15:30 스냅샷 ÷ 바로 앞 스냅샷 − 1 의 부호(0 이면 무효).
 *       판정할 날 스냅샷이 {@value #VOID_AFTER_DAYS}일 지나도 없거나 앞 스냅샷이 없으면 등락 없이 무효.</li>
 *   <li>{@link #sentiment} 코인 공포·탐욕 — alternative.me 최근 8일(키 없음).</li>
 *   <li>{@link #cleanup} 14일 지난 5분 칸 지우기.</li>
 * </ul>
 */
@Service
public class StockDailyCollector {

    private static final Logger log = LoggerFactory.getLogger(StockDailyCollector.class);

    /** 처음 받는 지난 흐름 길이(일) — 월봉 36칸이 일봉 약 780일을 읽는다 */
    static final int HISTORY_DAYS = 800;
    /** 원/달러를 남기는 길이(일) — 코스피 공포·탐욕 자체 지수의 환율 점수가 「장기 환율 수준」(10년) 속 위치를 잰다({@link StockKospiFgiCollector}) */
    static final int FX_HISTORY_DAYS = 3660;
    /** 이미 받은 항목은 최근 이만큼만 다시 받는다(정정·놓친 날) */
    static final int RECENT_DAYS = 7;
    /** 야간 카드 5분 칸을 메우는 길이 */
    static final Duration TICK_BACKFILL = Duration.ofDays(2);
    static final Duration FIVE_MIN = Duration.ofMinutes(5);
    /** 스냅샷을 메우는 날 수 — 하이퍼리퀴드 5분 캔들은 한 번에 5000칸(약 17일)까지라 그 안에서 */
    static final int SNAP_DAYS = 16;
    static final int VOID_AFTER_DAYS = 3;
    static final Duration TICK_RETENTION = Duration.ofDays(14);
    static final String ORIGIN_CANDLE = "CANDLE";
    public static final String FEAR_GREED_COIN = "COIN";

    /** 단계 결과 — 받은 줄 · 쓴 줄 · 건너뛴 사유(없으면 null) */
    public record StepResult(long read, long written, String skipped) {

        static StepResult skip(String reason) {
            return new StepResult(0, 0, reason);
        }
    }

    private final StockMarketStore store;
    private final StockVoteStore votes;
    private final StockSettingsRepository settings;
    private final StockDailySources fxSource;
    private final StockCandleSources candles;
    private final StockCalendar calendar;
    private final TransactionTemplate tx;
    private final Clock clock;

    public StockDailyCollector(StockMarketStore store, StockVoteStore votes, StockSettingsRepository settings, StockDailySources fxSource, StockCandleSources candles,
                               StockCalendar calendar, PlatformTransactionManager transactions, ObjectProvider<Clock> clocks) {
        this.store = store;
        this.votes = votes;
        this.settings = settings;
        this.fxSource = fxSource;
        this.candles = candles;
        this.calendar = calendar;
        this.tx = new TransactionTemplate(transactions);
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    // ── 원/달러 ──

    public StepResult fx() {
        LocalDate need = StockSessions.kstDate(clock.instant()).minusDays(FX_HISTORY_DAYS);
        boolean all = store.firstFxDate().map(d -> d.isAfter(need.plusDays(7))).orElse(true);
        NavigableMap<LocalDate, Double> got = fxSource.ecbUsdKrw(all);
        Map<LocalDate, Double> rows = all ? got.tailMap(need, true) : got;
        tx.executeWithoutResult(status -> store.upsertUsdKrw(rows));
        return new StepResult(got.size(), rows.size(), null);
    }

    // ── 지난 흐름 ──

    public StepResult history() {
        StockSettingsEntity s = settings.findById(StockSettingsEntity.ID).orElseThrow();
        if (!s.isHyperliquidEnabled()) {
            return StepResult.skip("off");
        }
        Instant now = clock.instant();
        LocalDate today = StockSessions.barDate(now);
        NavigableMap<LocalDate, Double> fx = store.usdKrwSince(today.minusDays(HISTORY_DAYS + 30L));
        List<BarWrite> bars = new ArrayList<>();
        List<TickWrite> ticks = new ArrayList<>();
        List<StockFetchException> failures = new ArrayList<>();
        long read = 0;

        for (StockItemEntity item : store.items(true)) {
            if (!present(item.getHlSymbol())) {
                continue;
            }
            boolean full = store.firstBarDate(item.getItemKey()).map(d -> !d.isBefore(today.minusDays(2))).orElse(true);
            int days = full ? HISTORY_DAYS : RECENT_DAYS + 1;
            List<Candle> got;
            try {
                got = candles.hyperliquid(item.getHlSymbol(), "1d", today.minusDays(days).atStartOfDay(ZoneOffset.UTC).toInstant(), now);
            } catch (StockFetchException e) {
                failures.add(e);
                continue;
            }
            read += got.size();
            Double prev = null;
            for (int i = 0; i < got.size(); i++) {
                Candle c = got.get(i);
                LocalDate d = StockSessions.barDate(c.openAt());
                Double scale = scale(item, fx, d);
                if (scale == null) {
                    prev = null;
                    continue; // 그날까지의 환율을 모른다 — 값을 지어내지 않는다
                }
                double close = c.close() * scale;
                Double change = prev == null ? null : (close / prev - 1) * 100;
                if (full || i > 0) {
                    bars.add(new BarWrite(item.getItemKey(), d, c.open() * scale, c.high() * scale, c.low() * scale, close, null, change));
                }
                prev = close;
            }
            if (StockLiveCollector.K200_EST.equals(item.getItemKey())) {
                try {
                    for (Candle c : candles.hyperliquid(item.getHlSymbol(), "5m", now.minus(TICK_BACKFILL), now)) {
                        if (!c.openAt().plus(FIVE_MIN).isAfter(now)) {
                            ticks.add(new TickWrite(item.getItemKey(), c.openAt(), c.close() * item.getMultiplier().doubleValue()));
                        }
                    }
                } catch (StockFetchException e) {
                    failures.add(e);
                }
            }
        }

        tx.executeWithoutResult(status -> {
            store.upsertBars(bars);
            store.upsertTicks(ticks);
        });
        log.debug("주식 지난 흐름 — 받은 캔들 {} · 일봉 {}줄 · 5분 칸 {}줄", read, bars.size(), ticks.size());
        if (!failures.isEmpty()) {
            throw failures.getFirst();
        }
        return new StepResult(read, bars.size(), null);
    }

    // ── 빠진 스냅샷 ──

    public StepResult snapshots() {
        StockSettingsEntity s = settings.findById(StockSettingsEntity.ID).orElseThrow();
        if (!s.isHyperliquidEnabled()) {
            return StepResult.skip("off");
        }
        Instant now = clock.instant();
        BusinessDayCalendar cal = calendar.get();
        LocalDate today = StockSessions.kstDate(now);
        LocalDate from = today.minusDays(SNAP_DAYS);
        List<StockItemEntity> items = store.items(true).stream().filter(i -> present(i.getHlSymbol())).toList();
        Set<String> have = new HashSet<>();
        store.snapshotsSince(items.stream().map(StockItemEntity::getItemKey).toList(), from).forEach(r -> have.add(r.key() + "@" + r.date()));
        NavigableMap<LocalDate, Double> fx = store.usdKrwSince(from.minusDays(30));
        List<SnapWrite> rows = new ArrayList<>();
        List<StockFetchException> failures = new ArrayList<>();
        long missing = 0;
        for (StockItemEntity item : items) {
            String market = StockLiveCollector.snapshotMarket(item);
            boolean coin = "COIN".equals(market);
            Map<LocalDate, Instant> want = new HashMap<>();
            for (LocalDate d = from; !d.isAfter(today); d = d.plusDays(1)) {
                Instant at = StockSessions.closeAt(market, d, cal);
                if (at != null && !at.isAfter(now) && !have.contains(item.getItemKey() + "@" + d)) {
                    want.put(d, at);
                }
            }
            if (want.isEmpty()) {
                continue;
            }
            missing += want.size();
            Instant first = want.values().stream().min(Instant::compareTo).orElseThrow().minus(FIVE_MIN.multipliedBy(2));
            Instant last = want.values().stream().max(Instant::compareTo).orElseThrow().plus(FIVE_MIN);
            Map<Instant, Candle> byOpen = new HashMap<>();
            try {
                candles.hyperliquid(item.getHlSymbol(), coin ? "1d" : "5m", first, last).forEach(c -> byOpen.put(c.openAt(), c));
            } catch (StockFetchException e) {
                failures.add(e);
                continue;
            }
            want.forEach((d, at) -> {
                // 코인 = 09:00(UTC 00:00)에 열린 일봉의 시가 · 추정가 = 마감 직전 칸(15:25~15:30 · 15:55~16:00)의 종가
                Candle c = byOpen.get(coin ? at : at.minus(FIVE_MIN));
                Double scale = scale(item, fx, d.minusDays(1)); // 그 시각에 알던 고시(ECB 는 한국 밤에 나온다) — 실시간 수집기와 같은 환율
                if (c != null && scale != null) {
                    rows.add(new SnapWrite(item.getItemKey(), d, (coin ? c.open() : c.close()) * scale, ORIGIN_CANDLE));
                }
            });
        }
        tx.executeWithoutResult(status -> store.insertSnapshots(rows));
        if (!failures.isEmpty()) {
            throw failures.getFirst();
        }
        return new StepResult(missing, rows.size(), missing == 0 ? "none" : null);
    }

    // ── 투표 판정 ──

    /** 판정할 날의 코스피200 추정 15:30 스냅샷이 생긴 투표를 판정하고 회원 투표의 적중을 적는다 */
    public StepResult settleVotes() {
        Instant now = clock.instant();
        LocalDate today = StockSessions.kstDate(now);
        List<StockVoteEntity> due = votes.unsettled(today);
        long settled = 0;
        for (StockVoteEntity vote : due) {
            LocalDate target = vote.getTargetDate();
            List<SnapRow> snaps = store.snapshots(StockLiveCollector.K200_EST, target.minusDays(SNAP_DAYS), target);
            SnapRow on = snaps.isEmpty() || !snaps.getLast().date().equals(target) ? null : snaps.getLast();
            SnapRow prev = snaps.stream().filter(r -> r.date().isBefore(target)).reduce((a, b) -> b).orElse(null);
            if (on == null && !today.isAfter(target.plusDays(VOID_AFTER_DAYS))) {
                continue; // 아직 기다린다
            }
            BigDecimal change = on == null || prev == null || prev.value().signum() <= 0 ? null
                    : on.value().divide(prev.value(), 10, RoundingMode.HALF_UP).subtract(BigDecimal.ONE).movePointRight(2).setScale(4, RoundingMode.HALF_UP);
            Boolean done = tx.execute(status -> {
                StockVoteEntity locked = votes.byDate(vote.getVoteDate()).orElse(null);
                if (locked == null || locked.getResult() != null) {
                    return false;
                }
                if (change == null) {
                    locked.settleVoid(now);
                } else {
                    locked.settle(change, now);
                }
                votes.markHits(locked.getId(), locked.getResult());
                return true;
            });
            settled += Boolean.TRUE.equals(done) ? 1 : 0;
        }
        return new StepResult(due.size(), settled, due.isEmpty() ? "none" : null);
    }

    // ── 공포·탐욕 ──

    public StepResult sentiment() {
        NavigableMap<LocalDate, Integer> got = fxSource.cryptoFearGreed();
        tx.executeWithoutResult(status -> store.upsertFearGreed(FEAR_GREED_COIN, got));
        return new StepResult(got.size(), got.size(), null);
    }

    // ── 정리 ──

    public StepResult cleanup() {
        Long removed = tx.execute(status -> store.deleteTicksBefore(clock.instant().minus(TICK_RETENTION)));
        return new StepResult(removed == null ? 0 : removed, removed == null ? 0 : removed, null);
    }

    /** 값 배수 — 배수 × (원화 항목이면 그날 또는 그 앞 가장 가까운 ECB 원/달러). 환율을 모르면 null */
    private static Double scale(StockItemEntity item, NavigableMap<LocalDate, Double> fx, LocalDate day) {
        double m = item.getMultiplier().doubleValue();
        if (!item.isKrw()) {
            return m;
        }
        Map.Entry<LocalDate, Double> rate = fx.floorEntry(day);
        return rate == null ? null : m * rate.getValue();
    }

    private static boolean present(String s) {
        return s != null && !s.isBlank();
    }
}
