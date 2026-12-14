<template>
    <!--
        글쓰기 화면의 개척자 칸(pioneer-history-contract 규칙 2·10, 시안 09):
          · 줄 서기 안내 — 이 글로 개척자 줄에 설 수 있으면(`eligibility.canQueue`) 「이 글로 ○○ 개척자 줄에 서요」 + 확정 조건 한 줄
          · 아직 못 서는 까닭이 글 수·레벨이면(`reason` POSTS·LEVEL) 흐린 한 줄로 조건을 알린다(그 밖의 까닭은 안내 없음)
          · 강조 토글 — 이 게시판의 확정된 개척자면 「✦ 개척자 강조」(호박색 테두리 카드 + 토글 + 이번 달 남은 횟수). 켜면 글을 만든 뒤 강조를 켠다(부모가 POST).
            이번 달 횟수를 다 썼거나 이미 강조 중인 글이 있으면 흐리게 + 까닭.
    -->
    <div class="flex flex-col gap-3">
        <p v-if="eligibility?.canQueue" class="m-0 flex items-start gap-2 rounded-lg bg-amber-50 px-3 py-2.5 text-xs leading-relaxed text-amber-900 dark:bg-amber-400/10 dark:text-amber-100" role="note" data-testid="write-pioneer-queue">
            <TablerIcon name="flag" class="mt-px size-4 shrink-0" :class="UtilPioneer.FLAG_CLASS" />
            <span>
                <b class="font-semibold">{{ t('pioneer.writeQueueTitle', { board: boardName }) }}</b>
                <span class="block text-amber-800/80 dark:text-amber-100/70">{{ UtilPioneerMessages.rule(t, eligibility.minBodyChars, eligibility.holdDays) }}</span>
            </span>
        </p>
        <p v-else-if="waitText" class="m-0 flex items-start gap-2 rounded-lg bg-surface-100 px-3 py-2.5 text-xs leading-relaxed text-muted-color dark:bg-surface-800" role="note" data-testid="write-pioneer-wait">
            <TablerIcon name="flag" class="mt-px size-4 shrink-0" />
            <span>{{ waitText }}</span>
        </p>

        <div
            v-if="highlight"
            class="flex items-center gap-3 rounded-xl border px-4 py-3"
            :class="highlightDisabled ? 'border-surface opacity-70' : 'border-amber-400/70 bg-amber-50/60 dark:border-amber-400/40 dark:bg-amber-400/[0.06]'"
            data-testid="write-pioneer-highlight"
        >
            <ToggleSwitch :model-value="modelValue" :input-id="toggleId" :disabled="disabled || highlightDisabled" @update:model-value="emit('update:modelValue', Boolean($event))" />
            <label :for="toggleId" class="min-w-0 flex-1 cursor-pointer">
                <span class="flex flex-wrap items-center gap-1.5 text-sm font-semibold">
                    <TablerIcon name="sparkles" class="size-4 text-amber-500 dark:text-[#fbbf24]" />{{ t('pioneer.highlightTitle') }}
                    <span class="inline-flex items-center gap-0.5 text-[0.6875rem] font-semibold text-emerald-700 dark:text-emerald-300"><TablerIcon name="flag" class="size-3" />{{ t('pioneer.chip') }}</span>
                </span>
                <span class="mt-0.5 block text-xs text-muted-color">{{ highlightText }}</span>
            </label>
            <span class="shrink-0 text-right text-xs text-muted-color">
                {{ t('pioneer.highlightLeftLabel') }}
                <b class="block text-sm font-bold tabular-nums text-amber-600 dark:text-[#fbbf24]">{{ highlight.left }} / {{ highlight.perMonth }}</b>
            </span>
        </div>
    </div>
</template>

<script setup lang="ts">
import type { PioneerWriteHighlight } from '~/components/pioneer/PioneerWriteCard.types';
import type { PioneerEligibility } from '~/composables/pioneer/api/usePioneerApi.types';
import UtilPioneer from '~/utils/util-pioneer';
import UtilPioneerMessages from '~/utils/util-pioneer-messages';

interface Props {
    /** 줄 서기 판정 — 없으면 안내 없음 */
    eligibility?: PioneerEligibility | null;
    /** 강조 토글 — 없으면 토글 없음(이 게시판의 확정된 개척자가 아니다) */
    highlight?: PioneerWriteHighlight | null;
    boardName: string;
    /** 강조를 켤까 */
    modelValue?: boolean;
    disabled?: boolean;
}

const props = withDefaults(defineProps<Props>(), { eligibility: null, highlight: null, modelValue: false, disabled: false });
const emit = defineEmits<{ (e: 'update:modelValue', value: boolean): void }>();

const { t } = useI18n();
const toggleId = useId();
const highlightDisabled = computed(() => !props.highlight || props.highlight.left <= 0 || props.highlight.busy);
/** 아직 줄을 못 서는 까닭이 글 수·레벨일 때의 안내 */
const waitText = computed(() => {
    const e = props.eligibility;
    if (!e || e.canQueue) return '';
    if (e.reason === 'POSTS') return t('pioneer.writeWaitPosts', { board: props.boardName, min: e.minPosts ?? 0, left: e.postsLeft ?? 0 });
    if (e.reason === 'LEVEL') return t('pioneer.writeWaitLevel', { board: props.boardName, level: e.minLevel ?? 1 });
    return '';
});
const highlightText = computed(() => {
    const h = props.highlight;
    if (!h) return '';
    if (h.busy) return t('pioneer.highlightBusy');
    if (h.left <= 0) return t('pioneer.highlightUsedUp');
    return t('pioneer.highlightText', { board: props.boardName, days: h.days });
});
</script>
