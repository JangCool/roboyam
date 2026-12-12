package com.community.stock.dto.response;

import java.util.List;

/**
 * {@code GET /api/stock/boards} — 주식 페이지가 잇는 게시판들(꺼졌거나 없는 게시판은 null·빠짐).
 *
 * @param talk 산업·주식(slug {@code stock}) — 일반 회원끼리 이야기
 * @param info 정보 게시판(운영 설정 {@code infoBoardSlug}, 기본 {@code stock} — shared V302 부터 산업·주식과 같은 게시판)
 * @param lecture 주식 강좌(slug {@code stock-lecture} 고정 — 운영 설정 없음)
 * @param rest 멘탈회복센터 게시판 — 1층({@code restBoardSlugs}, 기본 {@code stock-rest}) 다음 2층({@code restFloor2Slugs}, 기본 {@code video}) 차례
 */
public record StockBoardsView(Board talk, Board info, Board lecture, List<Board> rest) {

    /**
     * @param color 게시판 표시색 프리셋 이름(없으면 null — 자동)
     * @param emoji 게시판 목록 이모지(없으면 null) — 최신글 줄에서 사진 없는 글의 썸네일 자리(홈 최신글과 같다)
     */
    public record Board(String slug, String name, String nameEn, String color, String emoji) {
    }
}
