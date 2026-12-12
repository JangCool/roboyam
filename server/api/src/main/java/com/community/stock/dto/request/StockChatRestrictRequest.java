package com.community.stock.dto.request;

/**
 * {@code POST /api/stock/chat/{messageId}/restrict} 본문.
 *
 * @param kind    {@code KICK}(강퇴 — 기간 쓰기 금지) · {@code BAN}(영구 차단, 운영진만)
 * @param minutes 강퇴 기간 — 10 · 60 · 1440 중 하나(BAN 이면 보지 않는다)
 */
public record StockChatRestrictRequest(String kind, Integer minutes) {
}
