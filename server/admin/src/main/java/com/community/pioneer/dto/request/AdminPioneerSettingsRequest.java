package com.community.pioneer.dto.request;

import java.time.Instant;

/**
 * {@code PUT /api/admin/pioneers/settings} — 빠진 숫자 칸은 지금 값 그대로. 범위: slots 1~10 · holdDays 1~60 · minBodyChars 0~5000 · highlightPerMonth 0~31 · highlightDays 1~30 ·
 * maxBoardsPerMember 1~100 · pointMultiplier 1~10 · minLevel 1~1000 · minPosts 0~1000.
 *
 * @param goLiveAt 시작일(비우면 처음 켤 때 그 시각)
 */
public record AdminPioneerSettingsRequest(Boolean enabled, Instant goLiveAt, Integer slots, Integer holdDays, Integer minBodyChars, Integer highlightPerMonth,
                                          Integer highlightDays, Integer maxBoardsPerMember, Integer pointMultiplier,
                                          Integer minLevel, Integer minPosts) {
}
