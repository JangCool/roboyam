package com.community.stock.dto.response;

import java.time.Instant;
import java.util.List;

/** {@code GET /api/stock/events?from&to} — 경제 일정(날짜 차례) */
public record StockEventListView(List<Item> items) {

    /** @param at 시각이 정해진 일정의 순간 — 하루 종일·미정이면 null */
    public record Item(String id, String date, Instant at, String title, String country, String importance) {
    }
}
