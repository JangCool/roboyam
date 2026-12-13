package com.community.pioneer.dto.response;

import java.util.List;

/**
 * {@code GET /api/boards/{slug}/pioneers} — 게시판 개척자 띠.
 *
 * @param enabled       기능이 켜져 있다(꺼졌으면 띠를 숨긴다 — 그때 holders 는 빈 목록)
 * @param boardEligible 이 게시판이 개척자 대상이다(켜짐 + 켤 수 있는 게시판)
 * @param openSlots     빈 자리 수(slots − holders)
 * @param holdDays      확정까지 일수(안내 문구)
 * @param minBodyChars  확정 본문 최소 글자
 * @param pointMultiplier 포인트 배수
 * @param highlightPerMonth 한 달 강조 횟수
 */
public record BoardPioneersView(boolean enabled, boolean boardEligible, int slots, List<PioneerHolderView> holders, int openSlots, int holdDays, int minBodyChars,
                                int pointMultiplier, int highlightPerMonth) {
}
