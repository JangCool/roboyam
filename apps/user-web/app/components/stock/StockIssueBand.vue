<template>
    <!--
        「지금 이슈」 띠(stock-page-contract, 시안 가운데 맨 위) — 빨강 옅은 칩 「지금 이슈」 + 제목(서버·운영자 문구) + 설명 + 등락률 + 오른쪽 「국내 주간장 개장까지 HH:MM:SS」.
        한 줄로 놓는다 — 자리가 모자라면 설명만 말줄임(칩 · 제목 · 등락 · 남은 시간은 줄지 않는다). 위아래 여백은 얇게.
        제목은 이슈에 항목 키가 있으면 단추 — 누르면 그 항목을 고른다(`select`). 남은 시간은 이 부품이 매초 센다(`useStockCountdown` — 다음 개장 시각은 이슈에 실려 온다).
    -->
    <section class="gadget-card py-2.5!" data-headless :aria-label="t('stock.issueTag')" data-testid="stock-issue">
        <div class="flex min-w-0 items-center gap-x-3">
            <span class="inline-flex shrink-0 items-center rounded px-1.5 py-0.5 text-[0.6875rem] font-bold leading-none" :style="{ color: 'var(--price-up)', background: 'var(--price-up-soft-bg)' }">
                <span class="chip-label">{{ t('stock.issueTag') }}</span>
            </span>
            <button
                v-if="issue.key"
                type="button"
                class="shrink-0 cursor-pointer whitespace-nowrap rounded text-sm font-semibold hover:underline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
                data-testid="stock-issue-title"
                @click="emit('select', issue.key)"
            >
                {{ issue.title }}
            </button>
            <span v-else class="shrink-0 whitespace-nowrap text-sm font-semibold">{{ issue.title }}</span>
            <span class="min-w-0 truncate text-[0.8125rem] text-muted-color" :title="issue.detail">{{ issue.detail }}</span>
            <span v-if="issue.changePct !== null" class="shrink-0 text-[0.8125rem] font-bold tabular-nums" :class="UtilStock.toneClass(issue.changePct)">{{ UtilStock.pct(issue.changePct) }}</span>
            <span v-if="countdown" class="ml-auto inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap pl-2 text-xs text-muted-color" data-testid="stock-issue-countdown">
                {{ t('stock.issueOpenIn') }}
                <span class="text-sm font-extrabold tabular-nums text-color">{{ countdown }}</span>
            </span>
        </div>
    </section>
</template>

<script setup lang="ts">
import type { StockIssue } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';

interface Props {
    issue: StockIssue;
}

const props = withDefaults(defineProps<Props>(), {});

const emit = defineEmits<{ select: [key: string] }>();

const { t } = useI18n();
/** 개장까지 남은 시간 — 다음 개장 시각을 모르면 빈 글자(오른쪽 칸을 그리지 않는다) */
const countdown = useStockCountdown(() => props.issue.nextOpenAt);
</script>
