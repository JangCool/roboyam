<template>
    <!--
        질문·답변 글 보기의 AI 첫 답 칸(사용자 2026-12-12, 시안 `design/maker-area-mockup` ③ · `design/lab-page-mockup/shots/6-verify-ai-answer.png`) — 본문 바로 다음(AI 연애상담소 칸 `CounselPanel` 자리와 같은 방식).
          파란 테두리 상자(채택하면 초록 테두리 — 사람 답의 채택 상자와 같은 색) · 맨 위 「AI 첫 답 — 맞는지 해 보고 알려 주세요」 → AI 답 하나(댓글 부품 `CommentItem` 그대로 — 이름 옆 AI 배지 「AI · 모델」 + 「자동 답변」 · 시각,
          작성자 줄 오른쪽 위 「채택하기」/「채택됨」 — `LabAnswerPick`) → 「해 봤더니」 [✓ 됐어요 n](초록 테두리 알약) [✗ 안 됐어요 n](빨강). 됐어요·안 됐어요 숫자는 질문 상태(미해결·해결됨)와 상관없다.
        사람 답은 아래 일반 댓글이 그린다(채택은 글에 하나 — AI 답을 채택하면 사람 답의 「채택하기」도 사라진다).
        됐어요·안 됐어요는 한 사람 하나(다시 누르면 취소, 다른 쪽을 누르면 옮긴다) — 누르기·추천·채택은 이벤트로 페이지에 올린다(지금은 목업이라 화면 안에서만 바뀐다).
    -->
    <section
        v-if="verify"
        :aria-labelledby="headingId"
        class="my-2 rounded-xl border bg-surface-0 px-3.5 pt-3 dark:bg-surface-900/60"
        :class="picked ? 'border-green-500 dark:border-green-600' : 'border-blue-300 dark:border-blue-800'"
        data-testid="lab-verify-panel"
    >
        <h2 :id="headingId" class="m-0 text-[0.8125rem] font-semibold text-blue-700 dark:text-blue-300">{{ t('lab.verifyPanelTitle') }}</h2>

        <CommentItem :comment="verify.answer" @like="$emit('like')">
            <template #badges>
                <span aria-hidden="true">·</span>
                <span data-testid="lab-verify-auto">{{ t('lab.verifyAuto') }}</span>
            </template>
            <template #header-end>
                <LabAnswerPick :picked="picked" :can-pick="verify.canPick && !verify.pickedId" class="ml-auto" @pick="$emit('pick')" />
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
                </div>
            </template>
        </CommentItem>
    </section>
</template>

<script setup lang="ts">
import type { AiVerifyVote, PostVerifyView } from '~/composables/lab/api/useLabApi.types';

interface Props {
    verify: PostVerifyView | null;
}

const props = withDefaults(defineProps<Props>(), {});

defineEmits<{
    vote: [kind: AiVerifyVote];
    pick: [];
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

/** AI 첫 답이 채택됐다 */
const picked = computed(() => Boolean(props.verify && props.verify.pickedId === props.verify.answer.id));

function count(kind: AiVerifyVote): number {
    return kind === 'WORKED' ? (props.verify?.workedCount ?? 0) : (props.verify?.failedCount ?? 0);
}
</script>
