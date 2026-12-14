package com.community.site.dto.response;

/**
 * 공개 게시판 표시 기본값 — {@code /api/site/info} 의 {@code boardDisplay}(user-web {@code BoardDisplaySettings}).
 *
 * @param dateDisplay      날짜 표시 방식 STANDARD · RELATIVE(관리자 게시판 기본 설정 {@code dateDisplay})
 * @param newPostHours     「새 글」 표시 기준(시간) — 관리자 설정에 없는 값이라 서버 상수 24
 * @param listChipPosition 글 목록 말머리·상태 칩 위치의 사이트 기본 ABOVE · BEFORE · BELOW(관리자 게시판 기본 설정 {@code listChipPosition}, V169) —
 *                         섞인 목록(최신글·인기글·검색·가젯·팁 등)이 쓴다. 게시판 하나의 목록은 게시판 응답의 {@code chipPosition}(이미 푼 값)을 쓴다
 * @param likeHighlight    글 목록 윗줄 추천 수가 이 값 이상이면 강조(관리자 {@code listLikeHighlight}, V170). 0 = 강조 안 함
 * @param viewHighlight    글 목록 윗줄 조회 수가 이 값 이상이면 강조(관리자 {@code listViewHighlight}, V170). 0 = 강조 안 함
 * @param highlightColor   강조 색 {@code #rrggbb}(소문자, 관리자 {@code listHighlightColor}, 기본 {@code #e5484d})
 * @param listPrefixStyle  글 목록 말머리 모양의 사이트 기본 TEXT · MUTED · COLOR(관리자 게시판 기본 설정 {@code listPrefixStyle}, V195) — 섞인 목록이 쓴다.
 *                         게시판 하나의 목록·글 보기는 게시판 응답의 {@code prefixStyle}(이미 푼 값)을 쓴다
 * @param commentDelayNotice 비회원 댓글 공개 지연 안내 문구 방식 TIME(남은 시간 — 댓글의 {@code visibleAt} 으로 센다) · LOGIN(로그인 안내)(관리자 게시판 기본 설정
 *                         {@code commentDelayNotice}, V199) — 사이트 전체 값 하나
 * @param likeLabel        추천 이름(관리자 게시판 기본 설정 「추천 이름」 {@code commentLikeLabel}, 1~10자) — 댓글 단추와 같이 글 추천 단추·목록의 「추천 n」에도 쓴다
 *                         (사용자 2026-12-14 「글 추천도 바꿔」 — 떡상). null = 화면 기본 이름(「추천」)
 */
public record BoardDisplayView(String dateDisplay, int newPostHours, String listChipPosition, int likeHighlight, int viewHighlight, String highlightColor,
                               String listPrefixStyle, String commentDelayNotice, String likeLabel) {

    public static final int NEW_POST_HOURS = 24;
}
