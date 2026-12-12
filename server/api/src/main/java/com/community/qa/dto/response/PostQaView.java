package com.community.qa.dto.response;

import com.community.comment.dto.response.CommentView;
import java.time.Instant;

/**
 * 질문 글 상세의 질문 칸({@code GET /api/posts/{id}/qa} — ai-robot-lab-contract 「질문·답변」). 화면 목업 타입 {@code PostVerifyView}(answer · workedCount · failedCount · myVote ·
 * pickedId · canPick)에 상태·AI 답 차례·바꾸기 칸을 더했다.
 *
 * @param status       UNSOLVED · SOLVED(채택한 답이 있다 — AI 첫 답이어도)
 * @param aiState      AI 첫 답 차례 — WAITING(아직 만드는 중 · 검수 중 — {@code answerDueAt} 까지 목표) · ANSWERED({@code answer} 있음) · SKIPPED(달지 않는다 — {@code skipReason})
 * @param skipReason   SKIPPED 의 까닭 — OFF(도우미 없음·꺼짐) · GUEST(비회원 글) · SECRET(비밀글) · OPTED_OUT(글쓴이가 AI 제외 설정) · NOT_ELIGIBLE(AI 회원 글) · EXPIRED(판정 범위 24시간 지남) ·
 *                     RISK(위험 낱말) · MEMBER_LIMIT(회원 하루 상한) · SITE_LIMIT(사이트 하루 상한) · FAILED(끝내 못 만듦) · REJECTED(검수에서 버림) · UNAVAILABLE(글 상태) ·
 *                     REMOVED(달았던 답을 운영자가 지움). 그 밖은 null
 * @param answerDueAt  AI 답 목표 시각(글 + 10분, UTC) — WAITING 일 때만, 그 밖 null
 * @param answer       AI 첫 답(댓글 모양 그대로 — 작성자 = 도우미 AI 회원, {@code author.ai} 로 AI 배지. 숨긴 답은 숨김 자리) — 없으면 null
 * @param workedCount  「해 봤더니」 됐어요 수(상태와 무관)
 * @param failedCount  안 됐어요 수
 * @param myVote       내 표 WORKED · FAILED — 없거나 비로그인 null
 * @param canVote      보는 사람이 「해 봤더니」를 누를 수 있다(로그인 · 숨기지 않은 AI 답이 있다 — 글쓴이 포함)
 * @param pickedId     채택한 답의 댓글 ID(AI 첫 답 {@code answer.id} 일 수도) — 없으면 null
 * @param pickedAt     채택한 시각 — 없으면 null
 * @param canPick      보는 사람이 지금 답을 고를 수 있다(글쓴이 · 채택 없음 — 처음이거나 취소한 뒤)
 * @param canChange    보는 사람이 지금 채택을 취소하거나 다른 답으로 바꿀 수 있다(글쓴이 · 채택 있음 · 그 한 번을 아직 안 씀 · 처음 채택 + 24시간 안)
 * @param changeUntil  바꾸기·취소 마감(처음 채택 + 24시간) — {@code canChange} 일 때만, 그 밖 null
 */
public record PostQaView(String status, String aiState, String skipReason, Instant answerDueAt, CommentView answer, int workedCount, int failedCount, String myVote,
                         boolean canVote, String pickedId, Instant pickedAt, boolean canPick, boolean canChange, Instant changeUntil) {
}
