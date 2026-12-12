package com.community.aimember.dto;

import java.util.List;

/**
 * 질문·답변 AI 첫 답 설정(관리자 — {@code GET/PUT /api/admin/ai-members/qa}, ai-robot-lab-contract 「질문·답변」). 화면은 아직 없다 — 이 API 로 정한다. ID 는 문자열.
 */
public final class AiQaAdminDtos {

    private AiQaAdminDtos() {
    }

    /**
     * 설정 보기.
     *
     * @param helperAiMemberId 지금 도우미 AI 회원 ID — 없으면 null(첫 답을 달지 않는다)
     * @param todayQueued      오늘(한국 날짜) 답 차례에 든 질문 수(사이트 전체 — 사이트 하루 상한이 세는 값)
     * @param boards           「질문·답변 쓰기」가 켜진 게시판(관리자 게시판 설정 {@code qaEnabled})
     * @param members          AI 회원 전부와 그중 도우미인 것({@code helper}) · 고를 수 있는가({@code selectable} — 상담사 · 동물 소리 · 속보 계정은 못 고른다) · 쉬는 이유(쉬지 않으면 null)
     */
    public record View(int memberDailyLimit, int siteDailyLimit, AiMemberViews.Range memberDailyRange, AiMemberViews.Range siteDailyRange, String helperAiMemberId,
                       long todayQueued, List<Board> boards, List<Member> members) {
    }

    public record Board(String boardId, String slug, String name, boolean active) {
    }

    public record Member(String aiMemberId, String userId, String nickname, String provider, String model, boolean enabled, boolean helper, boolean selectable,
                         boolean boardAllowed, String restingReason) {
    }

    /**
     * 저장 — 하루 상한은 회원 0~20 · 사이트 0~5000(0 = 받지 않음). 도우미는 하나(null · 빈 글자 = 없음 — 첫 답을 멈춘다).
     *
     * @param helperAiMemberId 도우미로 둘 AI 회원 ID
     */
    public record Save(Integer memberDailyLimit, Integer siteDailyLimit, String helperAiMemberId) {
    }
}
