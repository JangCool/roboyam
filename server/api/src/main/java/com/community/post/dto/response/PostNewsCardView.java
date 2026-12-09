package com.community.post.dto.response;

import java.util.List;

/**
 * 뉴스형 게시판(layout {@code NEWS}) 목록 한 줄의 덧붙임 칸(news-board-contract — [제목 → 한 줄 요약 → 원문 보기]).
 *
 * @param summary    한 줄 요약 — 본문 글자의 첫 문장(최대 {@code PostSummaries.MAX}자, 금지어 가림). 본문 글자가 없으면 null
 * @param sourceName 원문 출처 이름(글의 출처 칸 첫 줄 — 이름이 비면 null, 화면이 도메인)
 * @param sourceUrl  원문 주소(출처 칸 첫 줄 · http(s)) — 없으면 null(화면은 「원문 보기」를 빼고 글 상세로)
 * @param tags       글 태그(쓴 차례, 최대 {@code PostSummaries.TAGS_MAX}개 — 없으면 빈 목록)
 */
public record PostNewsCardView(String summary, String sourceName, String sourceUrl, List<String> tags) {
}
