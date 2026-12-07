package com.community.stock.dto.response;

import java.util.List;

/**
 * {@code GET /api/stock/rest} — 휴게소 사진 글. 보기 조건을 못 채우면 칸 수는 그대로 두고 사진 주소만 비운다(화면이 흐리게 덮는다).
 *
 * @param access    {@code ALL}·{@code MEMBER}·{@code ADULT}
 * @param boardSlug 「더보기」가 가는 게시판(설정의 첫 게시판) — 없으면 null
 */
public record StockRestListView(String access, String boardSlug, List<Item> items) {

    public record Item(String id, String title, String boardName, String boardNameEn, String imageUrl, int likeCount, int commentCount) {
    }
}
