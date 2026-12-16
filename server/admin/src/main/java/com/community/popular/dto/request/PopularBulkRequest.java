package com.community.popular.dto.request;

import java.util.List;

/**
 * {@code POST /api/admin/popular-posts/exclusions/bulk} — 고른 글을 한 번에 인기글에서 빼거나 다시 넣는다.
 *
 * @param action  {@code EXCLUDE}(빼기) · {@code RESTORE}(다시 넣기)
 * @param postIds 글 ID 1~100개(같은 ID 는 한 번만)
 * @param reason  빼기 사유 코드(EXCLUDE 만 — 한 개 빼기와 같은 검사, 모든 글에 같은 사유)
 * @param memo    빼기 메모(EXCLUDE 만, 선택 — OTHER 면 필수)
 */
public record PopularBulkRequest(String action, List<String> postIds, String reason, String memo) {
}
