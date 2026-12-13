import type {
    AdminHistoryCorrectionRequest,
    AdminHistoryCreateRequest,
    AdminHistoryEntry,
    AdminHistoryHiddenRequest,
    AdminHistoryPage,
    AdminHistoryQuery,
} from '~/composables/history/api/useHistoryAdminApi.types';

/**
 * 아이로빗 역사관 관리 API(관리자) — 서버 주소 문자열(`/api/admin/history…`)이 있는 **유일한 곳**이다. 상태는 없다.
 * 계약 `docs/features/pioneer-history-contract.md` 「API › admin」. 권한은 서버가 판정한다(보기 `history.read` · 쓰기·정정·숨김 `history.manage`).
 * 기록은 지우지 않는다 — 고칠 때는 정정을 덧붙이고(원문 그대로), 숨김은 사유 필수 + 감사 기록.
 *
 *  - `GET  /api/admin/history?kind&board&cursor&size` → `{ items, nextCursor }`(숨긴 기록 포함)
 *  - `POST /api/admin/history` `{ occurredAt, title, titleEn, boardId }` → 만든 기록(OPS)
 *  - `POST /api/admin/history/{id}/corrections` `{ body }`
 *  - `PUT  /api/admin/history/{id}/hidden` `{ hidden, reason }`
 */
const ROOT = '/api/admin/history';
const PATH = {
    root: ROOT,
    corrections: (id: string) => `${ROOT}/${encodeURIComponent(id)}/corrections`,
    hidden: (id: string) => `${ROOT}/${encodeURIComponent(id)}/hidden`,
};

export function useHistoryAdminApi() {
    const auth = useAdminAuthApi();
    const client = useApiClient({ refreshCsrf: () => auth.me() });

    return {
        /** 기록 한 쪽(최근 것부터) */
        list: (query: AdminHistoryQuery): Promise<AdminHistoryPage> =>
            client.get<AdminHistoryPage>(PATH.root, { query: { kind: query.kind || undefined, board: query.board || undefined, cursor: query.cursor || undefined, size: query.size } }),

        /** 운영 기록 쓰기 */
        create: (body: AdminHistoryCreateRequest): Promise<AdminHistoryEntry> => client.post<AdminHistoryEntry>(PATH.root, body),

        /** 정정 덧붙이기(원문은 그대로 남는다) */
        addCorrection: (id: string, body: AdminHistoryCorrectionRequest): Promise<void> => client.post<void>(PATH.corrections(id), body),

        /** 숨기기·다시 보이기(사유 필수) */
        setHidden: (id: string, body: AdminHistoryHiddenRequest): Promise<void> => client.put<void>(PATH.hidden(id), body),
    };
}
