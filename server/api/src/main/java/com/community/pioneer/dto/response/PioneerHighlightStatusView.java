package com.community.pioneer.dto.response;

import java.time.Instant;

/**
 * {@code GET /api/posts/{id}/pioneer-highlight} — 이 글에 강조 버튼을 보일지.
 *
 * @param allowed 지금 켤 수 있다 — 확정 개척자 + 그 게시판 + 자기 글 + 지금 강조 중인 다른 글 없음 + 남은 횟수 &gt; 0
 * @param active  이 글이 지금 강조 중
 * @param endsAt  강조 끝 시각(강조 중이 아니면 null)
 * @param left    이번 달 남은 횟수
 */
public record PioneerHighlightStatusView(boolean allowed, boolean active, Instant endsAt, int left) {
}
