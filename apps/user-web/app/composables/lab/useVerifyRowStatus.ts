import type { InjectionKey } from 'vue';
import type { PostRow } from '~/composables/board/api/usePostApi.types';
import type { AiVerifyStatus } from '~/composables/lab/api/useLabApi.types';

/** 질문·답변 글 줄의 상태 문맥 — 글 줄 → 상태(질문·답변 목록이 아니면 null) */
type VerifyRowStatusOf = (row: PostRow) => AiVerifyStatus | null;

const KEY: InjectionKey<VerifyRowStatusOf> = Symbol('verify-row-status');

/**
 * 질문·답변 게시판(`verify`) 목록이 게시판 목록 부품(테마 `postList:*`)을 쓸 때, 글 줄 제목(`PostRowTitle`)의 제목 앞에 상태 칩(미해결·해결됨)을 붙이게 한다(사용자 2026-12-12).
 * 게시판 목록 화면만 건다 — 다른 목록(최신글·인기글 등)의 글 줄에는 붙지 않는다. setup 에서 부른다.
 * 지금은 화면 확정 전이라 상태를 목업으로 정한다 — 서버가 붙으면 글 줄의 상태 칸(후보 `PostRow.verify`)을 읽는다.
 */
export function provideVerifyRowStatus(of: VerifyRowStatusOf): void {
    provide(KEY, of);
}

/**
 * 이 글 줄에 붙일 검증 상태 — 검증소 목록이 아니면 null. setup 에서 부른다.
 */
export function useVerifyRowStatus(row: () => PostRow) {
    const of = inject(KEY, null);
    return computed(() => (of ? of(row()) : null));
}
