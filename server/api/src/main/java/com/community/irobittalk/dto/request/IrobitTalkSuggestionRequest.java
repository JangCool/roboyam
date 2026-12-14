package com.community.irobittalk.dto.request;

/**
 * {@code POST /api/irobit-talk/suggestions}(irobit-talk-contract) — 회원의 질문 제안.
 *
 * @param body   제안 질문 1~100자(앞뒤 공백 정리)
 * @param postId 지금 보던 한 줄 토크 글 ID(선택) — 그 글이 한 줄 토크 글이면 그 주제·게시판을 붙인다, 아니면 무시
 */
public record IrobitTalkSuggestionRequest(String body, String postId) {
}
