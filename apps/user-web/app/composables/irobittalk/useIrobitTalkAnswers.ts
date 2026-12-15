import type { CommentSort, CommentView } from '~/composables/board/api/useCommentApi.types';
import UtilBoardMessages from '~/utils/util-board-messages';

/**
 * 홈 위 한 줄 토크 시트(`IrobitTalkSheet`)의 답 목록 — 질문 글의 댓글(기존 `GET /api/posts/{id}/comments?sort=LATEST|OLDEST`)을 받아 원댓글 중 보이는 것만 답으로 보인다.
 * 서버 정렬은 최신순·오래된순 둘뿐이다(공감순은 없다). 목록은 한 번에 다 오므로 「이전 답 더 보기」는 화면에서 `PAGE` 개씩 더 펼친다.
 * ♡ 는 기존 댓글 추천(`POST /api/comments/{id}/like` — 취소 없음)을 그대로 쓰고 응답 값으로 그 답만 고친다. 방금 단 답은 맨 위에 붙이고 「새 답」 표시를 단다(다시 받으면 서버 값이 정본).
 * 시트 하나가 쓰는 상태라 `useState` 없이 부를 때마다 새 상태.
 */
export type IrobitTalkAnswersState = 'idle' | 'loading' | 'ready' | 'error';

/** 한 번에 펼치는 답 수 */
const PAGE = 20;

export function useIrobitTalkAnswers() {
    const api = useCommentApi();
    const t = useTranslate();

    const all = ref<CommentView[]>([]);
    const state = ref<IrobitTalkAnswersState>('idle');
    const errorMessage = ref('');
    const sort = ref<CommentSort>('LATEST');
    /** 받은 글 전체 답 수(서버 `totalCount`) — 받기 전이면 null */
    const total = ref<number | null>(null);
    /** 받은 뒤 이 시트에서 단 답 수 — 답 수에 더한다 */
    const added = ref(0);
    /** 이 시트에서 방금 단 답 ID — 「새 답」 표시 */
    const fresh = ref<Set<string>>(new Set());
    const shown = ref(PAGE);
    /** 누르는 동안의 답 ID — 연달아 누르지 않게 */
    const reacting = ref('');

    let postId = '';
    let request = 0;
    let abort: AbortController | null = null;

    const answers = computed(() => all.value.slice(0, shown.value));
    const hasMore = computed(() => all.value.length > shown.value);
    /** 보일 답 수 — 받았으면 서버 수 + 방금 단 답, 아니면 null(부르는 쪽이 가젯 값을 쓴다) */
    const count = computed(() => (total.value === null ? null : total.value + added.value));

    /**
     * 질문 글의 답을 받는다 — 다른 글이면 지난 목록을 비우고 처음 정렬(최신순)로.
     * @param {string} id - 질문 글 ID.
     */
    async function load(id: string): Promise<void> {
        if (id !== postId) {
            postId = id;
            all.value = [];
            total.value = null;
            sort.value = 'LATEST';
            fresh.value = new Set();
        }
        const mine = ++request;
        abort?.abort();
        abort = new AbortController();
        state.value = 'loading';
        try {
            const res = await api.list(id, sort.value, 'ALL', abort.signal);
            if (mine !== request) return;
            all.value = res.threads.filter((c) => c.state === 'VISIBLE' && c.content !== null);
            total.value = res.totalCount;
            added.value = 0;
            shown.value = PAGE;
            state.value = 'ready';
        } catch (e) {
            if (mine !== request) return;
            if (e instanceof ApiError && e.code === 'ABORTED') return;
            errorMessage.value = UtilBoardMessages.of(t, e);
            state.value = 'error';
        }
    }

    function setSort(next: CommentSort): void {
        if (sort.value === next || !postId) return;
        sort.value = next;
        void load(postId);
    }

    function more(): void {
        shown.value += PAGE;
    }

    /** 시트를 닫을 때 — 받던 요청을 멈춘다(목록은 다시 열 때 새로 받는다) */
    function stop(): void {
        request++;
        abort?.abort();
        postId = '';
        state.value = 'idle';
    }

    /**
     * 방금 단 답을 붙인다 — 최신순이면 맨 위, 오래된순이면 맨 아래(펼친 수도 하나 늘린다)
     * @param {CommentView} created - 서버가 돌려준 새 댓글.
     */
    function prepend(created: CommentView): void {
        if (created.postId !== postId) return;
        fresh.value = new Set([...fresh.value, created.id]);
        added.value += 1;
        if (sort.value === 'LATEST') all.value = [created, ...all.value];
        else all.value = [...all.value, created];
        shown.value += 1;
    }

    /**
     * ♡ — 추천(취소 없음). 실패는 그대로 던진다(부르는 쪽이 로그인 안내·서버 문구를 고른다)
     * @param {CommentView} answer - 누른 답.
     */
    async function like(answer: CommentView): Promise<void> {
        if (reacting.value) return;
        reacting.value = answer.id;
        try {
            const res = await api.like(answer.id);
            all.value = all.value.map((c) => (c.id === answer.id ? { ...c, likeCount: res.likeCount, liked: res.liked, dislikeCount: res.dislikeCount, disliked: res.disliked } : c));
        } finally {
            reacting.value = '';
        }
    }

    return { answers, state, errorMessage, sort, count, fresh, hasMore, reacting, load, setSort, more, stop, prepend, like };
}
