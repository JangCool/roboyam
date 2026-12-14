/**
 * IROBIT 한 줄 토크 공개 API 가 주고받는 모양 — `docs/features/irobit-talk-contract.md` 「구현 계약」 「질문 후보」.
 * 홈 가젯 데이터(`IrobitTalkData`)는 가젯 응답의 일부라 `useGadgetApi.types.ts` 에, 게시판 목록 고정 줄(`IrobitTalkPin`)은 글 목록 응답의 일부라 `usePostApi.types.ts` 에 있다.
 */

/** `POST /api/irobit-talk/suggestions` — 회원만, 하루 5개(서버 검사). `postId` 가 한 줄 토크 질문 글이면 서버가 그 글의 주제·게시판을 붙인다 */
export interface IrobitTalkSuggestionRequest {
    /** 제안할 질문 한 줄(1~100자) */
    body: string;
    /** 제안을 낸 질문 글 — 없으면 null */
    postId: string | null;
}

/** 201 응답 */
export interface IrobitTalkSuggestionCreated {
    id: string;
}
