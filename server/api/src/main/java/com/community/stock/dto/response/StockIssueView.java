package com.community.stock.dto.response;

import java.time.Instant;

/** {@code GET /api/stock/issue} — 「지금 이슈」 띠는 야간 추정 카드가 대신해 문구 없이 다음 개장 시각만 싣는다(stock-page-contract 「서버 1차」) */
public record StockIssueView(String key, String title, String detail, Double changePct, Instant nextOpenAt) {
}
