import type { CommenterList, DebateStance, PinRequestReviewList, StanceChangeResult } from '~/composables/board/api/useDebateApi.types';
import type { ContentFormat, GuestCredentials } from '~/composables/board/api/usePostApi.types';

/** 페이지가 `CommentSection` 에 내려 주는 댓글 동작 — `usePostComments` 의 함수들. 실패하면 `ApiError` 를 던진다 */
export interface CommentActions {
    /** `opinionStance` — 토론 의견으로 쓸 때 내 지금 입장(`opinion: true` 로 보낸다). 일반 댓글·답글은 null */
    create: (
        content: string,
        contentFormat: ContentFormat,
        target: { parentId: string | null; replyToId: string | null },
        guest: GuestCredentials | null,
        opinionStance: DebateStance | null,
    ) => Promise<unknown>;
    update: (id: string, content: string, contentFormat: ContentFormat, password: string | null) => Promise<void>;
    remove: (id: string, password: string | null) => Promise<void>;
    like: (id: string) => Promise<void>;
    dislike: (id: string) => Promise<void>;
    undislike: (id: string) => Promise<void>;
}

/** 토론 구획(`variant="debate"`)에만 쓰는 동작 */
export interface DebateActions {
    /** 입장 고르기(투표) — 처음 고르기·바꾸기 모두. 성공하면 목록을 다시 받은 뒤 돌아온다 */
    vote: (stance: DebateStance) => Promise<StanceChangeResult>;
    /** @ 지정 후보(이 글에 의견을 쓴 회원) */
    commenters: (q: string, signal?: AbortSignal) => Promise<CommenterList>;
    /** 내 의견 고정 요청 · 취소 */
    requestPin: (commentId: string) => Promise<void>;
    cancelPin: (commentId: string) => Promise<void>;
    /** 확인 권한자 — 대기 요청 목록 · 승인 · 거절(성공하면 목록을 다시 받은 뒤 돌아온다) */
    pinRequests: () => Promise<PinRequestReviewList>;
    approvePin: (id: string) => Promise<void>;
    rejectPin: (id: string, reason: string | null) => Promise<void>;
}

/**
 * AI 연애상담소 글(ai-love-counsel-contract)의 일반 댓글 구획 = 「회원 답변」 — 제목을 「회원 답변 n」으로, 원댓글마다 「이 조언 고르기」·「가장 도움 된 조언」.
 * 위험 사연은 넘기지 않는다(그냥 댓글). 고르기는 페이지가 확인창 뒤 한다(`pick` 이벤트)
 */
export interface CommentCounselPick {
    /** 사연 쓴 사람이고 아직 고르지 않았다(서버 `canPick`) */
    canPick: boolean;
    /** 고른 답의 댓글 ID(AI 상담사 답일 수도 있다) */
    pickedId: string | null;
    /** 고르는 중인 댓글 ID(없으면 빈 글자) */
    busyId: string;
}

/**
 * 질문·답변 글(`qaEnabled` 게시판, ai-robot-lab-contract)의 채택 — 글쓴이가 답 하나(AI 첫 답 포함, 글에 하나)를 채택하고, 처음 채택 + 24시간 안에 한 번 취소하거나 바꿀 수 있다.
 * 일반 댓글 구획은 원댓글 작성자 줄 오른쪽 위에 「채택하기」·「이 답으로 바꾸기」(`UtilLab.pickAction` — 보이는 남의 사람 답)·「채택됨」(+ 글쓴이에게 마감·「채택 취소」),
 * 채택한 답은 초록 테두리 상자(`answer-pick`·`answer-unpick` 이벤트 → 페이지 확인창). 값은 서버 질문 칸(`PostQaView`) 그대로
 */
export interface CommentAnswerPick {
    /** 보는 사람이 글쓴이이고 지금 채택이 없다(처음이거나 취소한 뒤) */
    canPick: boolean;
    /** 보는 사람이 글쓴이이고 지금 채택을 취소하거나 바꿀 수 있다(24시간 안 한 번) */
    canChange: boolean;
    /** 채택한 답의 댓글 ID(AI 첫 답일 수도 있다) — 없으면 null */
    pickedId: string | null;
    /** 바꾸기·취소 마감 — `canChange` 일 때만 */
    changeUntil: string | null;
    /** 채택을 보내는 중 */
    busy: boolean;
}

/**
 * IROBIT 한 줄 토크 질문 글(말머리 공통 키 IROBIT_TALK — irobit-talk-contract 「게시판 글·목록」)의 일반 댓글 구획 = 「답」 — 제목 「답 N」(주황), 입력칸을 목록 위로(한 줄 · 100자 · 주황 「답하기」),
 * 그 아래 「✍️ 할 말이 많다면? {게시판}에 글로 쓰기 ›」, 답 목록 아래 「💡 회원 제안 중에서 아이로빗이 골라 올려요 · 질문 제안 ›」(`suggest` 이벤트 → 페이지 창).
 * 답글·고치기 한도도 100자(서버가 같은 말머리 키로 검사한다)
 */
export interface CommentTalk {
    /** 질문 글 ID — 위 한 줄 입력칸(가젯과 같은 `IrobitTalkAnswerForm`)이 쓴다 */
    postId: string;
    /** 그 게시판 이름(언어에 맞춘 이름) */
    boardName: string;
    /** 그 게시판 글쓰기 주소 */
    writeTo: string;
    /** 「질문 제안」 단추를 보인다(회원만 — 손님은 누르면 로그인 안내라 늘 보인다, 부르는 쪽이 끌 수 있다) */
    suggest: boolean;
}
