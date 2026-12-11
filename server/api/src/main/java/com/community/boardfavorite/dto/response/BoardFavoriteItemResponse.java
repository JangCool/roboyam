package com.community.boardfavorite.dto.response;

/**
 * 즐겨찾기 하나 — user-web {@code BoardFavoriteItem}. 게시판({@code kind: 'BOARD'}) 또는 공개 메뉴 링크 항목({@code kind: 'LINK'}, V327)이고 둘이 한 차례를 나눈다.
 */
public sealed interface BoardFavoriteItemResponse permits BoardFavoriteItemResponse.Board, BoardFavoriteItemResponse.Link {

    String KIND_BOARD = "BOARD";
    String KIND_LINK = "LINK";

    /** {@code BOARD} · {@code LINK} */
    String kind();

    /**
     * 게시판.
     *
     * @param boardId 게시판 ID(Snowflake 글자)
     * @param slug    게시판 코드 — 화면이 메뉴 항목과 맞춰 이름·색 점·링크를 찾는다
     */
    record Board(String kind, String boardId, String slug) implements BoardFavoriteItemResponse {

        public static Board of(long boardId, String slug) {
            return new Board(KIND_BOARD, Long.toString(boardId), slug);
        }
    }

    /**
     * 공개 메뉴 {@code main} 의 링크 항목(사이트 안 주소 {@code PATH}) — 표시 값은 그 사람이 보는 공개 메뉴 항목({@code GET /api/menu} 의 같은 노드)과 같다.
     * 화면은 {@code menuNodeId} 로 메뉴 항목을 찾아 그리고, 이 값들은 찾지 못할 때의 대신이다.
     *
     * @param menuNodeId  메뉴 노드 ID(Snowflake 글자 — 공개 메뉴 항목의 {@code id})
     * @param label       이름
     * @param nameEn      영문명(없으면 null)
     * @param path        사이트 안 주소(예: {@code /stock/disclosures})
     * @param matchPrefix 그 아래 주소에서도 밝히는가(메뉴 항목과 같음)
     * @param newTab      새 탭으로 여는가
     * @param icon        아이콘(Tabler 이름, 없으면 null)
     * @param dotColor    점 색(없으면 null)
     */
    record Link(String kind, String menuNodeId, String label, String nameEn, String path, boolean matchPrefix, boolean newTab, String icon,
                String dotColor) implements BoardFavoriteItemResponse {

        public static Link of(String menuNodeId, String label, String nameEn, String path, boolean matchPrefix, boolean newTab, String icon, String dotColor) {
            return new Link(KIND_LINK, menuNodeId, label, nameEn, path, matchPrefix, newTab, icon, dotColor);
        }
    }
}
