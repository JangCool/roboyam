package com.community.stock.dto.response;

import java.time.Instant;
import java.util.List;

/** {@code GET /api/stock/chat/stickers/pinned} — 지금 위 띠에 머무는 스티커 메시지(새것부터, 최대 20 — 가린 것은 빠진다) */
public record StockChatStickerPinnedView(List<Item> items) {

    /**
     * 칩 한 개.
     *
     * @param messageId      메시지 ID(기록 속 그 메시지로 이동)
     * @param nickname       보낸 회원 닉네임
     * @param avatarUrl      보낸 회원 아바타 주소(메시지 줄과 같은 규칙)
     * @param avatarStillUrl 움직이는 아바타의 정지 그림(정지 아바타면 null)
     * @param sticker        스티커(메시지 응답의 {@code sticker} 와 같은 모양 — {@code pinnedUntil} 로 남은 시간 막대)
     * @param createdAt      보낸 시각
     */
    public record Item(String messageId, String nickname, String avatarUrl, String avatarStillUrl, StockChatMessageView.Sticker sticker, Instant createdAt) {
    }
}
