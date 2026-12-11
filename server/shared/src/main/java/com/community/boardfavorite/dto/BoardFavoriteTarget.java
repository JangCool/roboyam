package com.community.boardfavorite.dto;

/**
 * 즐겨찾기 줄 하나가 가리키는 것 — 게시판 또는 공개 메뉴 {@code main} 의 링크 항목(V327, board-favorites-contract 「메뉴 링크 항목 즐겨찾기」). 둘 중 하나만 null 이 아니다.
 *
 * @param boardId    게시판 ID — 링크 항목이면 null
 * @param menuNodeId 메뉴 노드 ID({@code menu_nodes.id}) — 게시판이면 null
 */
public record BoardFavoriteTarget(Long boardId, Long menuNodeId) {

    public BoardFavoriteTarget {
        if ((boardId == null) == (menuNodeId == null)) {
            throw new IllegalArgumentException("게시판 ID 와 메뉴 노드 ID 중 하나만 있어야 한다");
        }
    }

    public static BoardFavoriteTarget board(long boardId) {
        return new BoardFavoriteTarget(boardId, null);
    }

    public static BoardFavoriteTarget link(long menuNodeId) {
        return new BoardFavoriteTarget(null, menuNodeId);
    }

    public boolean isBoard() {
        return boardId != null;
    }
}
