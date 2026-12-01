import type { BoardFavoritesReplaceRequest, BoardFavoritesResponse } from '~/composables/menu/api/useBoardFavoriteApi.types';

/**
 * 게시판 즐겨찾기 API(`docs/features/board-favorites-contract.md`) — 서버 주소 문자열이 있는 **유일한 곳**이다. 상태는 없다(상태는 `useBoardFavorites`). 서버 연결됨(2026-12-01).
 *
 *  - `GET /api/me/board-favorites` → `BoardFavoritesResponse`(회원이 정한 차례의 게시판 id·slug). 로그인 회원만(비회원 401 `UNAUTHENTICATED` — 화면은 부르지 않는다).
 *      **서버가 가입 시(또는 첫 조회 시) 기본 목록을 넣는다** — 기본 즐겨찾기 그룹(사이트 테마 메뉴 설정 `barGroupIds`, 비면 첫 최상위 그룹)의 게시판을 메뉴 차례대로(서버 `BoardFavoriteRules.defaults`).
 *      그래서 빈 배열은 「회원이 모두 뺐다」(또는 기본 목록이 빈 드문 경우)는 뜻이다.
 *      공개 메뉴에서 볼 수 없게 된 게시판은 서버가 빼서 주고, 화면도 한 번 더 메뉴 기준으로 거른다.
 *  - `PUT /api/me/board-favorites` `{ boardIds }` → `BoardFavoritesResponse` — 차례 전체 교체(담기·빼기·순서 바꾸기 모두 이것, CSRF 필요).
 *      400 `VALIDATION` `fields.boardIds` — `boardFavorite.boardIds.required|max|duplicate|unavailable`(문구는 서버가 준 것을 그대로 보인다). 한도 20(`BOARD_FAVORITES_MAX`).
 */
const PATH = {
    favorites: '/api/me/board-favorites',
};

export function useBoardFavoriteApi() {
    // CSRF 쿠키를 다시 받는 호출 — setup 문맥에서 미리 잡아 둔다(콜백 안에서 컴포저블을 부르지 않는다)
    const auth = useAuthApi();
    const client = useApiClient({ refreshCsrf: () => auth.me() });

    return {
        /** 내 즐겨찾기 게시판(차례대로) */
        list: (signal?: AbortSignal): Promise<BoardFavoritesResponse> => client.get<BoardFavoritesResponse>(PATH.favorites, { signal }),

        /** 차례 전체 바꾸기 — 담기(맨 앞에 넣어)·빼기·순서 바꾸기 */
        replace: (boardIds: readonly string[]): Promise<BoardFavoritesResponse> => client.put<BoardFavoritesResponse>(PATH.favorites, { boardIds: [...boardIds] } satisfies BoardFavoritesReplaceRequest),
    };
}
