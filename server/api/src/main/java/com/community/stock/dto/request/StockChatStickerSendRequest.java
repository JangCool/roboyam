package com.community.stock.dto.request;

/**
 * {@code POST /api/stock/chat/stickers/send} 본문(stock-chat-sticker-contract) — 검사는 서비스가 한다.
 *
 * @param stickerId 상품 ID(문자열) — 켠 상품만
 * @param qty       수량 1 · 3 · 5 · 10
 * @param message   함께 보낼 한 마디(선택, 30자 — 줄바꿈은 한 칸으로)
 */
public record StockChatStickerSendRequest(String stickerId, Integer qty, String message) {
}
