package com.community.stock.dto.response;

import java.time.Instant;

/**
 * 채팅 한 줄(user-web {@code StockChatMessage}).
 *
 * @param nickname  회원 닉네임 — 비회원이면 빈 글자(화면이 {@code guestCode} 로 「손님-xxxx」)
 * @param level     회원 레벨 — 비회원이면 null
 * @param guestCode 비회원 4자 — 회원이면 null
 * @param stock     종목 태그 — 없으면 null
 * @param html      서버가 정화한 내용 HTML(허용: {@code strong} · {@code span style="color:팔레트값"}, 로보티콘은 토큰 글자) — 가렸으면 빈 글자
 * @param text      태그를 뗀 내용 — 가렸으면 빈 글자
 * @param image     붙은 이미지 — 없거나 가렸으면 null
 * @param mine      받는 사람이 보낸 것(회원 ID · 비회원 브라우저 ID 기준)
 * @param hidden    운영자가 가렸다
 */
public record StockChatMessageView(String id, String nickname, Integer level, String guestCode, StockChatStockView stock, String html, String text, Image image,
                                   Instant createdAt, boolean mine, boolean hidden) {

    /** 붙은 이미지 — 서버가 올린 그림 주소와 크기 */
    public record Image(String url, int width, int height) {
    }

    public StockChatMessageView withMine(boolean value) {
        return value == mine ? this : new StockChatMessageView(id, nickname, level, guestCode, stock, html, text, image, createdAt, value, hidden);
    }
}
