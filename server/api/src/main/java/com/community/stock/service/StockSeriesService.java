package com.community.stock.service;

import com.community.stock.dto.response.StockSeriesView;
import com.community.stock.entity.StockItemEntity;
import com.community.stock.exception.StockItemNotFoundException;
import com.community.stock.repository.master.StockMarketStore;
import com.community.stock.repository.master.StockMarketStore.BarRow;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 차트 봉({@code GET /api/stock/series?key&period=DAY|WEEK|MONTH}) — 일봉 60 · 주봉 52 · 월봉 36칸(오래된 차례). 주봉·월봉은 일봉을 묶는다(시가 = 첫날 · 고가/저가 = 최고/최저 ·
 * 종가 = 마지막 날 · 거래량 = 합, 날짜 = 그 기간 마지막 거래일). 이동평균은 화면이 계산한다.
 */
@Service
@Transactional(readOnly = true)
public class StockSeriesService {

    static final Map<String, Integer> COUNT = Map.of("DAY", 60, "WEEK", 52, "MONTH", 36);
    /** 기간별로 읽는 일봉 수(주봉 52칸 ≈ 260일, 월봉 36칸 ≈ 760일) */
    static final Map<String, Integer> DAILY = Map.of("DAY", 60, "WEEK", 270, "MONTH", 780);

    private final StockMarketStore store;

    public StockSeriesService(StockMarketStore store) {
        this.store = store;
    }

    public StockSeriesView series(String key, String period) {
        String p = period == null ? "DAY" : period.strip().toUpperCase();
        if (!COUNT.containsKey(p)) {
            throw ValidationException.of("period", new MessageRef("stock.period.invalid"));
        }
        StockItemEntity item = store.items(true).stream().filter(i -> i.getItemKey().equals(key)).findFirst().orElseThrow(StockItemNotFoundException::new);
        List<BarRow> daily = store.lastBars(item.getItemKey(), DAILY.get(p));
        List<StockSeriesView.Point> points = aggregate(daily, p);
        int n = COUNT.get(p);
        return new StockSeriesView(item.getItemKey(), p, points.size() > n ? List.copyOf(points.subList(points.size() - n, points.size())) : points);
    }

    static List<StockSeriesView.Point> aggregate(List<BarRow> daily, String period) {
        List<StockSeriesView.Point> out = new ArrayList<>();
        LocalDate bucket = null;
        double o = 0;
        double h = 0;
        double l = 0;
        double c = 0;
        Long vol = null;
        LocalDate last = null;
        for (BarRow b : daily) {
            LocalDate k = switch (period) {
                case "WEEK" -> b.date().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                case "MONTH" -> b.date().withDayOfMonth(1);
                default -> b.date();
            };
            if (!k.equals(bucket)) {
                if (bucket != null) {
                    out.add(new StockSeriesView.Point(last.toString(), o, h, l, c, vol));
                }
                bucket = k;
                o = b.open().doubleValue();
                h = b.high().doubleValue();
                l = b.low().doubleValue();
                vol = b.volume();
            } else {
                h = Math.max(h, b.high().doubleValue());
                l = Math.min(l, b.low().doubleValue());
                vol = vol == null || b.volume() == null ? null : vol + b.volume();
            }
            c = b.close().doubleValue();
            last = b.date();
        }
        if (bucket != null) {
            out.add(new StockSeriesView.Point(last.toString(), o, h, l, c, vol));
        }
        return out;
    }
}
