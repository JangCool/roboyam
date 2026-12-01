/**
 * 게시판 즐겨찾기 API 가 주고받는 모양(서버 후보 — `docs/features/board-favorites-contract.md`).
 * ⚠ ID 는 문자열이다(Snowflake 64비트). 숫자로 바꾸지 않는다.
 */

/** 즐겨찾기 게시판 하나 — 차례는 배열 차례(맨 앞 = 즐겨찾기 줄 맨 앞) */
export interface BoardFavoriteItem {
    boardId: string;
    /** 게시판 코드 — 메뉴 항목(`MenuBoardRef.slug`)과 맞춰 이름·색 점·링크를 찾는다 */
    slug: string;
}

/** `GET /api/me/board-favorites` · `PUT` 응답 — 회원이 정한 차례. 빈 배열 = 회원이 모두 뺐다(저장한 적 없는 회원은 서버가 기본 목록을 넣어 준다) */
export interface BoardFavoritesResponse {
    items: BoardFavoriteItem[];
}

/** `PUT /api/me/board-favorites` 요청 — 차례 전체를 바꾼다(새로 담은 것은 화면이 맨 앞에 넣어 보낸다) */
export interface BoardFavoritesReplaceRequest {
    boardIds: string[];
}

/** 회원당 즐겨찾기 한도 — 서버도 같은 수로 막는다(넘으면 400 `VALIDATION` `fields.boardIds`). 화면은 담기 전에 막고 안내한다 */
export const BOARD_FAVORITES_MAX = 20;
