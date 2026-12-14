package com.community.pioneer.dto.response;

/**
 * {@code GET /api/boards/{slug}/pioneer-eligibility} — 이 게시판에 지금 글을 쓰면 개척자 줄에 서는가.
 *
 * @param reason    설 수 없는 까닭 — FEATURE_OFF · BOARD_OFF · GUEST · NOT_VERIFIED · LEVEL · POSTS · ALREADY · MAX_BOARDS · ENDED · EXCLUDED(AI·운영팀 계정, 계약 밖 덧붙임).
 *                  설 수 있으면 null
 * @param minLevel  줄 서기 최소 레벨(설정, V352)
 * @param minPosts  줄 서는 글을 포함한 최소 글 수(설정, V352)
 * @param postsLeft reason 이 POSTS 일 때 먼저 더 써야 하는 글 수(그 밖에는 0)
 */
public record PioneerEligibilityView(boolean canQueue, String reason, int holdDays, int minBodyChars, int pointMultiplier, int highlightPerMonth, int minLevel,
                                     int minPosts, long postsLeft) {
}
