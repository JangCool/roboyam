package com.community.boardfavorite.dto.response;

/**
 * 즐겨찾기 게시판 하나 — user-web {@code BoardFavoriteItem}.
 *
 * @param boardId 게시판 ID(Snowflake 글자)
 * @param slug    게시판 코드 — 화면이 메뉴 항목과 맞춰 이름·색 점·링크를 찾는다
 */
public record BoardFavoriteItemResponse(String boardId, String slug) {
}
