import type { AiVerifyVote, PostVerifyView } from '~/composables/lab/api/useLabApi.types';
import { mockPostVerify } from '~/composables/lab/api/mock/lab-mock';
import UtilLab from '~/utils/util-lab';

/**
 * 질문·답변 글 보기의 칸 하나(옛 「AI 답 검증소」, 사용자 2026-12-12) — AI 첫 답 · 「해 봤더니」 됐어요/안 됐어요 · 채택(AI 첫 답 또는 사람 답 하나) · AI 답 추천.
 * 페이지가 글을 받은 뒤 질문·답변 게시판 글(`UtilLab.VERIFY_SLUG`)일 때만 `load` 한다(그 밖은 `clear`). 상태는 이 화면의 `ref` 다.
 * 서버가 없다 — 받기·누르기는 모두 화면 안에서만 바뀌는 목업(`// MOCK:`)이라 페이지는 개발 서버에서만(`import.meta.dev`) `load` 한다(운영 빌드는 칸 없음). 서버가 붙으면 `useLabApi`(후보) 한 겹으로 바꾸고 그 한정을 뗀다.
 */
export function usePostVerify(postId: MaybeRef<string>) {
    const data = ref<PostVerifyView | null>(null);
    /** 질문 상태 — 채택한 답이 있으면 해결됨(칸이 없으면 null) */
    const status = computed(() => (data.value ? UtilLab.questionStatus(data.value.pickedId) : null));

    /** 질문·답변 글이다 — 칸을 채운다(글 쓴 시각은 목업 답 시각에만, `mine` 은 글쓴이 판정 — 채택 단추) */
    function load(postCreatedAt: string, mine: boolean): void {
        // MOCK: 서버 `GET /api/posts/{id}/verify`(후보) 대신 목업 칸
        data.value = mockPostVerify(toValue(postId), postCreatedAt, mine);
    }

    /** 질문·답변 글이 아니다 — 칸을 비운다 */
    function clear(): void {
        data.value = null;
    }

    // 다른 글로 가면 지난 글의 칸을 비운다 — 다시 채우는 것은 페이지가 글을 받은 뒤
    watch(
        () => toValue(postId),
        () => clear(),
    );

    /** 「해 봤더니」 한 표 — 한 사람 하나, 같은 쪽을 다시 누르면 취소, 다른 쪽을 누르면 옮긴다(상태와는 상관없다) */
    function vote(kind: AiVerifyVote): void {
        const v = data.value;
        if (!v) return;
        // MOCK: 서버 `PUT·DELETE /api/posts/{id}/verify/vote`(후보) 대신 화면 안에서만 센다
        if (v.myVote === 'WORKED') v.workedCount -= 1;
        if (v.myVote === 'FAILED') v.failedCount -= 1;
        v.myVote = v.myVote === kind ? null : kind;
        if (v.myVote === 'WORKED') v.workedCount += 1;
        if (v.myVote === 'FAILED') v.failedCount += 1;
    }

    /**
     * 채택 — 글쓴이가 답 하나(AI 첫 답 또는 사람 답 원댓글)를 고른다. 글에 하나뿐이라 고른 뒤에는 더 못 고른다
     * @returns {boolean} 채택했다.
     */
    function pick(commentId: string): boolean {
        const v = data.value;
        if (!v || !v.canPick || v.pickedId) return false;
        // MOCK: 서버 `POST /api/posts/{id}/verify/pick`(후보) 대신 화면 안에서만
        v.pickedId = commentId;
        v.canPick = false;
        return true;
    }

    /** AI 답 추천 — 댓글 추천과 같은 규칙(취소 없음) */
    function like(): void {
        const answer = data.value?.answer;
        if (!answer || answer.liked) return;
        // MOCK: 서버가 붙으면 댓글 추천(`useCommentApi().like`) 그대로
        answer.liked = true;
        answer.likeCount += 1;
    }

    return { data, status, load, clear, vote, pick, like };
}
