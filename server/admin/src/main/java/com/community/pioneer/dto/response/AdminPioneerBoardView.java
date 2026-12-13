package com.community.pioneer.dto.response;

/**
 * 개척자 게시판 한 줄({@code GET /api/admin/pioneers/boards} — 일반 게시판만).
 *
 * @param allowed     켤 수 있는 게시판
 * @param blockReason 켤 수 없는 까닭 NOTICE · OPS · SECRET · ANONYMOUS · ADULT(켤 수 있으면 null)
 * @param holders     자리 주인 수(순위 1~slots)
 * @param waiting     대기 명단 수(순위 slots 밖)
 */
public record AdminPioneerBoardView(String boardId, String slug, String name, String nameEn, String kind, boolean pioneerEnabled, boolean allowed, String blockReason,
                                    long holders, long waiting) {
}
