import type {
    GroupAdminCreateRequest,
    GroupAdminCreateResult,
    GroupDetail,
    GroupImageUpload,
    GroupLeaderCandidateList,
    GroupListPage,
    GroupListQuery,
    GroupOpenRequestList,
} from '~/composables/group/api/useGroupAdminApi.types';

/**
 * 소모임 개설 승인·소모임 관리 API — 서버 주소 문자열(`/api/admin/groups…`)이 있는 **유일한 곳**이다. 상태는 없다.
 * 계약: community `docs/api-groups.md` 6-1·6-2·11-9 → 아이로빗 `docs/features/group-contract.md` 「관리자 화면」. 서버 연결됨(`server/admin`) — 이 머리말의 경로·칸·오류가 서버의 정본이다.
 *
 * 권한(아이로빗 코드 — 서버 `Permission`): 조회 `group.read`, 승인·반려·비활성화·다시 열기 `group.manage`. 없으면 `403 PERMISSION_DENIED`.
 *   - `GET  /api/admin/groups/requests` → `GroupOpenRequestList`(승인 대기, 오래된 신청이 위)
 *   - `POST /api/admin/groups/{id}/approve` → 204(신청자가 모임장·첫 멤버). `PENDING` 이 아니면 `404 GROUP_NOT_FOUND`
 *   - `POST /api/admin/groups/{id}/reject` `{ reason }`(1~200자 필수) → 204. `400 VALIDATION fields.reason` · `404 GROUP_NOT_FOUND`
 *   - `GET  /api/admin/groups?q=&status=&closed=&offline=&visibility=&page=&size=` → `GroupListPage`(최신순 고정, `counts` 는 검색어만 적용)
 *   - `GET  /api/admin/groups/{id}` → `GroupDetail`. 열림·비활성이 아니면 `404 GROUP_NOT_FOUND`
 *   - `POST /api/admin/groups/{id}/deactivate` `{ reason }`(1~200자 필수, 모임장에게 전달) → 204. `409 GROUP_ALREADY_INACTIVE` · `400 fields.reason`
 *   - `POST /api/admin/groups/{id}/reactivate` `{ memo }`(0~200자, 운영자만 봄) → 204. `409 GROUP_NOT_INACTIVE` · `400 fields.memo`
 * 응답 `Cache-Control: no-store`. 운영 로그(감사): `GROUP_APPROVE`·`GROUP_REJECT`·`GROUP_DEACTIVATE`·`GROUP_REACTIVATE`.
 *
 * 운영자 직접 개설(아이로빗 추가 2026-11-30, V275 — 서버 `GroupAdminCreateService`) — 권한 `group.manage`:
 *   - `GET  /api/admin/groups/leader-candidates?q=` → `GroupLeaderCandidateList`(닉네임 일부·이메일 전체·회원 ID, 2자 이상, 탈퇴 제외, 최대 20명 — 이메일은 가린 값). `400 fields.q`
 *   - `POST /api/admin/groups/images`(multipart `file`) → `201 GroupImageUpload`. `400 fields.file`
 *   - `POST /api/admin/groups` `GroupAdminCreateRequest` → `201 { id }` — 승인 없이 바로 열린다(모임장 = `leaderId`, 첫 멤버). 회원 개설 규칙·`group.create` 는 보지 않는다.
 *     `400 VALIDATION fields.<칸>`(leaderId — 없음·탈퇴·정지·이메일 미인증·홍보 전용 / name·description·boardId·capacity·imageFileId) · `409 GROUP_NAME_TAKEN`. 운영 로그 `GROUP_CREATE`.
 */
const PATH = {
    requests: '/api/admin/groups/requests',
    approve: (id: string) => `/api/admin/groups/${encodeURIComponent(id)}/approve`,
    reject: (id: string) => `/api/admin/groups/${encodeURIComponent(id)}/reject`,
    groups: '/api/admin/groups',
    group: (id: string) => `/api/admin/groups/${encodeURIComponent(id)}`,
    deactivate: (id: string) => `/api/admin/groups/${encodeURIComponent(id)}/deactivate`,
    reactivate: (id: string) => `/api/admin/groups/${encodeURIComponent(id)}/reactivate`,
    leaderCandidates: '/api/admin/groups/leader-candidates',
    images: '/api/admin/groups/images',
};

export function useGroupAdminApi() {
    const auth = useAdminAuthApi();
    const client = useApiClient({ refreshCsrf: () => auth.me() });

    return {
        /** 승인 대기 개설 신청 — 오래된 신청이 위 */
        requests: (signal?: AbortSignal): Promise<GroupOpenRequestList> =>
            client.get<GroupOpenRequestList>(PATH.requests, { signal }),

        /** 승인 → 신청자가 모임장·첫 멤버가 되고 소모임이 열린다(204) */
        approve: (id: string): Promise<void> =>
            client.post<void>(PATH.approve(id)),

        /** 반려(204) — 사유는 필수 1~200자이고 신청자에게 그대로 전달된다 */
        reject: (id: string, reason: string): Promise<void> =>
            client.post<void>(PATH.reject(id), { reason }),

        /** 소모임 관리 목록 — 열림·비활성, 최신순(개설일) */
        list: (query: GroupListQuery, signal?: AbortSignal): Promise<GroupListPage> =>
            client.get<GroupListPage>(PATH.groups, { query: { ...query }, signal }),

        /** 소모임 상세 — 읽기 전용 정보 + 비활성 기록 */
        detail: (id: string, signal?: AbortSignal): Promise<GroupDetail> =>
            client.get<GroupDetail>(PATH.group(id), { signal }),

        /** 비활성화(204) — 사유는 필수 1~200자이고 모임장에게 그대로 전달된다 */
        deactivate: (id: string, reason: string): Promise<void> =>
            client.post<void>(PATH.deactivate(id), { reason }),

        /** 다시 열기(204) — 메모는 선택 0~200자이고 운영자만 본다 */
        reactivate: (id: string, memo: string): Promise<void> =>
            client.post<void>(PATH.reactivate(id), { memo }),

        /** 모임장 후보 찾기 — 세울 수 없는 회원은 `blocked` 와 함께 온다 */
        leaderCandidates: (q: string, signal?: AbortSignal): Promise<GroupLeaderCandidateList> =>
            client.get<GroupLeaderCandidateList>(PATH.leaderCandidates, { query: { q }, signal }),

        /** 대표 이미지 올리기(201) — 돌아온 `fileId` 를 만들기 본문의 `imageFileId` 로 */
        uploadImage: (file: File): Promise<GroupImageUpload> => {
            const form = new FormData();
            form.append('file', file);
            return client.post<GroupImageUpload>(PATH.images, form);
        },

        /** 운영자 직접 개설(201) — 승인 없이 바로 열린다 */
        create: (body: GroupAdminCreateRequest): Promise<GroupAdminCreateResult> =>
            client.post<GroupAdminCreateResult>(PATH.groups, body),
    };
}
