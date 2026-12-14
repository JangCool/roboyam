/**
 * 개척자 관리(관리자) 요청·응답 모양 — 계약 `docs/features/pioneer-history-contract.md` 「API › admin」.
 * 계약에 칸이 적히지 않은 응답(줄 목록의 칸 이름 등)은 계약의 표(`pioneer_entries`) 칸 이름을 카멜로 옮긴 가정이다.
 */

/** 줄 상태(`pioneer_entries.status`) */
export type PioneerEntryStatus = 'PENDING' | 'CONFIRMED' | 'VOID' | 'STEPPED_DOWN' | 'DISQUALIFIED' | 'DEAD';

/** `GET/PUT /api/admin/pioneers/settings` — 기본값은 계약 규칙 16 */
export interface PioneerSettings {
    enabled: boolean;
    /** 시작일(ISO 순간) — 처음 켤 때 비어 있으면 서버가 켠 시각으로 채운다 */
    goLiveAt: string | null;
    /** 게시판마다 자리 수(1~10) */
    slots: number;
    /** 확정까지 날 수 */
    holdDays: number;
    /** 확정에 필요한 최소 본문 글자(태그 뺀 글자) */
    minBodyChars: number;
    /** 한 달 강조 횟수 */
    highlightPerMonth: number;
    /** 강조 한 번의 날 수 */
    highlightDays: number;
    /** 한 사람이 자리를 가질 수 있는 최대 게시판 수 */
    maxBoardsPerMember: number;
    /** 글쓰기 포인트 배수(3 → 보너스 +2배) */
    pointMultiplier: number;
    /** 줄 서기 최소 레벨(1 = 조건 없음) */
    minLevel: number;
    /** 줄 서는 글을 포함한 최소 글 수(0·1 = 조건 없음) */
    minPosts: number;
}

export type PioneerSettingsRequest = PioneerSettings;

/** `GET /api/admin/pioneers/boards` 한 줄 */
export interface PioneerAdminBoard {
    boardId: string;
    slug: string;
    name: string;
    /** 영어 이름 — 계약에 없는 선택 칸(있으면 영어 화면에서 쓴다) */
    nameEn?: string | null;
    kind: string;
    pioneerEnabled: boolean;
    /** 개척자 대상이 될 수 있는가(공지·운영·비밀·익명·19금은 false) */
    allowed: boolean;
    /** 대상이 될 수 없는 까닭 코드 — 계약에 없는 선택 칸(NOTICE|OPS|SECRET|ANONYMOUS|ADULT). 없으면 일반 안내 */
    blockReason?: string | null;
    /** 자리 주인 수(살아 있는 줄 중 1~slots 번째) */
    holders: number;
    /** 대기 명단 수(slots 넘는 살아 있는 줄) */
    waiting: number;
}

/** `PUT /api/admin/pioneers/boards/{boardId}` */
export interface PioneerBoardToggleRequest {
    pioneerEnabled: boolean;
}

/** 회원 표시(계약 「API」 공통 `member`) */
export interface PioneerMember {
    memberId: string;
    nickname: string | null;
    avatarUrl: string | null;
    avatarStillUrl: string | null;
    private: boolean;
    dead: boolean;
}

/** `GET /api/admin/pioneers/boards/{boardId}/entries` 한 줄 — 살아 있는 줄·대기 명단·끝난 줄 모두 */
export interface PioneerAdminEntry {
    entryId: string;
    /** 살아 있는 줄의 순위(1부터) — 끝난 줄은 null */
    rank: number | null;
    status: PioneerEntryStatus;
    /** 줄 선 시각(ISO) */
    queuedAt: string;
    confirmedAt: string | null;
    endedAt: string | null;
    /** 끝난 사유(박탈 사유는 운영자가 쓴 글, 그 밖에는 서버 문구 또는 코드) */
    endReason: string | null;
    member: PioneerMember | null;
    /** 탈퇴(DEAD) 때 박제한 닉네임 */
    nicknameSnapshot: string | null;
    /** 줄을 세운 글 — 지워졌으면 `deleted` */
    post: { id: string; title: string; deleted: boolean } | null;
}

/** 줄 목록 응답 — 배열 또는 `{ items }` 둘 다 받는다(계약에 감싸는 모양이 적혀 있지 않다) */
export type PioneerAdminEntryList = PioneerAdminEntry[] | { items: PioneerAdminEntry[] };

/** 게시판 목록 응답 — 배열 또는 `{ items }` / `{ boards }` */
export type PioneerAdminBoardList = PioneerAdminBoard[] | { items: PioneerAdminBoard[] } | { boards: PioneerAdminBoard[] };

/** `POST /api/admin/pioneers/entries/{entryId}/disqualify` */
export interface PioneerDisqualifyRequest {
    reason: string;
}
