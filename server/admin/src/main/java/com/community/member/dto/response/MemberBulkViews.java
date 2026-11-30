package com.community.member.dto.response;

import java.util.List;
import java.util.Map;

/** 회원 여러 명 한 번에 처리의 응답 — admin-web {@code useMemberBulkApi.types.ts} 와 같은 이름 */
public final class MemberBulkViews {

    private MemberBulkViews() {
    }

    /**
     * 회원 하나에 들어갈 제재.
     *
     * @param kind       들어갈 제재 단계(건너뛰면 null)
     * @param skipStep   다음 단계보다 높은 제재(단계 건너뛰기)
     * @param skipReason 건너뛰는 까닭 — WITHDRAWN · ALREADY_BANNED · SUSPENDED_ONLY_BAN · STEP_TOO_LOW · BAN_PERMISSION
     */
    public record PlanLine(String memberNo, String nickname, String kind, boolean skipStep, String skipReason) {
    }

    public record Plan(List<PlanLine> lines, int applyCount) {
    }

    /**
     * 회원 하나의 처리 결과.
     *
     * @param outcome DONE(처리함) · PENDING(탈퇴 진행 중 — 남은 일) · SKIPPED(건너뜀) · FAILED(서버가 거절)
     * @param kind    들어간 제재(일괄 제재일 때)
     * @param message 건너뛴 까닭 코드(SKIPPED) · 서버 문구(FAILED) · 남은 일 요약(PENDING)
     */
    public record ResultLine(String memberNo, String nickname, String outcome, String kind, String message) {
    }

    public record Result(List<ResultLine> lines, Map<String, Integer> counts) {
    }
}
