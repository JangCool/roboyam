package com.community.history.dto.response;

import com.community.pioneer.dto.PioneerBoardRef;
import com.community.pioneer.dto.response.PioneerHolderView;
import java.time.Instant;
import java.util.List;

/**
 * {@code GET /api/history/boards/{slug}} — 역사관 게시판 연혁 카드.
 *
 * @param openedAt   열린 날(게시판 열림 기록 — 없으면 게시판을 만든 시각)
 * @param postCount  보이는 글 수
 * @param entryCount 그 게시판에 걸린 보이는 기록 수
 * @param holders    개척자 자리 주인(확정·전설 — 기능이 꺼졌으면 빈 목록)
 */
public record BoardHistoryView(PioneerBoardRef board, Instant openedAt, long postCount, long entryCount, List<PioneerHolderView> holders) {
}
