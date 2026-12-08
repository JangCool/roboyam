package com.community.stock.dto.response;

/** {@code POST /api/stock/chat/images} 응답(user-web {@code StockChatUploadedImage}) — 보낼 때 {@code imageId} 로 붙인다 */
public record StockChatUploadedImageView(String id, String url, int width, int height) {
}
