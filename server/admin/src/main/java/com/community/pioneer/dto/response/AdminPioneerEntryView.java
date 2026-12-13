package com.community.pioneer.dto.response;

import com.community.pioneer.dto.PioneerMemberView;
import java.time.Instant;

/**
 * 게시판 줄 하나({@code GET /api/admin/pioneers/boards/{boardId}/entries} — 끝난 줄·무효 포함).
 *
 * @param rank             살아 있는 줄의 순위(끝난 줄 null)
 * @param status           PENDING · CONFIRMED · DEAD · VOID · STEPPED_DOWN · DISQUALIFIED
 * @param endReason        끝난 까닭(박탈이면 운영자 사유, 그 밖 STEPPED_DOWN · WITHDRAWN · POST_GONE · POST_HIDDEN · TOO_SHORT)
 * @param member           회원(운영자 화면 — 비공개 회원도 닉네임을 낸다)
 * @param nicknameSnapshot 전설이 될 때 박제한 닉네임
 * @param post             줄을 세운 글(없으면 null)
 */
public record AdminPioneerEntryView(String entryId, Integer rank, String status, Instant queuedAt, Instant confirmedAt, Instant endedAt, String endReason,
                                    PioneerMemberView member, String nicknameSnapshot, Post post) {

    public record Post(String id, String title, boolean deleted) {
    }
}
