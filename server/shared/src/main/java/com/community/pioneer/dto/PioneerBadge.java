package com.community.pioneer.dto;

/**
 * 작성자 줄의 개척자 표시(pioneer-history-contract 「API」 {@code PostAuthorView.pioneer}) — 그 게시판의 자리 주인(확정·전설)일 때만.
 *
 * @param rank  자리(1부터)
 * @param first 1번 개척자(새싹 표시)
 * @param dead  전설이 된 개척자(탈퇴)
 */
public record PioneerBadge(int rank, boolean first, boolean dead) {
}
