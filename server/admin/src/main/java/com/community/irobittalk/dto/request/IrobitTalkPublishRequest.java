package com.community.irobittalk.dto.request;

/**
 * 질문 올리기 — {@code POST /api/admin/irobit-talk/publish {topic, boardId, body}} · {@code POST /candidates/{id}/publish {body, boardId}}(후보에서는 {@code topic} 을 쓰지 않는다 —
 * 후보의 주제, 없으면 그 게시판이 든 주제).
 *
 * @param boardId 게시판 ID(글자 또는 숫자 글자)
 * @param body    질문 1~100자 — 글 제목이 된다
 */
public record IrobitTalkPublishRequest(String topic, String boardId, String body) {
}
