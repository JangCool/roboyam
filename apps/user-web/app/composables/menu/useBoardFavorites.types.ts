/**
 * 즐겨찾기 상태(`useBoardFavorites`)가 쓰는 타입.
 */

/**
 * 즐겨찾기 열쇠 — 게시판과 메뉴 링크 항목을 한 줄로 가른다. 게시판 `board:<slug>` · 링크 항목(공개 메뉴의 `PATH` 항목) `link:<menuNodeId>`.
 * ☆·반짝임·편집의 차례가 모두 이 열쇠로 말한다(`docs/features/board-favorites-contract.md` 「메뉴 링크 항목 즐겨찾기 — 2026-12-12」).
 */
export type BoardFavoriteKeyText = `board:${string}` | `link:${string}`;
