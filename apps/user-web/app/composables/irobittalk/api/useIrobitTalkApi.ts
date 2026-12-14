import type { IrobitTalkSuggestionCreated, IrobitTalkSuggestionRequest } from '~/composables/irobittalk/api/useIrobitTalkApi.types';

/**
 * IROBIT 한 줄 토크 공개 API — 한 줄 토크 주소 문자열이 있는 **유일한 곳**이다. 상태는 없다. 계약: `docs/features/irobit-talk-contract.md` 「구현 계약」.
 * 질문(글)·답(댓글)은 기존 글·댓글 API(`usePostApi`·`useCommentApi`)를 그대로 쓴다 — 여기는 한 줄 토크에만 있는 것.
 *
 *  - `POST /api/irobit-talk/suggestions` `{ body, postId? }` → 201 `{ id }` — 질문 제안(회원만, 1~100자, 하루 5개)
 */
const PATH = {
    suggestions: '/api/irobit-talk/suggestions',
};

export function useIrobitTalkApi() {
    // CSRF 쿠키를 다시 받는 호출 — setup 문맥에서 미리 잡아 둔다
    const auth = useAuthApi();
    const client = useApiClient({ refreshCsrf: () => auth.me() });

    return {
        /** 질문 제안 — 관리자 후보함으로 간다 */
        suggest: (body: IrobitTalkSuggestionRequest): Promise<IrobitTalkSuggestionCreated> =>
            // REAL: (서버 구현 중 — 계약 모양 그대로)
            client.post<IrobitTalkSuggestionCreated>(PATH.suggestions, body),
    };
}
