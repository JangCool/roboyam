/**
 * 즐겨찾기 API 가 주고받는 모양(`docs/features/board-favorites-contract.md` — 「API」·「메뉴 링크 항목 즐겨찾기 — 2026-12-12」).
 * 즐겨찾기 하나 = 게시판(`kind: 'BOARD'`) 또는 공개 메뉴의 링크 항목(`kind: 'LINK'` — 사이트 안 주소 `PATH` 항목). 둘이 한 차례·한 한도를 나눈다.
 * ⚠ ID 는 문자열이다(Snowflake 64비트). 숫자로 바꾸지 않는다.
 */

/** 즐겨찾기한 게시판 */
export interface BoardFavoriteBoardItem {
    kind: 'BOARD';
    boardId: string;
    /** 게시판 코드 — 메뉴 항목(`MenuBoardRef.slug`)과 맞춰 이름·색 점·링크를 찾는다 */
    slug: string;
}

/**
 * 즐겨찾기한 메뉴 링크 항목(공개 메뉴 `main` 의 `PATH` 항목, 예: 불장연구소 「공시 소식」 `/stock/disclosures`).
 * 화면은 `menuNodeId` 로 공개 메뉴 항목(`MenuItemNode.id`)을 찾아 그린다 — 나머지 칸은 그 항목의 표시 값과 같고, 찾지 못할 때의 대신이다.
 */
export interface BoardFavoriteLinkItem {
    kind: 'LINK';
    /** 메뉴 노드 ID — 공개 메뉴 항목의 `id` */
    menuNodeId: string;
    label: string;
    nameEn: string | null;
    /** 사이트 안 주소 */
    path: string;
    matchPrefix: boolean;
    newTab: boolean;
    /** Tabler 아이콘 이름(없으면 null) */
    icon: string | null;
    /** 점 색(없으면 null) */
    dotColor: string | null;
}

/** 즐겨찾기 하나 — 차례는 배열 차례(맨 앞 = 즐겨찾기 줄 맨 앞) */
export type BoardFavoriteItem = BoardFavoriteBoardItem | BoardFavoriteLinkItem;

/** `GET /api/me/board-favorites` · `PUT` 응답 — 회원이 정한 차례. 빈 배열 = 회원이 모두 뺐다(저장한 적 없는 회원은 서버가 기본 목록(게시판만)을 넣어 준다) */
export interface BoardFavoritesResponse {
    items: BoardFavoriteItem[];
}

/** `PUT` 요청의 항목 하나 — 응답 항목을 그대로 보내도 된다(서버는 `kind`·`boardId`·`menuNodeId` 만 본다) */
export type BoardFavoriteKey = { kind: 'BOARD'; boardId: string } | { kind: 'LINK'; menuNodeId: string };

/** `PUT /api/me/board-favorites` 요청 — 차례 전체를 바꾼다(새로 담은 것은 화면이 맨 앞에 넣어 보낸다) */
export interface BoardFavoritesReplaceRequest {
    items: BoardFavoriteKey[];
}

/** 회원당 즐겨찾기 한도(게시판 + 링크 항목 합쳐서) — 서버도 같은 수로 막는다(넘으면 400 `VALIDATION` `fields.items`). 화면은 담기 전에 막고 안내한다 */
export const BOARD_FAVORITES_MAX = 20;

/** 요청 항목으로 줄인다 */
export function boardFavoriteKey(item: BoardFavoriteItem): BoardFavoriteKey {
    return item.kind === 'BOARD' ? { kind: 'BOARD', boardId: item.boardId } : { kind: 'LINK', menuNodeId: item.menuNodeId };
}
