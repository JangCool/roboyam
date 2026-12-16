import type { AdminPostRef } from '~/composables/content/api/usePopularApi.types';
import type {
    HighlightAutoFillRequest,
    HighlightBoardPlace,
    HighlightBulkAction,
    HighlightBulkResult,
    HighlightCandidateQuery,
    HighlightCandidatesView,
    HighlightItem,
    HighlightListView,
    HighlightPlace,
    HighlightSaveRequest,
} from '~/composables/content/api/useHighlightApi.types';

/**
 * 하이라이트 API — 서버 주소(`/api/admin/highlights…`)가 있는 **유일한 곳**이다. 상태는 없다. 대표 이미지 바이트 올리기는 `useFileApi`(`purpose=HIGHLIGHT_IMAGE`).
 * 그 글의 찬반 토론 의견·고정 요청 관리는 토론 관리 API(`useDebateApi` — `/api/admin/debates/{postId}/…`)로 옮겼다(post-debate-contract).
 * 서버 `highlight.controller.HighlightController`. 계약: `docs/features/popular-highlight-contract.md` 「서버 구현 결과」. 조회 `highlight.read`, 바꾸기 `highlight.manage`.
 * 곳(`place` — home · tips · 가젯 페이지 키, 비우면 home)마다 목록·순서가 따로다(tips-contract 「서버 구현 결과」, V161).
 *   - `GET /api/admin/highlights?place=` → `{ place, visibleCount, total, items }`
 *   - `GET /places` → `[{ key, name, kind: HOME|TIPS|PAGE }]`(이름은 요청 언어)
 *   - `GET /post-search?q=&place=` → 그 곳에 아직 없는 지정할 수 있는 글 최대 10개(숫자 15~19자리면 글 번호, 아니면 제목 일부 2자 이상) · 400 `fields.q`
 *   - `GET /candidates?days=&minLikes=&boardId=&place=` → 그 곳에 없는 추천 많은 순 30개 · 400 `fields.days|minLikes|boardId`
 *   - `POST`(본문 `place` — 만든 뒤 못 바꿈, 없는 곳 400 `fields.place`) → 201 한 줄 · `PUT /{id}` → 200 한 줄(모든 칸) · 400 `fields.postId|title|summary|showUntil|imageFileId` · 400 `HIGHLIGHT_POST_INVALID` · 409 `HIGHLIGHT_DUPLICATE`(같은 곳 안에서만) · 404 `HIGHLIGHT_NOT_FOUND`
 *   - `PUT /order { place, ids }` → 204(그 곳 전체 ID 의 새 차례, 집합이 다르면 400 `fields.ids`) · `PUT /{id}/visible { visible }` → 200 한 줄 · `DELETE /{id}` → 204
 *   - `POST /bulk { action: HIDE|SHOW|DELETE, ids }` → 200 `{ done, failed: [{ id, code }] }`(하이라이트마다 따로, 1~100개 · 400 `fields.action|ids`)
 * 게시판 곳(board-recommend-contract — 곳 키 `board-{boardId}`, 일반 게시판만): 위 API 를 그대로 쓰고 목록 응답에 `board`(이름·자동 채우기)가, 곳 목록 줄에 `boardId`·`autoFill` 이 실린다.
 *   - `GET /boards` → `HighlightBoardPlace[]` — 게시판 곳을 열 수 있는 일반 게시판 전체(꺼진 게시판 포함, 게시판 차례 — 「+ 게시판 곳 추가」)
 *   - `PUT /places/{place}/auto-fill { autoFill }` → 200 `HighlightBoardPlace` — 「모자라면 추천 많은 글로 자동 채우기」 · 400 `fields.autoFill`
 */
const PATH = {
    root: '/api/admin/highlights',
    places: '/api/admin/highlights/places',
    boards: '/api/admin/highlights/boards',
    search: '/api/admin/highlights/post-search',
    candidates: '/api/admin/highlights/candidates',
    order: '/api/admin/highlights/order',
    bulk: '/api/admin/highlights/bulk',
    autoFill: (place: string) => `/api/admin/highlights/places/${encodeURIComponent(place)}/auto-fill`,
    one: (id: string) => `/api/admin/highlights/${encodeURIComponent(id)}`,
    visible: (id: string) => `/api/admin/highlights/${encodeURIComponent(id)}/visible`,
};

export function useHighlightApi() {
    const auth = useAdminAuthApi();
    const client = useApiClient({ refreshCsrf: () => auth.me() });

    return {
        /** 한 곳의 목록 */
        list: (place: string): Promise<HighlightListView> => client.get<HighlightListView>(PATH.root, { query: { place } }),

        /** 하이라이트를 놓을 수 있는 곳 */
        places: (): Promise<HighlightPlace[]> => client.get<HighlightPlace[]>(PATH.places),

        /** 지정할 수 있는 글 찾기 — 글 번호 또는 제목 일부, 그 곳에 아직 없는 글 */
        searchPosts: (q: string, place: string, signal?: AbortSignal): Promise<AdminPostRef[]> => client.get<AdminPostRef[]>(PATH.search, { query: { q, place }, signal }),

        /** 하이라이트 후보(추천 많은 글) */
        candidates: (query: HighlightCandidateQuery): Promise<HighlightCandidatesView> =>
            client.get<HighlightCandidatesView>(PATH.candidates, { query: { days: query.days, minLikes: query.minLikes, place: query.place, ...(query.boardId ? { boardId: query.boardId } : {}) } }),

        create: (body: HighlightSaveRequest): Promise<HighlightItem> => client.post<HighlightItem>(PATH.root, body),

        update: (id: string, body: HighlightSaveRequest): Promise<HighlightItem> => client.put<HighlightItem>(PATH.one(id), body),

        /** 한 곳의 전체 ID 를 새 차례로 */
        reorder: (place: string, ids: string[]): Promise<void> => client.put<void>(PATH.order, { place, ids }),

        /** 게시판 곳을 열 수 있는 일반 게시판 전체(꺼진 게시판 포함) */
        boards: (): Promise<HighlightBoardPlace[]> => client.get<HighlightBoardPlace[]>(PATH.boards),

        /** 게시판 곳의 자동 채우기 켜기·끄기 */
        setAutoFill: (place: string, body: HighlightAutoFillRequest): Promise<HighlightBoardPlace> => client.put<HighlightBoardPlace>(PATH.autoFill(place), body),

        setVisible: (id: string, visible: boolean): Promise<HighlightItem> => client.put<HighlightItem>(PATH.visible(id), { visible }),

        /** 하이라이트만 지운다(글·그 글의 토론·의견·입장은 그대로, 대표 이미지 파일은 지운다) */
        remove: (id: string): Promise<void> => client.del<void>(PATH.one(id)),

        /** 고른 하이라이트를 한 번에 노출 끄기(내리기)·켜기·지우기 — 하이라이트마다 따로 처리한 결과 */
        bulk: (action: HighlightBulkAction, ids: string[]): Promise<HighlightBulkResult> => client.post<HighlightBulkResult>(PATH.bulk, { action, ids }),
    };
}
