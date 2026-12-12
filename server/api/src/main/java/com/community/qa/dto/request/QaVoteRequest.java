package com.community.qa.dto.request;

/** {@code PUT /api/posts/{id}/qa/vote} 본문 — 「해 봤더니」 WORKED(됐어요) · FAILED(안 됐어요), 대소문자 무시 */
public record QaVoteRequest(String value) {
}
