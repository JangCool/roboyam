package com.community.qa.entity;

/**
 * 질문의 AI 첫 답 차례({@code qa_posts.ai_state}, V329). 칸이 비면(NULL) 아직 판정 전이다.
 *
 * <ul>
 *   <li>{@link #WAITING} — 판정을 지나 하루 상한 안에 들었다. 실행기가 답을 만든다.</li>
 *   <li>{@link #REVIEW} — 답에 위험 낱말·개인정보 모양이 있어 검수 대기함으로 갔다(운영자가 게시하면 답이 붙는다). 실행기는 더 보지 않는다.</li>
 *   <li>{@link #ANSWERED} — 답(도우미의 원댓글)을 달았다.</li>
 *   <li>{@link #SKIPPED} — 달지 않는다({@code skip_reason}).</li>
 * </ul>
 */
public enum QaAiState {
    WAITING, REVIEW, ANSWERED, SKIPPED
}
