import type { CommentView } from '~/composables/board/api/useCommentApi.types';

/*
 * AI·로봇 연구소(가젯 페이지 `/p/lab`, 사용자 2026-12-12)의 모양 — 대회·일정 · AI 답 검증소.
 * 서버 계약이 아니다 — 데이터 API 는 뒤에 정한다. 일정은 운영자가 고른 정적 목록(`../lab-events.ts`), 검증소는 개발 서버에서만 보이는 목업(`./mock/lab-mock.ts`).
 */

/** 일정 분류 — 대회 · 해커톤 · 지원사업 · 행사·세미나(분류 탭과 줄 아래 글자는 화면이 번역한다) */
export type LabEventKind = 'CONTEST' | 'HACKATHON' | 'SUPPORT' | 'EVENT';
/** 일정 분류 — 탭 차례 */
export const LAB_EVENT_KINDS: readonly LabEventKind[] = ['CONTEST', 'HACKATHON', 'SUPPORT', 'EVENT'];

/**
 * 대회·일정 한 개(`/lab/schedule` 줄 · 가젯 `LAB_SCHEDULE` 줄이 같이 쓴다).
 * `deadline` 은 마감 시각(ISO — 그날 끝). `eventDay` 면 마감이 아니라 행사 날(세미나처럼 그날 열리는 일정 — 화면은 D-n 대신 날짜·요일로 보인다).
 * `target`(대상)·`method`(방식)는 운영자가 공고를 보고 적는 짧은 글자라 번역하지 않는다. `url` 은 공식 공고 주소(대회·일정 화면의 줄을 누르면 새 탭으로 연다)
 */
export interface LabEvent {
    id: string;
    title: string;
    deadline: string;
    eventDay: boolean;
    kind: LabEventKind;
    target: string;
    method: string;
    url: string;
}

/** AI 답 검증 상태 — 검증 중 · 맞음(「됐어요」가 기준 수 이상) · 틀림(「안 됐어요」가 많고 고친 답이 있다) */
export type AiVerifyStatus = 'CHECKING' | 'CORRECT' | 'WRONG';

/** 「해 봤더니」 한 표 — 됐어요 · 안 됐어요(한 사람 하나, 같은 쪽을 다시 누르면 취소) */
export type AiVerifyVote = 'WORKED' | 'FAILED';

/**
 * 검증소 글 상세의 AI 첫 답 칸 — `answer` 는 댓글 모양 그대로(작성자 = AI 회원, `author.ai` 로 AI 배지).
 * `status` 는 서버가 정하는 판정(화면은 그대로 보인다), `fixedAnswerCount` 는 사람이 단 고친 답 수(틀림 판정에 쓴다)
 */
export interface PostVerifyView {
    answer: CommentView;
    status: AiVerifyStatus;
    workedCount: number;
    failedCount: number;
    myVote: AiVerifyVote | null;
    fixedAnswerCount: number;
    /** 글쓴이가 「해결됐어요」로 이 답을 골랐다 */
    solved: boolean;
    /** 보는 사람이 「해결됐어요」를 누를 수 있다(글쓴이 · 아직 고르지 않음) */
    canSolve: boolean;
}
