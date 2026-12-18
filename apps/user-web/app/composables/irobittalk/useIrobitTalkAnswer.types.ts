/**
 * 한 줄 토크 「한 줄로 답하기」 칸(`useIrobitTalkAnswer` · `IrobitTalkAnswerForm`)이 주고받는 모양.
 */
import type { CommentView } from '~/composables/board/api/useCommentApi.types';
import type { GuestCredentials } from '~/composables/board/api/usePostApi.types';

/** 답(평문 댓글) 하나를 다는 함수 — 질문 글 상세가 그 화면 댓글 목록으로 달게 넘긴다 */
export type IrobitTalkAnswerSend = (content: string, guest: GuestCredentials | null) => Promise<CommentView>;

/** 답을 달 질문 — 글 ID · 게시판 slug(비회원 규칙을 받는다) */
export interface IrobitTalkAnswerTarget {
    postId: string;
    boardSlug: string;
}

/** 답을 단 뒤 — 새 댓글 · 보낸 글자 · 비회원인가 · 비회원 답이 공개 지연 뒤에 보이는가(그때는 답 수·목록을 덮지 않는다) */
export interface IrobitTalkAnswerSent {
    postId: string;
    created: CommentView;
    body: string;
    guest: boolean;
    delayed: boolean;
}
