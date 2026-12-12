package com.community.stock.dto.response;

/**
 * {@code DELETE /api/stock/chat/{messageId}} 결과(user-web {@code StockChatDeleted}, stock-page-contract 「채팅 메시지 삭제」).
 *
 * @param id       지운 메시지 ID
 * @param hiddenBy {@code AUTHOR}(쓴 사람이 지움 — 「삭제된 메시지」) · {@code STAFF}(운영자가 가림 · 운영진이 지움 — 「운영자가 가린 메시지」). 이미 가려져 있었으면 그때의 값
 */
public record StockChatDeletedView(String id, String hiddenBy) {
}
