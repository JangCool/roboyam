/*
 * AI·로봇 연구소(가젯 페이지 `/p/lab`, 사용자 2026-12-12)의 모양 — 대회·일정.
 * 서버 계약이 아니다 — 데이터 API 는 뒤에 정한다. 일정은 운영자가 고른 정적 목록(`../lab-events.ts`). 질문·답변은 서버 API 가 있다(`./useQaApi.types.ts`).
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
