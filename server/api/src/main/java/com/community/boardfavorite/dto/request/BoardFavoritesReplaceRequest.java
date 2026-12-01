package com.community.boardfavorite.dto.request;

import java.util.List;

/**
 * {@code PUT /api/me/board-favorites} — 차례 전체(맨 앞 = 즐겨찾기 줄 맨 앞). 검사는 서비스가 한다(보이는 게시판인지는 메뉴를 봐야 해서 — 모두 {@code fields.boardIds}).
 *
 * @param boardIds 게시판 ID 글자(Snowflake) — 빈 배열 허용(회원이 모두 뺌)
 */
public record BoardFavoritesReplaceRequest(List<String> boardIds) {
}
