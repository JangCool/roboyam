import type { PostQaView, QaVote } from '~/composables/lab/api/useQaApi.types';

/**
 * 질문·답변 글 보기의 질문 칸 하나(ai-robot-lab-contract 「질문·답변」) — 상태 · AI 첫 답(차례·답) · 「해 봤더니」 됐어요/안 됐어요 · 채택(AI 첫 답 또는 사람 원댓글 하나 — 24시간 안 한 번 취소·바꾸기) · AI 답 추천.
 * 페이지가 글을 받은 뒤 그 게시판이 `qaEnabled` 이고 소모임 글이 아닐 때만 `load` 한다(그 밖은 `clear`). 서버 호출은 `useQaApi`·`useCommentApi` 한 겹이고 상태는 이 화면의 `ref` 다.
 * 채택·표의 응답은 바뀐 칸 전체라 그대로 갈아 끼운다(다시 받지 않는다). 실패는 `ApiError` 를 그대로 던진다(페이지가 서버 문구를 토스트로 알린다).
 * 칸을 못 받으면(질문 글 아님 `QA_NOT_FOUND` 등) 칸 없이 둔다 — 글 보기는 그대로 쓸 수 있다.
 */
export function usePostQa(postId: MaybeRef<string>) {
    const api = useQaApi();
    const commentApi = useCommentApi();

    const data = ref<PostQaView | null>(null);
    /** 채택·표를 보내는 중 — 겹쳐 누르지 않게 */
    const busy = ref(false);

    let request = 0;
    let abort: AbortController | null = null;

    async function load(): Promise<void> {
        const mine = ++request;
        abort?.abort();
        abort = new AbortController();
        try {
            const result = await api.post(toValue(postId), abort.signal);
            if (mine !== request) return;
            data.value = result;
        } catch {
            // 칸 없이 둔다(질문 글이 아니거나 잠깐 못 받음) — 글 보기는 그대로
            if (mine === request) data.value = null;
        }
    }

    /** 질문 글이 아니다 — 칸을 비운다 */
    function clear(): void {
        request += 1;
        abort?.abort();
        data.value = null;
    }

    // 다른 글로 가면 지난 글의 칸을 비운다 — 다시 받는 것은 페이지가 글을 받은 뒤
    watch(
        () => toValue(postId),
        () => clear(),
    );

    /** 응답(바뀐 칸)으로 갈아 끼운다 — 그새 다른 글로 갔으면 버린다 */
    async function send(call: (id: string) => Promise<PostQaView>): Promise<void> {
        if (busy.value) return;
        const id = toValue(postId);
        busy.value = true;
        try {
            const result = await call(id);
            if (id === toValue(postId)) data.value = result;
        } finally {
            busy.value = false;
        }
    }

    /** 채택 — 처음 고르기, 또는 24시간 안 한 번 다른 답으로 바꾸기 */
    function pick(commentId: string): Promise<void> {
        return send((id) => api.pick(id, commentId));
    }

    /** 채택 취소 — 24시간 안 한 번 */
    function unpick(): Promise<void> {
        return send((id) => api.unpick(id));
    }

    /** 「해 봤더니」 — 같은 쪽을 다시 누르면 취소, 다른 쪽이면 옮긴다(상태와는 상관없다) */
    function vote(kind: QaVote): Promise<void> {
        const same = data.value?.myVote === kind;
        return send((id) => (same ? api.unvote(id) : api.vote(id, kind)));
    }

    /** AI 답 추천 — 댓글 추천 그대로, 응답 값으로 그 답만 고친다 */
    async function like(): Promise<void> {
        const answer = data.value?.answer;
        if (!answer) return;
        const result = await commentApi.like(answer.id);
        if (data.value?.answer?.id === answer.id) {
            data.value.answer.likeCount = result.likeCount;
            data.value.answer.liked = result.liked;
        }
    }

    return { data, busy, load, clear, pick, unpick, vote, like };
}
