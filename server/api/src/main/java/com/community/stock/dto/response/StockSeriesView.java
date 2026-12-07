package com.community.stock.dto.response;

import java.util.List;

/** {@code GET /api/stock/series?key&period} — 봉(오래된 차례). 주봉·월봉은 일봉 묶음(날짜 = 그 기간 마지막 거래일) */
public record StockSeriesView(String key, String period, List<Point> points) {

    /** @param vol 거래량 — 없는 항목은 null */
    public record Point(String t, double o, double h, double l, double c, Long vol) {
    }
}
