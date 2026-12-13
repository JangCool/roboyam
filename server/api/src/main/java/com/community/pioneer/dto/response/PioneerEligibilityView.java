package com.community.pioneer.dto.response;

/**
 * {@code GET /api/boards/{slug}/pioneer-eligibility} — 이 게시판에 지금 글을 쓰면 개척자 줄에 서는가.
 *
 * @param reason 설 수 없는 까닭 — FEATURE_OFF · BOARD_OFF · GUEST · NOT_VERIFIED · GRADE · ALREADY · MAX_BOARDS · ENDED · EXCLUDED(AI·운영팀 계정, 계약 밖 덧붙임). 설 수 있으면 null
 */
public record PioneerEligibilityView(boolean canQueue, String reason, int holdDays, int minBodyChars, int pointMultiplier, int highlightPerMonth) {
}
