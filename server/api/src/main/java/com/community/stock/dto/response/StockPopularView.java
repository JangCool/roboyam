package com.community.stock.dto.response;

import com.community.post.dto.response.PostFeedRowView;
import java.util.List;

/**
 * {@code GET /api/stock/popular} — 주식 인기글(정보 게시판 + 산업·주식, 휴게소 제외). 줄 모양은 최신글·인기글 목록 줄(user-web {@code PostFeedRow}) 그대로 —
 * 게시판은 {@code board.slug}·{@code board.name}·{@code board.nameEn}.
 */
public record StockPopularView(List<PostFeedRowView> items) {
}
