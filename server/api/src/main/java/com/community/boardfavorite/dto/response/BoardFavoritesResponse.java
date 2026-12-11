package com.community.boardfavorite.dto.response;

import java.util.List;

/**
 * {@code GET}·{@code PUT /api/me/board-favorites} 응답 — 회원이 정한 차례(게시판·메뉴 링크 항목이 섞인 한 차례). 빈 배열 = 회원이 모두 뺐다(채운 적 없는 회원은 서버가 기본 목록을 넣어 준다).
 * 공개 메뉴에서 그 회원에게 보이지 않는 게시판·링크 항목(꺼짐·권한·지워진 항목)은 빠진다(저장 줄은 다음 저장 때까지 남는다).
 */
public record BoardFavoritesResponse(List<BoardFavoriteItemResponse> items) {
}
