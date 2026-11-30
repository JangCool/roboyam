package com.community.group.dto.response;

import java.util.List;

/**
 * {@code GET /api/admin/groups/leader-candidates?q=} — 모임장 후보(닉네임 일부 · 이메일 전체 · 회원 ID, 탈퇴 제외, 닉네임 순 최대 20명).
 *
 * @param items 후보. {@code email} 은 가린 값, {@code ledCount} 는 지금 모임장인 소모임 수(승인 대기·열림·비활성 — 참고),
 *              {@code blocked} 는 모임장으로 세울 수 없는 까닭(EMAIL_UNVERIFIED · RESTRICTED · BUSINESS — 소모임 쓰기 자격과 같은 차례), 세울 수 있으면 null
 */
public record GroupLeaderCandidateListView(List<Item> items) {

    public record Item(String memberId, String nickname, String email, GroupPersonView.GroupGradeView grade, long ledCount, String blocked) {
    }
}
