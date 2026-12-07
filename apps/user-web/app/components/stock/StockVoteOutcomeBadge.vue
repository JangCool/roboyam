<template>
    <!--
        지난 투표 하루의 다수 예측 판정 칩(stock-page-contract) — 적중 · 빗나감 · 무효 · 판정 전 · 반반 · 투표 없음(`UtilStock.majorityResult`).
        적중만 강조색, 나머지는 흐린 회색. 투표 카드의 지난 결과 줄과 지난 결과 창 일별 줄이 함께 쓴다.
    -->
    <span
        class="inline-flex shrink-0 items-center rounded px-1.5 py-0.5 text-[0.6875rem] font-semibold leading-none"
        :class="result === 'HIT' ? 'bg-primary/10 text-primary' : 'bg-surface-100 text-muted-color dark:bg-surface-800'"
        data-testid="stock-vote-outcome"
        :data-result="result"
    >
        {{ t(`stock.voteOutcome.${result}`) }}
    </span>
</template>

<script setup lang="ts">
import type { StockVoteHistoryDay } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';

const props = defineProps<{ day: StockVoteHistoryDay }>();

const { t } = useI18n();
const result = computed(() => UtilStock.majorityResult(props.day));
</script>
