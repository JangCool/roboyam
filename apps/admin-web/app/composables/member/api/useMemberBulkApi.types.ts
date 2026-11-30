import type { ForceWithdrawReasonKind } from '~/composables/member/api/useMemberWithdrawalApi.types';
import type { SanctionKind } from '~/composables/sanction/api/useSanctionApi.types';

/**
 * 회원 관리 여러 명 한 번에 처리(아이로빗 추가 2026-11-30 — 서버 `MemberBulkActionService`).
 * 한 번에 최대 {@link MEMBER_BULK_MAX}명. 회원마다 따로 판정하고 따로 처리한다 — 한 명이 안 돼도 나머지는 진행하고, 결과를 회원별로 돌려준다.
 */
export const MEMBER_BULK_MAX = 100;

/**
 * 일괄 제재의 방식
 *  - NEXT: 각자 다음 단계(경고 → 경고 → 정지 3일 → 7일 → 30일 → 영구 — 회원마다 서버가 계산). 정지 중인 회원은 영구 정지만 줄 수 있어 건너뛴다.
 *  - SUSPEND_3|7|30: 모두 같은 기간 정지. 다음 단계가 더 높은 회원은 건너뛴다(낮은 제재 불가). 더 낮은 회원은 「단계 건너뛰기」(`sanction.ban`).
 *  - BAN: 모두 영구 정지(`sanction.ban`).
 */
export type MemberBulkSanctionMode = 'NEXT' | 'SUSPEND_3' | 'SUSPEND_7' | 'SUSPEND_30' | 'BAN';

/** 처리하지 않고 건너뛰는 까닭 */
export type MemberBulkSkipReason =
    /** 탈퇴했거나 탈퇴 진행 중 */
    | 'WITHDRAWN'
    /** 이미 영구 정지 */
    | 'ALREADY_BANNED'
    /** 정지 중 — 영구 정지만 줄 수 있다 */
    | 'SUSPENDED_ONLY_BAN'
    /** 고른 제재가 이 회원의 다음 단계보다 낮다 */
    | 'STEP_TOO_LOW'
    /** 단계 건너뛰기·영구 정지에 `sanction.ban` 권한이 없다 */
    | 'BAN_PERMISSION';

/** `POST /api/admin/members/bulk/sanctions/preview` 의 한 줄 — 회원마다 무엇이 들어갈지 */
export interface MemberBulkSanctionPlanLine {
    memberNo: string;
    nickname: string;
    /** 들어갈 제재 — 건너뛰면 null */
    kind: SanctionKind | null;
    /** 다음 단계보다 높은 제재(단계 건너뛰기) */
    skipStep: boolean;
    skipReason: MemberBulkSkipReason | null;
}

export interface MemberBulkSanctionPlan {
    lines: MemberBulkSanctionPlanLine[];
    /** 실제로 제재가 들어갈 수 */
    applyCount: number;
}

export interface MemberBulkSanctionRequest {
    memberNos: string[];
    mode: MemberBulkSanctionMode;
    /** 1~500자 — 회원 모두에게 그대로 전달된다 */
    reason: string;
    /** 영구 정지가 하나라도 들어가면 그 수(화면의 「영구 정지 N명」 확인) — 서버가 다시 센 수와 다르면 `400 fields.confirmCount` */
    confirmCount: number | null;
}

/** 회원 하나의 처리 결과 */
export type MemberBulkOutcome = 'DONE' | 'PENDING' | 'SKIPPED' | 'FAILED';

export interface MemberBulkResultLine {
    memberNo: string;
    nickname: string;
    outcome: MemberBulkOutcome;
    /** 들어간 제재(일괄 제재일 때) */
    kind?: SanctionKind | null;
    /** 건너뛴·실패한 까닭(서버 문구) — 탈퇴 PENDING 이면 남은 일 요약 */
    message: string | null;
}

export interface MemberBulkResult {
    lines: MemberBulkResultLine[];
    counts: Record<MemberBulkOutcome, number>;
}

export interface MemberBulkWithdrawRequest {
    memberNos: string[];
    reasonKind: ForceWithdrawReasonKind;
    /** 5~500자 — 운영 메모(회원에게 보이지 않는다) */
    memo: string;
    /** 고른 회원 수(화면의 「N명 탈퇴」 확인) — 다르면 `400 fields.confirmCount` */
    confirmCount: number;
}
