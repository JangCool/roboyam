import type { PioneerBoardRef, PioneerHolder, PioneerMember } from '~/composables/pioneer/api/usePioneerApi.types';

/**
 * 아이로빗 역사관(pioneer-history-contract 「역사관」·「API」) — 서버와 주고받는 모양. 칸 이름은 계약 그대로.
 */

/** 기록 종류 — 게시판 열림 · 첫 글 · 개척자 확정 · 이어받음 · 전설이 됨 · 이정표 · 운영 기록 */
export type HistoryKind = 'BOARD_OPEN' | 'FIRST_POST' | 'PIONEER_CONFIRMED' | 'PIONEER_PASSED' | 'PIONEER_DEAD' | 'MILESTONE' | 'OPS';

/** 기록에 나온 회원 — 회원 표시 + 개척자 순위(개척자 기록이 아니면 rank 0·first false 일 수 있다) */
export interface HistoryMember extends PioneerMember {
    rank: number | null;
    first: boolean;
}

/** 기록이 가리키는 글 — 지워진 글은 제목만 남고 `deleted` */
export interface HistoryPostRef {
    id: string;
    title: string;
    deleted: boolean;
}

/** 정정(원문은 그대로 두고 덧붙인다) */
export interface HistoryCorrection {
    body: string;
    createdAt: string;
}

/** 기록 한 줄 */
export interface HistoryEntry {
    id: string;
    kind: HistoryKind;
    occurredAt: string;
    board: PioneerBoardRef | null;
    title: string;
    titleEn: string | null;
    members: HistoryMember[];
    post: HistoryPostRef | null;
    corrections: HistoryCorrection[];
}

/** `GET /api/history?kind=&board=&cursor=&size=` */
export interface HistoryPage {
    items: HistoryEntry[];
    nextCursor: string | null;
}

/** `GET /api/history` 조건 — 빈 값은 보내지 않는다. `kind` 는 쉼표로 이은 종류(거르기 묶음 — 「개척자」 = 확정·이어받음·전설) */
export interface HistoryQuery {
    kind?: string;
    board?: string;
    cursor?: string;
    size?: number;
}

/** `GET /api/history/boards/{slug}` — 게시판 연혁 카드 */
export interface HistoryBoardChronicle {
    board: PioneerBoardRef;
    openedAt: string | null;
    postCount: number;
    entryCount: number;
    holders: PioneerHolder[];
}
