package com.community.stock.service;

import com.community.holiday.service.BusinessDayCalendar;
import com.community.stock.dto.response.StockIssueView;
import com.community.stock.dto.response.StockNightView;
import com.community.stock.entity.StockItemEntity;
import com.community.stock.entity.StockQuoteEntity;
import com.community.stock.repository.master.StockMarketStore;
import com.community.stock.repository.master.StockMarketStore.SnapRow;
import com.community.stock.repository.master.StockMarketStore.TickRow;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * 코스피200 야간 추정({@code GET /api/stock/night}) — 하이퍼리퀴드 KR200 을 관리자 수집기가 5분 칸으로 모은 값(자체 추정 · 한국거래소 야간선물 시세가 아니다), 그리고
 * 「지금 이슈」 대신 다음 개장 시각만 싣는 {@code GET /api/stock/issue}.
 *
 * <ul>
 *   <li>시간대 = 18:00~다음 날 06:00(한국 시각) — 진행 중이면 그 시간대({@code LIVE}), 아니면 막 끝난 지난밤({@code CLOSED}, {@link StockSessions#night}).
 *       주말에는 토·일 저녁도 그날 밤 시간대다(무기한 선물은 쉬지 않는다).</li>
 *   <li>업무일 15:30 이후 18:00 전이고 오늘 15:30 스냅샷이 있으면 {@code WAITING} — 지난밤 대신 「오늘 주간 종가 · 다음 야간(오늘 18:00~) 시작 전」을 보인다.
 *       시간대 = 다음 야간, 값 = 지금 값, 기준 = 오늘 15:30 스냅샷, 5분 선은 비어 있다.</li>
 *   <li>주간 종가 = 그 밤 직전 국내 15:30 스냅샷(그 밤이 시작한 날 또는 그 앞 가장 가까운 업무일 — 일요일 밤이면 금요일, {@value StockLiveCollector#REF_DAYS}일 안). 없으면 null — 등락·범위도 비운다.
 *       목록(board)의 등락은 늘 가장 최근 15:30 스냅샷 기준이라, {@code CLOSED} 일 때 두 기준이 다를 수 있다(지난밤은 그 밤 직전 종가 대비).</li>
 *   <li>실현 변동성 = 최근 20거래일 코스피200 추정 15:30 스냅샷(국내 업무일 정규장 마감 값)끼리의 로그 수익률 표본표준편차 × √252(연율 %).
 *       UTC 일봉(한국 09:00 마감 — 밤사이·주말 무기한 선물만의 움직임이 섞인다)은 쓰지 않는다. 스냅샷이 {@value #VOL_MIN}개 미만이면 null.</li>
 *   <li>변동 범위 n단계 = 주간 종가 ± n × 주간 종가 × 변동성 / √252(「매매 목표가」가 아니다) — 주간 종가와 변동성을 둘 다 알 때만.</li>
 *   <li>값이 없거나(출처 꺼짐) 가격 튐을 걸렀으면 {@code null} — 화면은 차트 카드로 물러선다.</li>
 * </ul>
 */
@Service
public class StockNightService {

    static final int VOL_DAYS = 20;
    /** 실현 변동성을 내는 최소 스냅샷 수 — 수익률 10개 남짓으로는 흔들려서 15개(수익률 14개)부터 */
    static final int VOL_MIN = 15;
    /** 20거래일을 찾는 달력 날 수(연휴를 넉넉히) */
    static final int VOL_LOOKBACK_DAYS = 45;

    private final StockMarketStore store;
    private final StockCalendar calendar;
    private final Clock clock;

    public StockNightService(StockMarketStore store, StockCalendar calendar, ObjectProvider<Clock> clocks) {
        this.store = store;
        this.calendar = calendar;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    public StockNightView night() {
        Instant now = clock.instant();
        StockItemEntity item = store.items(true).stream().filter(i -> StockLiveCollector.K200_EST.equals(i.getItemKey())).findFirst().orElse(null);
        StockQuoteEntity q = item == null ? null
                : store.quotes().stream().filter(x -> x.getItemKey().equals(item.getItemKey())).findFirst().orElse(null);
        if (q == null || q.isChecking()) {
            return null;
        }
        BusinessDayCalendar cal = calendar.get();
        StockSessions.Night window = StockSessions.night(now);
        LocalDate today = StockSessions.kstDate(now);
        boolean waiting = false;
        if (!window.live() && cal.businessDay(today) && !now.atZone(StockSessions.KST).toLocalTime().isBefore(StockSessions.KR_CLOSE)) {
            List<SnapRow> todays = store.snapshots(item.getItemKey(), today, today);
            if (!todays.isEmpty()) {
                waiting = true; // 오늘 주간 종가가 나왔다 — 지난밤 대신 다음 야간 시작 전으로
                window = new StockSessions.Night(today.atTime(StockSessions.NIGHT_FROM).atZone(StockSessions.KST).toInstant(),
                        today.plusDays(1).atTime(StockSessions.NIGHT_TO).atZone(StockSessions.KST).toInstant(), false);
            }
        }
        LocalDate nightDay = StockSessions.kstDate(window.from());
        List<SnapRow> snaps = store.snapshots(item.getItemKey(), nightDay.minusDays(StockLiveCollector.REF_DAYS), nightDay);
        Double ref = snaps.isEmpty() || snaps.getLast().value().signum() <= 0 ? null : snaps.getLast().value().doubleValue();
        Instant until = window.live() ? now.plusSeconds(1) : window.to();
        List<TickRow> ticks = waiting ? List.of() : store.ticks(item.getItemKey(), window.from(), until);
        double value = q.getValue().doubleValue();
        List<StockNightView.Point> points = new ArrayList<>(ticks.stream().map(t -> new StockNightView.Point(t.at(), round(t.value().doubleValue()))).toList());
        if (!window.live() && !points.isEmpty()) {
            value = points.getLast().v(); // 지난밤 — 그 시간대의 마지막 값(지금 값을 섞지 않는다)
        }
        double last = value;
        double open = points.isEmpty() ? value : points.getFirst().v();
        double high = Math.max(value, points.stream().mapToDouble(StockNightView.Point::v).max().orElse(last));
        double low = Math.min(value, points.stream().mapToDouble(StockNightView.Point::v).min().orElse(last));
        Double vol = realizedVol(nightDay);
        List<StockNightView.Range> ranges = List.of();
        if (ref != null && vol != null) {
            double daily = ref * vol / 100 / Math.sqrt(252);
            ranges = List.of(1, 2, 3).stream().map(s -> new StockNightView.Range(s, round(ref + s * daily), round(ref - s * daily))).toList();
        }
        Double change = ref == null ? null : round(value - ref);
        Double changePct = ref == null ? null : round((value / ref - 1) * 100);
        return new StockNightView(item.getItemKey(), window.live() ? "LIVE" : waiting ? "WAITING" : "CLOSED", window.from(), window.to(), q.getUpdatedAt(), ref == null ? null : round(ref),
                round(value), change, changePct, round(open), round(high), round(low), vol == null ? null : round(vol), ranges, StockSessions.nextKrOpen(now, cal),
                List.copyOf(points));
    }

    public StockIssueView issue() {
        return new StockIssueView(null, "", "", null, StockSessions.nextKrOpen(clock.instant(), calendar.get()));
    }

    /** 최근 20거래일 코스피200 추정 15:30 스냅샷의 연율 실현 변동성(%) — 스냅샷이 모자라면 null */
    Double realizedVol(LocalDate upTo) {
        List<Double> closes = store.snapshots(StockLiveCollector.K200_EST, upTo.minusDays(VOL_LOOKBACK_DAYS), upTo).stream().map(r -> r.value().doubleValue()).toList();
        if (closes.size() > VOL_DAYS + 1) {
            closes = closes.subList(closes.size() - VOL_DAYS - 1, closes.size());
        }
        return closes.size() < VOL_MIN ? null : annualized(closes);
    }

    static double annualized(List<Double> closes) {
        List<Double> r = new ArrayList<>();
        for (int i = 1; i < closes.size(); i++) {
            if (closes.get(i - 1) > 0 && closes.get(i) > 0) {
                r.add(Math.log(closes.get(i) / closes.get(i - 1)));
            }
        }
        if (r.size() < 2) {
            return 0;
        }
        double mean = r.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double var = r.stream().mapToDouble(x -> (x - mean) * (x - mean)).sum() / (r.size() - 1);
        return Math.sqrt(var) * Math.sqrt(252) * 100;
    }

    private static double round(double v) {
        return Math.round(v * 100) / 100.0;
    }
}
