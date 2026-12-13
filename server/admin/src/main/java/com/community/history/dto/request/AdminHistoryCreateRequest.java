package com.community.history.dto.request;

import java.time.Instant;

/** {@code POST /api/admin/history} — 운영 기록(OPS). 제목 1~120자, titleEn 120자 이하, boardId 는 게시판 ID(문자열, 비우면 사이트 전체) */
public record AdminHistoryCreateRequest(Instant occurredAt, String title, String titleEn, String boardId) {
}
