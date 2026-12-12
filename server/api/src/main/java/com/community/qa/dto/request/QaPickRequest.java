package com.community.qa.dto.request;

/** {@code PUT /api/posts/{id}/qa/pick} 본문 — 채택할 답의 댓글 ID(문자열 — AI 첫 답 또는 사람 원댓글) */
public record QaPickRequest(String commentId) {
}
