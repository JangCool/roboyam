import type { PostRow } from '~/composables/board/api/usePostApi.types';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilIrobitTalk from '~/utils/util-irobit-talk';

/**
 * 한 줄 토크 질문 글 화면(`/posts/{id}` — 말머리 공통 키 IROBIT_TALK)의 덧붙임 서버 호출 — 「이 이야기 더 하는 곳」(같은 게시판 최근 글 3개, 기존 게시판 글 목록 API)과
 * 「질문 제안」(`POST /api/irobit-talk/suggestions`). 글 화면 하나가 쓰는 상태라 `useState` 없이 부를 때마다 새 상태(irobit-talk-contract 「게시판 글·목록」).
 * 받지 못하면 조용히 비운다(최근 글 칸은 숨긴다).
 */
export function useIrobitTalkPost() {
    const boardApi = useBoardApi();
    const talkApi = useIrobitTalkApi();
    const t = useTranslate();

    /** 같은 게시판 최근 글 — 이 글·다른 한 줄 토크 질문은 뺀다. 받기 전·실패면 빈 목록(칸을 그리지 않는다) */
    const morePosts = ref<PostRow[]>([]);
    let seq = 0;

    /**
     * 같은 게시판 최근 글을 받는다(첫 쪽 최신순에서 앞 3개)
     * @param {string} slug - 게시판 slug.
     * @param {string} postId - 지금 글(뺀다).
     */
    async function loadMore(slug: string, postId: string): Promise<void> {
        const mine = ++seq;
        try {
            const res = await boardApi.posts(slug, { prefix: '', sort: 'LATEST', q: '', page: 1 });
            if (mine !== seq) return;
            morePosts.value = res.items.filter((row) => row.id !== postId && !row.hiddenReason && !UtilIrobitTalk.isTalk(row.prefix)).slice(0, UtilIrobitTalk.MORE_POSTS);
        } catch {
            if (mine === seq) morePosts.value = [];
        }
    }

    /** 다른 글로 옮길 때 비운다 */
    function clear(): void {
        seq++;
        morePosts.value = [];
    }

    // ── 질문 제안 창 ──
    const suggestOpen = ref(false);
    const suggestBusy = ref(false);
    /** 서버 오류 문구(창 안에 보인다) — 없으면 빈 글자 */
    const suggestError = ref('');

    function openSuggest(): void {
        suggestError.value = '';
        suggestOpen.value = true;
    }

    /**
     * 질문 제안을 보낸다 — 성공하면 창을 닫고 true
     * @param {string} body - 제안 한 줄(앞뒤 공백은 뗀다).
     * @param {string} postId - 제안을 낸 질문 글.
     * @returns {Promise<boolean>} 보냈으면 true.
     */
    async function sendSuggest(body: string, postId: string): Promise<boolean> {
        const text = body.trim();
        if (suggestBusy.value || !UtilIrobitTalk.sendable(text, UtilIrobitTalk.SUGGEST_MAX)) return false;
        suggestBusy.value = true;
        suggestError.value = '';
        try {
            await talkApi.suggest({ body: text, postId });
            suggestOpen.value = false;
            return true;
        } catch (e) {
            suggestError.value = UtilBoardMessages.of(t, e);
            return false;
        } finally {
            suggestBusy.value = false;
        }
    }

    return { morePosts, loadMore, clear, suggestOpen, suggestBusy, suggestError, openSuggest, sendSuggest };
}
