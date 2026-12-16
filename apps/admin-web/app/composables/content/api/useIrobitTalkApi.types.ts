/**
 * IROBIT 한 줄 토크 관리 API 가 주고받는 모양 — 계약 `docs/features/irobit-talk-contract.md` 「구현 계약」 › 관리자(`/api/admin/irobit-talk`).
 * 서버(`server/admin`)가 아직 없어 계약의 모양 그대로 적었다 — 서버가 생기면 `irobit-talk` dto 와 맞춘다. ID 는 모두 문자열(Snowflake), 시각은 UTC ISO 글자.
 */

/** 주제(홈 가젯 칩) — 커뮤니티 · AI·로봇 · 주식. 보일 차례 */
export type IrobitTalkTopic = 'COMMUNITY' | 'AI_ROBOT' | 'STOCK';
export const IROBIT_TALK_TOPICS: readonly IrobitTalkTopic[] = ['COMMUNITY', 'AI_ROBOT', 'STOCK'];

/** 후보 출처 — AI 초안 · 회원 제안 */
export type IrobitTalkSource = 'AI' | 'MEMBER';
/** 후보함 탭 */
export type IrobitTalkSourceFilter = 'ALL' | IrobitTalkSource;
/** 후보 상태 거르기 — 기다리는 후보 · 숨긴 후보(올린 것은 「지난 질문」) */
export type IrobitTalkCandidateStatus = 'PENDING' | 'HIDDEN';

export interface IrobitTalkBoardRef {
    id: string;
    slug: string;
    name: string;
}

/** `GET /current` 의 한 줄 — IROBIT_TALK 가젯 config 의 주제·게시판 기준으로 지금 홈에 걸린 질문 */
export interface IrobitTalkCurrent {
    topic: IrobitTalkTopic;
    /** 주제에 게시판이 하나도 없으면 null(화면은 그 칸을 거른다) */
    board: IrobitTalkBoardRef;
    /**
     * 그 주제에 걸린 질문 글(없으면 null — 홈에서 그 칩이 숨는다). `avatarGroups` = 질문에 붙인 「아바타 줄」(묶음마다 아바타 카탈로그 ID, 없으면 `[]`) —
     * 홈 가젯 질문 제목 줄 오른쪽에 26px 로 보인다(`PUT /questions/{postId}/avatars` 로 바꾼다)
     */
    post: { id: string; title: string; createdAt: string; authorNickname: string | null; avatarGroups: string[][] } | null;
    commentCount: number;
    /** 올린 지 날 수(오늘 올렸으면 0) */
    days: number;
}

/** AI 초안의 근거 글 하나 */
export interface IrobitTalkEvidence {
    postId: string;
    title: string;
    views: number;
}

/** 질문 후보 한 줄 */
export interface IrobitTalkCandidate {
    id: string;
    source: IrobitTalkSource;
    /** 주제 — 회원 제안은 없을 수 있다 */
    topic: IrobitTalkTopic | null;
    /** 질문(1~100자) */
    body: string;
    /** 올릴 게시판 후보 — 없을 수 있다 */
    board: IrobitTalkBoardRef | null;
    /** AI 초안의 근거 글(회원 제안은 빈 배열) */
    evidence: IrobitTalkEvidence[];
    /** 제안한 회원(AI 초안은 null) */
    member: { id: string; nickname: string } | null;
    createdAt: string;
}

/** `GET /candidates?source=&topic=&status=&page=` */
export interface IrobitTalkCandidateQuery {
    source: IrobitTalkSourceFilter;
    topic: IrobitTalkTopic | null;
    status: IrobitTalkCandidateStatus;
    /** 0부터 */
    page: number;
}

export interface IrobitTalkCandidatePage {
    items: IrobitTalkCandidate[];
    total: number;
    /** 탭 개수(같은 주제·상태 안에서) */
    counts: { all: number; ai: number; member: number };
}

/** `POST /candidates/{id}/publish` 본문 — 고친 문장과 올릴 게시판 */
export interface IrobitTalkPublishRequest {
    body: string;
    boardId: string;
}

/** `POST /publish` 본문 — 후보 없이 바로 올리기 */
export interface IrobitTalkDirectPublishRequest extends IrobitTalkPublishRequest {
    topic: IrobitTalkTopic;
}

/**
 * `PUT /questions/{postId}/avatars` 본문·응답 — 질문의 「아바타 줄」. 묶음(단계) 1~4개 · 묶음마다 1~3개 · 합쳐 6개 이하, 아바타 카탈로그 ID 만(올린 그림·움직이는 아바타 제외).
 * `[]` 를 보내면 지운다. 응답은 저장된 `groups`
 */
export interface IrobitTalkAvatarGroups {
    groups: string[][];
}

/** `GET /avatar-options` — 아바타 줄에 고를 수 있는 아바타(카탈로그 정지 그림, 카탈로그 차례). 권한 irobit-talk.manage */
export interface IrobitTalkAvatarOption {
    id: string;
    name: string;
    category: string;
}

/** 올리기 결과 — 만든 글 번호 */
export interface IrobitTalkPublishResult {
    postId: string;
}

/** `POST /ai-drafts` 본문 — 기간 `days` 1~7(1 = 어제 하루) · 근거 글 수 `sourceCount` 1~10 · 만들 질문 수 `count` 1~5 */
export interface IrobitTalkAiDraftRequest {
    topic: IrobitTalkTopic;
    boardId: string;
    days: number;
    sourceCount: number;
    count: number;
}

/** `GET /history?page=` 의 한 줄 — 지난 IROBIT_TALK 글 */
export interface IrobitTalkHistoryItem {
    post: { id: string; title: string; createdAt: string };
    board: { slug: string; name: string };
    topic: IrobitTalkTopic | null;
    commentCount: number;
}

export interface IrobitTalkHistoryPage {
    items: IrobitTalkHistoryItem[];
    total: number;
}
