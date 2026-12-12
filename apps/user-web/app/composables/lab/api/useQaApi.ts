import type { PostQaView, QaPickRequest, QaVote, QaVoteRequest } from '~/composables/lab/api/useQaApi.types';

/**
 * 질문·답변 API(`qaEnabled` 게시판 — `docs/features/ai-robot-lab-contract.md` 「질문·답변 서버(V329)」) — 서버 주소 문자열이 있는 **유일한 곳**이다. 상태는 없다.
 *
 *  - `GET /api/posts/{id}/qa` → `PostQaView`(상태 · AI 첫 답 차례·답 · 됐어요/안 됐어요 · 채택). 글 보기와 같은 열기 판정, 질문 글이 아니면 404 `QA_NOT_FOUND`
 *  - `PUT /api/posts/{id}/qa/pick` `{ commentId }` · `DELETE …/qa/pick` → 바뀐 `PostQaView` — 로그인·CSRF. 403 `QA_PICK_FORBIDDEN` · 404 `COMMENT_NOT_FOUND` ·
 *      409 `QA_PICK_UNAVAILABLE`·`QA_PICK_OWN`·`QA_PICK_LOCKED`(24시간 지남·한 번 씀)·`QA_NOT_PICKED`(취소할 채택 없음)
 *  - `PUT /api/posts/{id}/qa/vote` `{ value }` · `DELETE …/qa/vote` → 바뀐 `PostQaView` — 로그인·CSRF. 409 `QA_VOTE_UNAVAILABLE`(보이는 AI 답 없음)
 * 사람 답은 일반 댓글 API(`useCommentApi`) 그대로다. 글 줄 상태·목록 거르기는 게시판 글 목록(`PostRow.qa`·`?qa=`).
 */
const PATH = {
    qa: (postId: string) => `/api/posts/${encodeURIComponent(postId)}/qa`,
    pick: (postId: string) => `/api/posts/${encodeURIComponent(postId)}/qa/pick`,
    vote: (postId: string) => `/api/posts/${encodeURIComponent(postId)}/qa/vote`,
};

export function useQaApi() {
    // CSRF 쿠키를 다시 받는 호출 — setup 문맥에서 미리 잡아 둔다(콜백 안에서 컴포저블을 부르지 않는다)
    const auth = useAuthApi();
    const client = useApiClient({ refreshCsrf: () => auth.me() });

    return {
        /** 질문 글의 질문 칸 */
        post: (postId: string, signal?: AbortSignal): Promise<PostQaView> => client.get<PostQaView>(PATH.qa(postId), { signal }),

        /** 채택 — 처음 고르기 · 24시간 안 한 번 바꾸기(AI 첫 답이든 사람 원댓글이든 댓글 ID 하나) */
        pick: (postId: string, commentId: string): Promise<PostQaView> => client.put<PostQaView>(PATH.pick(postId), { commentId } satisfies QaPickRequest),

        /** 채택 취소 — 24시간 안 한 번 */
        unpick: (postId: string): Promise<PostQaView> => client.del<PostQaView>(PATH.pick(postId)),

        /** 「해 봤더니」 한 표(바꾸기 포함) */
        vote: (postId: string, value: QaVote): Promise<PostQaView> => client.put<PostQaView>(PATH.vote(postId), { value } satisfies QaVoteRequest),

        /** 내 표 취소(없으면 그대로) */
        unvote: (postId: string): Promise<PostQaView> => client.del<PostQaView>(PATH.vote(postId)),
    };
}
