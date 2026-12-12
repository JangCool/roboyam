import type { AiVerifyVote, PostVerifyView } from '~/composables/lab/api/useLabApi.types';
import { mockPostVerify } from '~/composables/lab/api/mock/lab-mock';
import UtilLab from '~/utils/util-lab';

/**
 * 글 보기의 AI 답 검증소 칸 하나(사용자 2026-12-12) — AI 첫 답 · 「해 봤더니」 됐어요/안 됐어요 · 「해결됐어요」 · AI 답 추천.
 * 페이지가 글을 받은 뒤 검증소 게시판 글(`UtilLab.VERIFY_SLUG`)일 때만 `load` 한다(그 밖은 `clear`). 상태는 이 화면의 `ref` 다.
 * 서버가 없다 — 받기·누르기는 모두 화면 안에서만 바뀌는 목업(`// MOCK:`)이라 페이지는 개발 서버에서만(`import.meta.dev`) `load` 한다(운영 빌드는 칸 없음). 서버가 붙으면 `useLabApi`(후보) 한 겹으로 바꾸고 그 한정을 뗀다.
 */
export function usePostVerify(postId: MaybeRef<string>) {
    const data = ref<PostVerifyView | null>(null);

    /** 검증소 글이다 — 칸을 채운다(글 쓴 시각은 목업 답 시각에만 쓴다) */
    function load(postCreatedAt: string): void {
        // MOCK: 서버 `GET /api/posts/{id}/verify`(후보) 대신 목업 칸
        data.value = mockPostVerify(toValue(postId), postCreatedAt);
    }

    /** 검증소 글이 아니다 — 칸을 비운다 */
    function clear(): void {
        data.value = null;
    }

    // 다른 글로 가면 지난 글의 칸을 비운다 — 다시 채우는 것은 페이지가 글을 받은 뒤
    watch(
        () => toValue(postId),
        () => clear(),
    );

    /** 「해 봤더니」 한 표 — 한 사람 하나, 같은 쪽을 다시 누르면 취소, 다른 쪽을 누르면 옮긴다 */
    function vote(kind: AiVerifyVote): void {
        const v = data.value;
        if (!v) return;
        // MOCK: 서버 `PUT·DELETE /api/posts/{id}/verify/vote`(후보) 대신 화면 안에서만 센다
        if (v.myVote === 'WORKED') v.workedCount -= 1;
        if (v.myVote === 'FAILED') v.failedCount -= 1;
        v.myVote = v.myVote === kind ? null : kind;
        if (v.myVote === 'WORKED') v.workedCount += 1;
        if (v.myVote === 'FAILED') v.failedCount += 1;
        v.status = UtilLab.verifyStatus(v.workedCount, v.failedCount, v.fixedAnswerCount);
    }

    /** 「해결됐어요」 — 글쓴이가 이 답으로 해결됐다고 고른다 */
    function solve(): void {
        const v = data.value;
        if (!v || !v.canSolve) return;
        // MOCK: 서버 `POST /api/posts/{id}/verify/solve`(후보) 대신 화면 안에서만
        v.solved = true;
        v.canSolve = false;
    }

    /** AI 답 추천 — 댓글 추천과 같은 규칙(취소 없음) */
    function like(): void {
        const answer = data.value?.answer;
        if (!answer || answer.liked) return;
        // MOCK: 서버가 붙으면 댓글 추천(`useCommentApi().like`) 그대로
        answer.liked = true;
        answer.likeCount += 1;
    }

    return { data, load, clear, vote, solve, like };
}
