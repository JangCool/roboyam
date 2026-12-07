package com.community.stock.service;

import com.community.holiday.service.BusinessDayCalendar;
import com.community.stock.client.StockFetchException;
import com.community.stock.client.StockLiveSources;
import com.community.stock.entity.StockItemEntity;
import com.community.stock.entity.StockQuoteEntity;
import com.community.stock.entity.StockSettingsEntity;
import com.community.stock.repository.master.StockMarketStore;
import com.community.stock.repository.master.StockMarketStore.LiveWrite;
import com.community.stock.repository.master.StockMarketStore.PointWrite;
import com.community.stock.repository.master.StockMarketStore.SnapRow;
import com.community.stock.repository.master.StockMarketStore.SnapWrite;
import com.community.stock.repository.master.StockSettingsRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 실시간 수집 한 바퀴(stock-page-contract 「수집기」) — 관리자 서버의 {@code StockLiveScheduler} 가 몇 초마다 부른다(api 에는 예약이 없다).
 * 받기(트랜잭션 밖) → 계산 → 몰아 쓰기(한 트랜잭션: 최신 값 UPSERT · 그날 봉 · 5분 칸 · 스냅샷). 출처는 하이퍼리퀴드 하나(키 없음)다.
 *
 * <ul>
 *   <li>값 = 무기한 선물 중간 가격(달러) × 배수(× 원/달러 — 원화 항목은 ECB 기준환율 {@code stock_fx_rates} 의 최근 고시). 환율을 아직 모르면 원화 항목은 쓰지 않는다.</li>
 *   <li>등락 기준 = 그 항목의 가장 최근 스냅샷({@code stock_snapshots}, {@value #REF_DAYS}일 안) — 국내 추정가 15:30 · 미국 16:00 뉴욕 · 코인 매일 09:00 한국. 없으면 등락은 null.</li>
 *   <li>스냅샷 = 그 시각 직후 {@link StockSessions#SNAPSHOT_WINDOW} 안에 도는 바퀴의 값(먼저 찍힌 값을 지킨다). 놓친 날은 하루 배치가 캔들로 메운다.</li>
 *   <li>가격 튐 → {@code checking}(값 숨김): 기준 스냅샷 대비 ±{@code jump_pct}% 밖. 스냅샷이 아직 없으면 직전 값 대비로 본다.</li>
 *   <li>그날 봉 = 거래소 일봉과 같은 UTC 하루({@link StockSessions#barDate}).</li>
 *   <li>받기가 실패하면 그 바퀴는 아무것도 쓰지 않는다(지난 값이 남는다 — 화면은 갱신 시각을 본다).</li>
 * </ul>
 */
@Service
public class StockLiveCollector {

    private static final Logger log = LoggerFactory.getLogger(StockLiveCollector.class);

    public static final String WORKER_KEY = "stock-live";
    public static final String K200_EST = "k200-est";
    static final String ORIGIN_LIVE = "LIVE";
    /** 등락 기준으로 쓰는 스냅샷의 최대 나이(일) — 더 오래되면 기준 없음 */
    public static final int REF_DAYS = 14;

    /** 한 바퀴 결과 — 쓴 항목 수 · 실패한 출처 */
    public record Result(int written, List<String> failed) {
    }

    private final StockSettingsRepository settings;
    private final StockMarketStore store;
    private final StockLiveSources sources;
    private final StockCalendar calendar;
    private final TransactionTemplate tx;
    private final Clock clock;

    public StockLiveCollector(StockSettingsRepository settings, StockMarketStore store, StockLiveSources sources, StockCalendar calendar,
                              PlatformTransactionManager transactions, ObjectProvider<Clock> clocks) {
        this.settings = settings;
        this.store = store;
        this.sources = sources;
        this.calendar = calendar;
        this.tx = new TransactionTemplate(transactions);
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    public Result runOnce() {
        StockSettingsEntity s = settings.findById(StockSettingsEntity.ID).orElseThrow();
        List<StockItemEntity> items = store.items(true);
        List<String> symbols = items.stream().map(StockItemEntity::getHlSymbol).filter(StockLiveCollector::present).distinct().toList();
        if (!s.isHyperliquidEnabled() || symbols.isEmpty()) {
            return new Result(0, List.of());
        }
        Map<String, Double> hl;
        try {
            hl = sources.hyperliquid(symbols);
        } catch (StockFetchException e) {
            log.warn("실시간 시세 받기 실패 출처={} 사유={}", e.source(), e.reason());
            return new Result(0, List.of(StockLiveSources.HYPERLIQUID));
        } catch (RuntimeException e) {
            log.warn("실시간 시세 받기 실패 출처={} 원인={}", StockLiveSources.HYPERLIQUID, e.getClass().getSimpleName());
            return new Result(0, List.of(StockLiveSources.HYPERLIQUID));
        }

        Instant now = clock.instant();
        Map<String, SnapRow> refs = store.latestSnapshots(items.stream().map(StockItemEntity::getItemKey).toList(), StockSessions.kstDate(now).minusDays(REF_DAYS));
        Map<String, StockQuoteEntity> previous = store.quotes().stream().collect(Collectors.toMap(StockQuoteEntity::getItemKey, Function.identity()));
        Double usdKrw = store.latestUsdKrw().map(BigDecimal::doubleValue).orElse(null);
        Plan plan = plan(items, refs, previous, usdKrw, hl, s.getJumpPct().doubleValue(), now);
        List<SnapWrite> snaps = snapshots(items, plan.writes(), now, calendar.get());
        tx.executeWithoutResult(status -> {
            store.upsertLive(plan.writes(), now);
            store.touchPoints(plan.points(), true);
            store.insertSnapshots(snaps);
        });
        return new Result(plan.writes().size(), List.of());
    }

    /** 계산 결과 — 최신 값과 봉·5분 칸 */
    record Plan(List<LiveWrite> writes, List<PointWrite> points) {
    }

    /** 받은 값 → 쓸 값(순수 계산) */
    static Plan plan(List<StockItemEntity> items, Map<String, SnapRow> refs, Map<String, StockQuoteEntity> previous, Double usdKrw, Map<String, Double> hl,
                     double jumpPct, Instant now) {
        List<LiveWrite> writes = new ArrayList<>();
        Instant tickAt = now.truncatedTo(ChronoUnit.MINUTES).minusSeconds((now.atZone(StockSessions.KST).getMinute() % 5) * 60L);
        for (StockItemEntity item : items) {
            Double raw = present(item.getHlSymbol()) ? hl.get(item.getHlSymbol()) : null;
            if (raw == null || (item.isKrw() && usdKrw == null)) {
                continue;
            }
            double v = raw * item.getMultiplier().doubleValue() * (item.isKrw() ? usdKrw : 1.0);
            SnapRow ref = refs.get(item.getItemKey());
            Double change = null;
            boolean checking;
            if (ref != null && ref.value().signum() > 0) {
                change = (v / ref.value().doubleValue() - 1) * 100;
                checking = Math.abs(change) > jumpPct;
            } else {
                StockQuoteEntity prev = previous.get(item.getItemKey());
                checking = prev != null && prev.getValue().signum() > 0 && Math.abs(v / prev.getValue().doubleValue() - 1) * 100 > jumpPct;
            }
            writes.add(new LiveWrite(item.getItemKey(), v, change, checking, StockLiveSources.HYPERLIQUID, ref == null ? null : ref.value().doubleValue(),
                    ref == null ? null : ref.date()));
        }
        LocalDate day = StockSessions.barDate(now);
        List<PointWrite> points = writes.stream().filter(w -> !w.checking()).map(w -> new PointWrite(w.key(), day, tickAt, w.value())).toList();
        return new Plan(writes, points);
    }

    /** 스냅샷 시각 직후면 스냅샷 줄 — 국내 추정가·코인은 한국 날짜, 미국 항목은 뉴욕 날짜. 확인 중인 값은 찍지 않는다 */
    static List<SnapWrite> snapshots(List<StockItemEntity> items, List<LiveWrite> writes, Instant now, BusinessDayCalendar cal) {
        boolean kr = StockSessions.krSnapshotTime(now, cal);
        boolean us = StockSessions.usSnapshotTime(now);
        boolean coin = StockSessions.coinSnapshotTime(now);
        if (!kr && !us && !coin) {
            return List.of();
        }
        Map<String, StockItemEntity> byKey = new HashMap<>();
        items.forEach(i -> byKey.put(i.getItemKey(), i));
        List<SnapWrite> out = new ArrayList<>();
        for (LiveWrite w : writes) {
            StockItemEntity item = byKey.get(w.key());
            String market = item == null || w.checking() ? null : snapshotMarket(item);
            if (("KR".equals(market) && kr) || ("COIN".equals(market) && coin)) {
                out.add(new SnapWrite(w.key(), StockSessions.kstDate(now), w.value(), ORIGIN_LIVE));
            } else if ("US".equals(market) && us) {
                out.add(new SnapWrite(w.key(), StockSessions.newYorkDate(now), w.value(), ORIGIN_LIVE));
            }
        }
        return out;
    }

    /** 스냅샷 시장 — 코인 묶음은 {@code COIN}(매일 09:00 한국), 추정가는 기초 시장({@code KR} 15:30 · {@code US} 16:00 뉴욕) */
    public static String snapshotMarket(StockItemEntity item) {
        if ("COIN".equals(item.getGroupKey())) {
            return "COIN";
        }
        return "US".equals(item.getMarket()) ? "US" : "KR";
    }

    private static boolean present(String s) {
        return s != null && !s.isBlank();
    }
}
