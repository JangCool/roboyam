package com.community.stock.dto.request;

/** {@code POST /api/stock/vote} 본문 — 오늘 투표 ID 와 {@code UP}·{@code DOWN}(검사는 서비스가 한다) */
public record StockVoteRequest(String voteId, String choice) {
}
