package com.community.irobittalk.dto.request;

/**
 * AI 초안 — {@code POST /api/admin/irobit-talk/ai-drafts}(irobit-talk-contract).
 *
 * @param days        근거 기간(한국 시각 어제 0시~오늘 0시를 며칠 뒤로, 1~7, 기본 1)
 * @param sourceCount 근거 글 수(조회수 상위, 1~10, 기본 5)
 * @param count       만들 질문 수(1~5, 기본 3)
 */
public record IrobitTalkAiDraftRequest(String topic, String boardId, Integer days, Integer sourceCount, Integer count) {
}
