package com.community.stock.dto.response;

/** {@code GET·POST /api/stock/vote} — 오늘의 투표. {@code mine} 은 비회원·아직 안 함이면 null */
public record StockVoteView(String id, String question, String date, int upCount, int downCount, String mine) {
}
