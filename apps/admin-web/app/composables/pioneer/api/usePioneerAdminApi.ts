import type {
    PioneerAdminBoard,
    PioneerAdminBoardList,
    PioneerAdminEntry,
    PioneerAdminEntryList,
    PioneerBoardToggleRequest,
    PioneerDisqualifyRequest,
    PioneerSettings,
    PioneerSettingsRequest,
} from '~/composables/pioneer/api/usePioneerAdminApi.types';

/**
 * 개척자 관리 API(관리자) — 서버 주소 문자열(`/api/admin/pioneers…`)이 있는 **유일한 곳**이다. 상태는 없다.
 * 계약 `docs/features/pioneer-history-contract.md` 「API › admin」. 권한은 서버가 판정한다(보기 `pioneer.read` · 바꾸기·박탈 `pioneer.manage`).
 *
 *  - `GET/PUT /api/admin/pioneers/settings` → `PioneerSettings`
 *  - `GET /api/admin/pioneers/boards` → 게시판마다 `{ boardId, slug, name, kind, pioneerEnabled, allowed, holders, waiting }`
 *  - `PUT /api/admin/pioneers/boards/{boardId}` `{ pioneerEnabled }`
 *  - `GET /api/admin/pioneers/boards/{boardId}/entries` → 전체 줄(대기 명단·끝난 줄 포함)
 *  - `POST /api/admin/pioneers/entries/{entryId}/disqualify` `{ reason }` → 204(감사 `PIONEER_DISQUALIFY`, 되돌리지 않는다)
 */
const ROOT = '/api/admin/pioneers';
const PATH = {
    settings: `${ROOT}/settings`,
    boards: `${ROOT}/boards`,
    board: (boardId: string) => `${ROOT}/boards/${encodeURIComponent(boardId)}`,
    entries: (boardId: string) => `${ROOT}/boards/${encodeURIComponent(boardId)}/entries`,
    disqualify: (entryId: string) => `${ROOT}/entries/${encodeURIComponent(entryId)}/disqualify`,
};

/** 목록 응답을 배열로 — 감싸는 모양이 계약에 정해져 있지 않아 배열·`{ items }`·`{ boards }` 를 모두 받는다 */
function boardsOf(res: PioneerAdminBoardList): PioneerAdminBoard[] {
    if (Array.isArray(res)) return res;
    return 'items' in res ? res.items : res.boards;
}
function entriesOf(res: PioneerAdminEntryList): PioneerAdminEntry[] {
    return Array.isArray(res) ? res : res.items;
}

export function usePioneerAdminApi() {
    const auth = useAdminAuthApi();
    const client = useApiClient({ refreshCsrf: () => auth.me() });

    return {
        /** 개척자 설정 */
        settings: (): Promise<PioneerSettings> => client.get<PioneerSettings>(PATH.settings),

        /** 개척자 설정 저장 — 칸 전부를 보낸다 */
        saveSettings: (body: PioneerSettingsRequest): Promise<PioneerSettings> => client.put<PioneerSettings>(PATH.settings, body),

        /** 게시판 목록(개척자 대상 여부·자리 주인 수·대기 수) */
        boards: async (): Promise<PioneerAdminBoard[]> => boardsOf(await client.get<PioneerAdminBoardList>(PATH.boards)),

        /** 게시판 개척자 대상 켜고 끄기 */
        setBoard: (boardId: string, body: PioneerBoardToggleRequest): Promise<void> => client.put<void>(PATH.board(boardId), body),

        /** 게시판 한 곳의 줄 전체 */
        entries: async (boardId: string): Promise<PioneerAdminEntry[]> => entriesOf(await client.get<PioneerAdminEntryList>(PATH.entries(boardId))),

        /** 박탈(사유 필수, 되돌리지 않는다) — 뒤 순번이 한 칸씩 올라 이어받는다 */
        disqualify: (entryId: string, body: PioneerDisqualifyRequest): Promise<void> => client.post<void>(PATH.disqualify(entryId), body),
    };
}
