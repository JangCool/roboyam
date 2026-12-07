package com.community.stock.dto.response;

import java.util.List;

/** {@code GET·PUT·DELETE /api/stock/watchlist} — 내 관심 항목 키(담은 차례) */
public record StockWatchlistView(List<String> keys) {
}
