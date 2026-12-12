package com.community.home.dto.response.gadget;

import java.time.Instant;

/**
 * {@code GALLERY} 가젯의 한 칸 — user-web {@code GalleryItem}. 사진이 있는 보이는 글만.
 *
 * @param kind 움직이는 그림·영상 표시({@code GIF}·{@code VIDEO}) — 지금 서버는 가르지 않아 늘 null
 * @param prefix 말머리 이름(없으면 null) — 모바일 카드형 썸네일 왼쪽 위 뱃지(사용자 2026-12-13)
 */
public record GalleryItemView(String postId, String title, String thumbnailUrl, String kind, BoardRef board, int likeCount, Instant createdAt, String prefix) {

    public record BoardRef(String slug, String name, String nameEn) {
    }
}
