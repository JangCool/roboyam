package com.community.post.dto.response;

import java.time.Instant;

/**
 * 게시판 글 목록의 「IROBIT 한 줄 토크」 고정 줄(irobit-talk-contract 「글 응답」) — 그 게시판의 가장 최근 한 줄 토크 말머리 글.
 * 게시판에 한 줄 토크 말머리가 있고 보이는 질문 글이 있을 때만(쪽·거르기와 무관), 없으면 목록 응답의 {@code irobitTalk} 가 null.
 *
 * @param title 금지어 가림 적용
 */
public record PostIrobitTalkView(String postId, String title, int commentCount, Instant createdAt) {
}
