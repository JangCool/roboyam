/**
 * 개척자 칭호(pioneer-history-contract 「API」 user) — 서버와 주고받는 모양. 칸 이름은 계약 그대로.
 * 회원 표시 `PioneerMember` 는 역사관(`useHistoryApi.types`)도 같이 쓴다.
 */

/** 회원 표시(계약 공통 `member`) — 비공개면 nickname·avatar null + `private: true`, 사망(탈퇴한 개척자)이면 박제 닉네임 + `dead: true`, avatar null */
export interface PioneerMember {
    memberId: string | null;
    nickname: string | null;
    avatarUrl: string | null;
    avatarStillUrl: string | null;
    private: boolean;
    dead: boolean;
}

/** 작성자 줄 개척자 표시(`PostAuthorView.pioneer`) — 그 게시판 목록·그 게시판 글·그 글의 댓글에서만 서버가 채운다(표시 규칙 12 는 서버가 적용) */
export interface AuthorPioneer {
    /** 자리 순위 1~3 */
    rank: number;
    /** 1번 개척자(새싹 표시) */
    first: boolean;
    /** 전설이 된 개척자(탈퇴) — 유령 */
    dead: boolean;
}

/** 줄 상태 — 확정 · 확정 대기 · 전설이 됨 */
export type PioneerHolderStatus = 'CONFIRMED' | 'PENDING' | 'DEAD';

/** 게시판 개척자 띠의 자리 주인 한 명 */
export interface PioneerHolder {
    rank: number;
    first: boolean;
    status: PioneerHolderStatus;
    confirmedAt: string | null;
    member: PioneerMember;
}

/** `GET /api/boards/{slug}/pioneers` — 기능이 꺼졌거나 대상이 아니면 `enabled:false`·`boardEligible:false` 로 띠를 숨긴다 */
export interface BoardPioneers {
    enabled: boolean;
    boardEligible: boolean;
    slots: number;
    holders: PioneerHolder[];
    openSlots: number;
    /** (계약 밖 — 서버 후보) 확정까지 날 수·본문 최소 글자. 오면 빈 게시판 안내에 숫자로 보이고, 없으면 숫자 없이 */
    holdDays?: number | null;
    minBodyChars?: number | null;
    /** (계약 밖 — 서버 후보) 포인트 배수·한 달 강조 횟수 — 오면 혜택 칩에 숫자로(「포인트 3배」), 없으면 숫자 없이 */
    pointMultiplier?: number | null;
    highlightPerMonth?: number | null;
}

/** 대표 칭호와의 관계(내 칭호 「개척자 표시」) — 개척자만(기본) · 둘 다 · 대표 칭호만 */
export type PioneerDisplay = 'PIONEER_ONLY' | 'BOTH' | 'TITLE_ONLY';

/** 개척자 게시판 요약 — 사라진 게시판이면 `gone` + 이름은 박제 */
export interface PioneerBoardRef {
    slug: string;
    name: string;
    icon: string | null;
    color: string | null;
    gone: boolean;
}

/** 내 줄 상태 — 확정 대기(자리 주인) · 확정 · 대기 명단 */
export type MyPioneerStatus = 'PENDING' | 'CONFIRMED' | 'WAITING';

/** 강조 상태 */
export interface MyPioneerHighlight {
    active: boolean;
    postId: string | null;
    endsAt: string | null;
}

/** 내 개척자 줄 하나 */
export interface MyPioneerItem {
    entryId: string;
    board: PioneerBoardRef;
    /** 자리 순위(1~3) — 대기 명단이면 null 일 수 있다 */
    rank: number | null;
    status: MyPioneerStatus;
    /** 줄 순서(대기 명단이면 몇 번째로 기다리는지) */
    position: number;
    /** 확정 시각(확정이면 확정된 때, 대기면 확정 예정) */
    confirmAt: string | null;
    highlight: MyPioneerHighlight | null;
}

/** `GET /api/me/pioneers` */
export interface MyPioneers {
    display: PioneerDisplay;
    items: MyPioneerItem[];
    highlightLeft: number;
    highlightPerMonth: number;
    highlightDays: number;
}

/** `GET /api/posts/{id}/pioneer-highlight` — 글쓰기·⋯ 메뉴가 버튼을 보일지 */
export interface PioneerHighlightStatus {
    allowed: boolean;
    active: boolean;
    endsAt: string | null;
    left: number;
}

/** `POST /api/posts/{id}/pioneer-highlight` */
export interface PioneerHighlightStarted {
    endsAt: string;
}

/** 줄을 못 서는 까닭 */
export type PioneerEligibilityReason = 'FEATURE_OFF' | 'BOARD_OFF' | 'GUEST' | 'NOT_VERIFIED' | 'LEVEL' | 'POSTS' | 'ALREADY' | 'MAX_BOARDS' | 'ENDED';

/** `GET /api/boards/{slug}/pioneer-eligibility` */
export interface PioneerEligibility {
    canQueue: boolean;
    reason: PioneerEligibilityReason | null;
    /** (계약 밖 — 서버 후보) 확정까지 날 수·본문 최소 글자 */
    holdDays?: number | null;
    minBodyChars?: number | null;
    /** 줄 서기 최소 레벨(설정) */
    minLevel?: number | null;
    /** 줄 서는 글을 포함한 최소 글 수(설정) */
    minPosts?: number | null;
    /** reason 이 POSTS 일 때 먼저 더 써야 하는 글 수 */
    postsLeft?: number | null;
}

/** 홈 가젯 「개척자 모집 중」 한 줄 */
export interface PioneerRecruitingItem {
    board: Omit<PioneerBoardRef, 'gone'>;
    openSlots: number;
    /** 자리 주인 수 */
    holders: number;
}

/** `GET /api/pioneers/recruiting?limit=` */
export interface PioneerRecruiting {
    items: PioneerRecruitingItem[];
    /** (계약 밖 — 서버 후보) 모집 중인 전체 게시판 수 — 오면 「외 n곳」 */
    total?: number | null;
}
