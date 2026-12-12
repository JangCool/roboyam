package com.community.post.dto.response;

/**
 * 글 줄의 질문·답변 표시(user-web 후보 {@code PostRow.qa} — ai-robot-lab-contract 「질문·답변」). 「질문·답변 쓰기」 게시판 글만, 그 밖·숨긴 글은 줄의 {@code qa} 가 null.
 *
 * @param status UNSOLVED(채택한 답 없음) · SOLVED(글쓴이가 답 하나를 채택했다 — AI 첫 답이어도)
 */
public record PostQaRowView(String status) {
}
