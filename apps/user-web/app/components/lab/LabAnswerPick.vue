<template>
    <!--
        질문·답변 답의 채택 표시(시안 `design/maker-area-mockup` ③) — 답 작성자 줄 오른쪽 위(`CommentItem` 의 `header-end` 슬롯).
          채택한 답: 초록 「✓ 채택됨」(채운 칩 — 글자가 늘 있다) · 아직 채택이 없고 글쓴이가 보면: 초록 테두리 작은 단추 「채택하기」 · 그 밖은 그리지 않는다.
        AI 첫 답 칸(`LabVerifyPanel`)과 사람 답(일반 댓글 `CommentSection` `answerPick`)이 같이 쓴다. 판정(누가 채택할 수 있나)은 부르는 쪽. 세로 맞춤 components.md 2-4.
    -->
    <span
        v-if="picked"
        class="inline-flex shrink-0 items-baseline justify-center gap-1 whitespace-nowrap rounded bg-green-600 px-1.5 py-1 text-[0.6875rem] font-semibold leading-none text-white dark:bg-green-500 dark:text-green-950"
        data-testid="lab-answer-picked"
    >
        <i class="pi pi-check text-[0.625rem]" aria-hidden="true" /><span class="chip-label">{{ t('lab.verifyPicked') }}</span>
    </span>
    <button
        v-else-if="canPick"
        type="button"
        class="inline-flex min-h-7 shrink-0 items-center whitespace-nowrap rounded-md border border-green-500 px-2 text-xs font-semibold text-green-700 hover:bg-green-50 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary dark:border-green-600 dark:text-green-400 dark:hover:bg-green-950/40"
        data-testid="lab-answer-pick"
        @click="$emit('pick')"
    >
        {{ t('lab.verifyPick') }}
    </button>
</template>

<script setup lang="ts">
interface Props {
    /** 이 답이 채택됐다 */
    picked?: boolean;
    /** 보는 사람이 이 답을 채택할 수 있다(글쓴이 · 아직 채택 없음 — 부르는 쪽이 판정) */
    canPick?: boolean;
}

withDefaults(defineProps<Props>(), { picked: false, canPick: false });

defineEmits<{ pick: [] }>();

const { t } = useI18n();
</script>
