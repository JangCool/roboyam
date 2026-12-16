package com.community.board.dto.response;

import java.util.List;

/**
 * {@code POST /api/admin/boards/bulk-active} — 게시판마다 따로 처리한 결과(요청 차례, 같은 ID 는 한 번만).
 *
 * @param done   처리한 게시판의 새 줄(이미 그 상태였던 것도 포함)
 * @param failed 못 한 ID 와 까닭 코드(예: {@code BOARD_NOT_FOUND})
 */
public record BoardBulkResultView(List<BoardListItemView> done, List<Failure> failed) {

    public record Failure(String id, String code) {
    }
}
