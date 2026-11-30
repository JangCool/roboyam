package com.community.member.dto.request;

import java.util.List;

/**
 * 회원 여러 명 한 번에 처리(docs/features/member-bulk-actions-contract.md) — admin-web {@code useMemberBulkApi.types.ts} 와 같은 이름.
 * {@code memberNos} 는 회원 ID(문자열) 1~100개. 확인 칸 {@code confirmCount} 는 화면이 「영구 정지 N명」·「N명 탈퇴」로 보인 그 수다.
 */
public final class MemberBulkRequests {

    private MemberBulkRequests() {
    }

    /** {@code POST /api/admin/members/bulk/sanctions/preview} */
    public record SanctionPreview(List<String> memberNos, String mode) {
    }

    /** {@code POST /api/admin/members/bulk/sanctions} — 영구 정지가 하나라도 들어가면 {@code confirmCount} = 영구 정지될 회원 수 */
    public record Sanction(List<String> memberNos, String mode, String reason, Integer confirmCount) {
    }

    /** {@code POST /api/admin/members/bulk/withdrawals} — {@code confirmCount} = 고른 회원 수 */
    public record Withdraw(List<String> memberNos, String reasonKind, String memo, Integer confirmCount) {
    }
}
