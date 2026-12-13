/**
 * 아이로빗 역사관 관리(관리자) 요청·응답 모양 — 계약 `docs/features/pioneer-history-contract.md` 「역사관」·「API › admin」.
 * 목록 한 줄은 공개 `GET /api/history` 의 한 줄에 숨김 칸(`hidden`·`hiddenReason`)을 더한 모양으로 가정한다.
 */

/** 기록 종류 */
export type HistoryKind = 'BOARD_OPEN' | 'FIRST_POST' | 'PIONEER_CONFIRMED' | 'PIONEER_PASSED' | 'PIONEER_DEAD' | 'MILESTONE' | 'OPS';

export const HISTORY_KINDS: readonly HistoryKind[] = ['BOARD_OPEN', 'FIRST_POST', 'PIONEER_CONFIRMED', 'PIONEER_PASSED', 'PIONEER_DEAD', 'MILESTONE', 'OPS'];

/** 회원 표시(계약 공통 `member`) + 개척자 순위 */
export interface HistoryMember {
    memberId: string;
    nickname: string | null;
    avatarUrl: string | null;
    avatarStillUrl: string | null;
    private: boolean;
    dead: boolean;
    rank?: number | null;
    first?: boolean;
}

export interface HistoryBoardRef {
    slug: string;
    name: string;
    icon?: string | null;
    color?: string | null;
    /** 지워진 게시판(이름은 박제) */
    gone: boolean;
}

export interface HistoryCorrection {
    body: string;
    createdAt: string;
}

/** `GET /api/admin/history` 한 줄 */
export interface AdminHistoryEntry {
    id: string;
    kind: HistoryKind;
    occurredAt: string;
    board: HistoryBoardRef | null;
    title: string;
    titleEn: string | null;
    members: HistoryMember[];
    post: { id: string; title: string; deleted: boolean } | null;
    corrections: HistoryCorrection[];
    hidden: boolean;
    hiddenReason: string | null;
}

/** 목록 거르기 — 빈 칸은 보내지 않는다 */
export interface AdminHistoryQuery {
    kind?: HistoryKind | null;
    /** 게시판 slug(공개 API 와 같은 칸 이름 `board`) */
    board?: string | null;
    cursor?: string | null;
    size?: number;
}

export interface AdminHistoryPage {
    items: AdminHistoryEntry[];
    nextCursor: string | null;
}

/** `POST /api/admin/history` — 운영 기록(OPS) 쓰기 */
export interface AdminHistoryCreateRequest {
    /** ISO 순간 */
    occurredAt: string;
    title: string;
    titleEn: string | null;
    /** 연결할 게시판 ID(선택) */
    boardId: string | null;
}

/** `POST /api/admin/history/{id}/corrections` */
export interface AdminHistoryCorrectionRequest {
    body: string;
}

/** `PUT /api/admin/history/{id}/hidden` */
export interface AdminHistoryHiddenRequest {
    hidden: boolean;
    reason: string;
}
