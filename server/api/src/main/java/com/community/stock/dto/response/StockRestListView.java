package com.community.stock.dto.response;

import java.time.Instant;
import java.util.List;

/**
 * {@code GET /api/stock/rest} — 멘탈회복센터 카드(1층·2층, stock-page-contract 「세션 정리 결정 — 1층·2층」). 보기 조건은 카드 전체에 하나 —
 * 못 채우면 칸 수는 그대로 두고 사진 주소만 비운다(화면이 흐리게 덮는다).
 *
 * @param access {@code ALL}·{@code MEMBER}·{@code ADULT}
 * @param floor1 1층(개미 응급실 — 설정 {@code restBoardSlugs}) 최근 글, 사진 없는 글 포함 — 보이는 게시판이 없으면 null
 * @param floor2 2층(현실도피 상영관 — 설정 {@code restFloor2Slugs}) 사진 있는 최근 글 — 설정이 비었거나 보이는 게시판이 없으면 null(2층 숨김)
 */
public record StockRestListView(String access, Floor floor1, Floor floor2) {

    /**
     * 한 층
     *
     * @param boardSlug 「더보기」가 가는 게시판(그 층 설정의 첫 게시판)
     */
    public record Floor(String boardSlug, List<Item> items) {
    }

    /**
     * @param hasImage 사진이 있는 글인가 — 막혀서 {@code imageUrl} 이 비어도 true(잠긴 사진 칸과 사진 없는 칸을 구별)
     * @param createdAt 작성 시각(목록 줄 날짜)
     */
    public record Item(String id, String title, String boardName, String boardNameEn, String imageUrl, boolean hasImage, int likeCount, int commentCount,
                       Instant createdAt) {
    }
}
