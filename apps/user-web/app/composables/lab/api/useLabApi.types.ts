import type { CommentView } from '~/composables/board/api/useCommentApi.types';

/*
 * AI·로봇 연구소(가젯 페이지 `/p/lab`, 사용자 2026-12-12)의 모양 — 대회·일정 · 질문·답변(AI 첫 답 + 채택).
 * 서버 계약이 아니다 — 데이터 API 는 뒤에 정한다. 일정은 운영자가 고른 정적 목록(`../lab-events.ts`), 질문·답변은 개발 서버에서만 보이는 목업(`./mock/lab-mock.ts`).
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

/** 질문·답변(`verify` 게시판) 글의 상태 — 미해결 · 해결됨(글쓴이가 답 하나를 채택했다 — AI 첫 답이어도) */
export type AiVerifyStatus = 'UNSOLVED' | 'SOLVED';

/** 「해 봤더니」 한 표 — 됐어요 · 안 됐어요(한 사람 하나, 같은 쪽을 다시 누르면 취소). 상태와는 상관없는 숫자 */
export type AiVerifyVote = 'WORKED' | 'FAILED';

/**
 * 질문·답변 글 상세의 AI 첫 답 칸 — `answer` 는 댓글 모양 그대로(작성자 = AI 회원, `author.ai` 로 AI 배지).
 * 채택은 글에 하나(AI 첫 답 또는 사람 답 — `pickedId`), 있으면 해결됨(`UtilLab.questionStatus`)
 */
export interface PostVerifyView {
    answer: CommentView;
    workedCount: number;
    failedCount: number;
    myVote: AiVerifyVote | null;
    /** 채택한 답의 댓글 ID(AI 첫 답 `answer.id` 일 수도) — 없으면 null(미해결) */
    pickedId: string | null;
    /** 보는 사람이 채택할 수 있다(글쓴이 · 아직 채택 없음) */
    canPick: boolean;
}
