package com.community.stock.dto.response;

import java.util.List;

/**
 * {@code GET /api/stock/boards} — 주식 페이지가 잇는 게시판 셋(꺼졌거나 없는 게시판은 null·빠짐).
 *
 * @param talk 산업·주식(slug {@code stock}) — 일반 회원끼리 이야기
 * @param info 정보 게시판(운영 설정 {@code infoBoardSlug}, 기본 {@code stock-info})
 * @param rest 휴게소 게시판(운영 설정 {@code restBoardSlugs}, 기본 {@code stock-rest}) — 설정 차례
 */
public record StockBoardsView(Board talk, Board info, List<Board> rest) {

    public record Board(String slug, String name, String nameEn) {
    }
}
