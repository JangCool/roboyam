import type {
    MemberBulkResult,
    MemberBulkSanctionMode,
    MemberBulkSanctionPlan,
    MemberBulkSanctionRequest,
    MemberBulkWithdrawRequest,
} from '~/composables/member/api/useMemberBulkApi.types';

/**
 * 회원 여러 명 한 번에 처리 — 서버 주소 문자열(`/api/admin/members/bulk/…`)이 있는 **유일한 곳**이다. 상태는 없다. 서버 `MemberBulkController`·`MemberBulkActionService`.
 *   - `POST /api/admin/members/bulk/sanctions/preview` `{ memberNos, mode }` → `MemberBulkSanctionPlan`(`sanction.manage` 또는 `sanction.ban`). 읽기만 — 실제 처리 때 다시 판정한다.
 *   - `POST /api/admin/members/bulk/sanctions` `MemberBulkSanctionRequest` → `MemberBulkResult` — 회원마다 한 명 제재와 같은 규칙·감사 `SANCTION_ISSUE`·알림 `SANCTION_ISSUED`(제 트랜잭션).
 *     영구 정지가 섞이면 `confirmCount` = 서버가 센 영구 정지 수(다르면 `400 fields.confirmCount`). 사유 `400 fields.reason`.
 *   - `POST /api/admin/members/bulk/withdrawals` `MemberBulkWithdrawRequest` → `MemberBulkResult`(`member.withdraw`) — 회원마다 한 명 강제 탈퇴와 같은 서비스(남은 일이 있으면 PENDING)·감사 `MEMBER_WITHDRAW_FORCE`.
 *     `400 fields.reasonKind|memo|confirmCount`.
 * 회원 1~100명(겹치면 하나로), 아니면 `400 fields.memberNos` · 방식 `400 fields.mode`. 한 명이 거절돼도 200 이고 그 줄이 FAILED(서버 문구) — 건너뛴 줄 `message` 는 까닭 코드.
 */
const PATH = {
    sanctionPreview: '/api/admin/members/bulk/sanctions/preview',
    sanctions: '/api/admin/members/bulk/sanctions',
    withdrawals: '/api/admin/members/bulk/withdrawals',
};

export function useMemberBulkApi() {
    const auth = useAdminAuthApi();
    const client = useApiClient({ refreshCsrf: () => auth.me() });

    return {
        /** 일괄 제재 미리보기 — 회원마다 들어갈 제재·건너뛸 까닭 */
        sanctionPlan: (memberNos: string[], mode: MemberBulkSanctionMode): Promise<MemberBulkSanctionPlan> =>
            client.post<MemberBulkSanctionPlan>(PATH.sanctionPreview, { memberNos, mode }),

        /** 일괄 제재 — 들어갈 회원만 처리, 나머지는 SKIPPED */
        sanction: (body: MemberBulkSanctionRequest): Promise<MemberBulkResult> =>
            client.post<MemberBulkResult>(PATH.sanctions, body),

        /** 일괄 강제 탈퇴 — 남은 일이 있으면 PENDING */
        withdraw: (body: MemberBulkWithdrawRequest): Promise<MemberBulkResult> =>
            client.post<MemberBulkResult>(PATH.withdrawals, body),
    };
}
