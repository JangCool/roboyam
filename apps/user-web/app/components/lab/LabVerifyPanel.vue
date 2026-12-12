<template>
    <!--
        AI 답 검증소 글 보기의 AI 첫 답 칸(사용자 2026-12-12, 시안 `design/lab-page-mockup/shots/6-verify-ai-answer.png`) — 본문 바로 다음(AI 연애상담소 칸 `CounselPanel` 자리와 같은 방식).
          파란 테두리 상자 · 맨 위 「AI 첫 답 — 맞는지 해 보고 알려 주세요」 → AI 답 하나(댓글 부품 `CommentItem` 그대로 — 이름 옆 AI 배지 「AI · 모델」 + 「자동 답변」 · 시각)
          → 「해 봤더니」 [✓ 됐어요 n](초록 테두리 알약) [✗ 안 됐어요 n](빨강) …… 오른쪽 작은 글 「「됐어요」 5명이면 「맞음」」 → 글쓴이에게 「해결됐어요」(`CounselPickButton` 과 같은 모양).
          고른 답은 초록 「해결된 답」 표시(상담소 「가장 도움 된 조언」과 같은 모양). 사람 답은 아래 일반 댓글이 그린다.
        됐어요·안 됐어요는 한 사람 하나(다시 누르면 취소, 다른 쪽을 누르면 옮긴다) — 누르기·추천·고르기는 이벤트로 페이지에 올린다(지금은 목업이라 화면 안에서만 바뀐다).
    -->
    <section v-if="verify" :aria-labelledby="headingId" class="my-2 rounded-xl border border-blue-300 bg-surface-0 px-3.5 pt-3 dark:border-blue-800 dark:bg-surface-900/60" data-testid="lab-verify-panel">
        <h2 :id="headingId" class="m-0 text-[0.8125rem] font-semibold text-blue-700 dark:text-blue-300">{{ t('lab.verifyPanelTitle') }}</h2>

        <CommentItem :comment="verify.answer" @like="$emit('like')">
            <template #badges>
                <span aria-hidden="true">·</span>
                <span data-testid="lab-verify-auto">{{ t('lab.verifyAuto') }}</span>
                <span
                    v-if="verify.solved"
                    class="inline-flex shrink-0 items-baseline justify-center gap-1 whitespace-nowrap rounded bg-green-600 px-1.5 py-1 text-[0.6875rem] font-semibold leading-none text-white dark:bg-green-500 dark:text-green-950"
                    data-testid="lab-verify-solved"
                >
                    <i class="pi pi-check text-[0.625rem]" aria-hidden="true" /><span class="chip-label">{{ t('lab.verifySolved') }}</span>
                </span>
            </template>
            <template #after>
                <!-- 해 봤더니 — 됐어요 · 안 됐어요 -->
                <div class="mt-2 flex flex-wrap items-center gap-x-2 gap-y-1.5" role="group" :aria-label="t('lab.verifyTriedLabel')" data-testid="lab-verify-votes">
                    <span class="text-xs text-muted-color" aria-hidden="true">{{ t('lab.verifyTriedLabel') }}</span>
                    <button
                        v-for="v in VOTES"
                        :key="v.kind"
                        type="button"
                        class="inline-flex min-h-8 items-center gap-1 rounded-full border px-3 text-[0.8125rem] font-semibold focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                        :class="verify.myVote === v.kind ? v.on : v.off"
                        :aria-pressed="verify.myVote === v.kind"
                        :aria-label="t('lab.verifyVoteAria', { name: t(v.label), n: count(v.kind) })"
                        :data-testid="`lab-verify-${v.kind.toLowerCase()}`"
                        @click="$emit('vote', v.kind)"
                    >
                        <i :class="v.icon" class="text-[0.6875rem]" aria-hidden="true" />{{ t(v.label) }}
                        <span class="tabular-nums">{{ count(v.kind) }}</span>
                    </button>
                    <span class="ml-auto text-[0.6875rem] text-muted-color" data-testid="lab-verify-rule">{{ t('lab.verifyRule', { n: UtilLab.VERIFY_CORRECT_MIN }) }}</span>
                </div>
                <!-- 해결됐어요 — 글쓴이가 가장 도움 된 답을 고른다(판정은 서버 `canSolve`) -->
                <div v-if="verify.canSolve" class="mt-1.5">
                    <Button type="button" icon="pi pi-check-circle" :label="t('lab.verifySolve')" size="small" severity="success" variant="outlined" rounded data-testid="lab-verify-solve" @click="$emit('solve')" />
                </div>
            </template>
        </CommentItem>
    </section>
</template>

<script setup lang="ts">
import type { AiVerifyVote, PostVerifyView } from '~/composables/lab/api/useLabApi.types';
import UtilLab from '~/utils/util-lab';

interface Props {
    verify: PostVerifyView | null;
}

const props = withDefaults(defineProps<Props>(), {});

defineEmits<{
    vote: [kind: AiVerifyVote];
    solve: [];
    like: [];
}>();

/** 두 단추 — 누르지 않았으면 색 테두리 알약, 눌렀으면 같은 색으로 채운다 */
const VOTES = [
    {
        kind: 'WORKED',
        label: 'lab.verifyWorked',
        icon: 'pi pi-check',
        off: 'border-green-500 text-green-700 hover:bg-green-50 dark:border-green-600 dark:text-green-400 dark:hover:bg-green-950/40',
        on: 'border-green-600 bg-green-600 text-white dark:border-green-500 dark:bg-green-500 dark:text-green-950',
    },
    {
        kind: 'FAILED',
        label: 'lab.verifyFailed',
        icon: 'pi pi-times',
        off: 'border-red-400 text-red-700 hover:bg-red-50 dark:border-red-600 dark:text-red-400 dark:hover:bg-red-950/40',
        on: 'border-red-600 bg-red-600 text-white dark:border-red-500 dark:bg-red-500 dark:text-red-950',
    },
] as const satisfies readonly { kind: AiVerifyVote; label: string; icon: string; off: string; on: string }[];

const { t } = useI18n();
const headingId = useId();

function count(kind: AiVerifyVote): number {
    return kind === 'WORKED' ? (props.verify?.workedCount ?? 0) : (props.verify?.failedCount ?? 0);
}
</script>
