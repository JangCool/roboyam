/**
 * 질문·답변(`qaEnabled` 게시판 — AI 첫 답 + 채택, `docs/features/ai-robot-lab-contract.md` 「질문·답변 서버(V329)」)이 주고받는 모양 — 서버 `com.community.qa.dto` 와 같다.
 * AI 첫 답은 그 글의 원댓글(작성자 = 도우미 AI 회원, `author.ai`)이라 댓글 모양(`CommentView`)을 그대로 쓴다. 서버가 그 답을 일반 댓글 목록(`threads`·`best`·`total`)에서 뺀다 — 이 칸으로만 온다.
 * 글 줄의 상태(`QaStatus`·`PostQaRow`)는 글 줄의 주인(`usePostApi.types.ts`)에 있다.
 * ⚠ ID 는 모두 문자열이다(Snowflake 64비트). 시각은 UTC ISO 글자.
 */
import type { CommentView } from '~/composables/board/api/useCommentApi.types';
import type { QaStatus } from '~/composables/board/api/usePostApi.types';

/** AI 첫 답 차례 — 만드는 중(검수 중 포함, `answerDueAt` 까지 목표) · 달았다(`answer`) · 달지 않는다(`skipReason`) */
export type QaAiState = 'WAITING' | 'ANSWERED' | 'SKIPPED';

/**
 * AI 첫 답을 달지 않는 까닭 — OFF(도우미 없음·꺼짐) · GUEST(비회원 글) · SECRET(비밀글) · OPTED_OUT(글쓴이가 AI 제외) · NOT_ELIGIBLE(AI 회원 글) · EXPIRED(24시간 지남) ·
 * RISK(위험 낱말) · MEMBER_LIMIT(회원 하루 상한) · SITE_LIMIT(사이트 하루 상한) · FAILED(끝내 못 만듦) · REJECTED(검수에서 버림) · UNAVAILABLE(글 상태) · REMOVED(운영자가 지움)
 */
export type QaSkipReason = 'OFF' | 'GUEST' | 'SECRET' | 'OPTED_OUT' | 'NOT_ELIGIBLE' | 'EXPIRED' | 'RISK' | 'MEMBER_LIMIT' | 'SITE_LIMIT' | 'FAILED' | 'REJECTED' | 'UNAVAILABLE' | 'REMOVED';

/** 「해 봤더니」 한 표 — 됐어요 · 안 됐어요(한 사람 하나 — 바꾸기·취소). 상태와는 상관없는 숫자 */
export type QaVote = 'WORKED' | 'FAILED';

/**
 * `GET /api/posts/{id}/qa` — 질문 글 상세의 질문 칸(서버 `PostQaView`). 채택·「해 봤더니」의 응답도 모두 이 모양(바뀐 칸)이다.
 * 질문 게시판 글이 아니면 404 `QA_NOT_FOUND`(소모임 글 포함), 글 열기 오류는 글 보기와 같다.
 */
export interface PostQaView {
    /** 채택한 답(AI 첫 답 포함)이 있으면 SOLVED */
    status: QaStatus;
    aiState: QaAiState;
    /** `SKIPPED` 의 까닭 — 그 밖은 null */
    skipReason: QaSkipReason | null;
    /** AI 답 목표 시각(글 + 10분) — `WAITING` 일 때만, 그 밖 null */
    answerDueAt: string | null;
    /** AI 첫 답(숨긴 답은 숨김 자리) — 없으면 null(만드는 중·달지 않음) */
    answer: CommentView | null;
    workedCount: number;
    failedCount: number;
    /** 내 표 — 없거나 비로그인 null */
    myVote: QaVote | null;
    /** 로그인 · 숨기지 않은 AI 답이 있다(글쓴이 포함) */
    canVote: boolean;
    /** 채택한 답의 댓글 ID(AI 첫 답 `answer.id` 일 수도) — 없으면 null */
    pickedId: string | null;
    pickedAt: string | null;
    /** 보는 사람이 지금 답을 고를 수 있다(글쓴이 · 채택 없음 — 처음이거나 취소한 뒤) */
    canPick: boolean;
    /** 보는 사람이 지금 채택을 취소하거나 다른 답으로 바꿀 수 있다(글쓴이 · 채택 있음 · 그 한 번을 아직 안 씀 · 처음 채택 + 24시간 안) */
    canChange: boolean;
    /** 바꾸기·취소 마감(처음 채택 + 24시간) — `canChange` 일 때만, 그 밖 null */
    changeUntil: string | null;
}

/** `PUT /api/posts/{id}/qa/pick` */
export interface QaPickRequest {
    commentId: string;
}

/** `PUT /api/posts/{id}/qa/vote` */
export interface QaVoteRequest {
    value: QaVote;
}
