<template>
    <!--
        경제 일정(stock-page-contract) — 오늘부터 다가오는 일정 줄(언제 · 무엇 · 중요도 칩). 제목은 서버(운영자) 문구 그대로.
        시각이 정해진 일정은 표시 시간대의 「12월 9일 (화) 22:30」 꼴(`useDisplayTime().slot`), 하루 종일·시각 미정은 날짜만(`serviceDate`).
        `narrowXl` 이면 xl(오른쪽 좁은 열)에서 날짜를 윗줄, 제목·칩을 아랫줄로 둔다.
        중요도: 높음 = 빨강 옅은 칩 · 보통 = 주 색상 옅은 칩 · 휴장 = 회색 칩(늘 글자와 함께).
    -->
    <section class="gadget-card" :aria-labelledby="headingId" data-testid="stock-events">
        <div class="gadget-head flex h-11 min-w-0 items-center gap-1.5 md:h-12">
            <i class="pi pi-calendar text-sm text-primary" aria-hidden="true" />
            <h2 :id="headingId" class="m-0 truncate text-base font-bold">{{ t('stock.eventsTitle') }}</h2>
        </div>

        <div v-if="status === 'loading'" role="status" :aria-label="t('stock.eventsLoading')">
            <div v-for="n in 4" :key="n" class="border-t border-hairline py-2.5 first:border-t-0" aria-hidden="true">
                <div class="h-3.5 animate-pulse rounded bg-surface-100 dark:bg-surface-800" :class="n % 2 ? 'w-11/12' : 'w-3/4'" />
            </div>
        </div>
        <ErrorState v-else-if="status === 'error'" :title="t('stock.eventsLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
        <EmptyState v-else-if="events.length === 0" :title="t('stock.eventsEmpty')" icon="pi pi-calendar" />
        <ul v-else class="m-0 list-none p-0">
            <li v-for="e in events" :key="e.id" class="flex items-center gap-2 border-t border-hairline py-2 text-[0.8125rem] first:border-t-0" :class="narrowXl ? 'xl:flex-wrap xl:gap-y-0.5' : ''" data-testid="stock-event">
                <span class="w-36 shrink-0 tabular-nums text-muted-color" :class="narrowXl ? 'xl:w-full xl:text-xs' : ''">{{ when(e) }}</span>
                <span class="min-w-0 flex-1 truncate">{{ e.title }}</span>
                <span class="inline-flex shrink-0 items-center rounded px-1.5 py-0.5 text-[0.6875rem] font-semibold leading-none" :class="CHIP[e.importance]">
                    <span class="chip-label">{{ t(`stock.importance.${e.importance}`) }}</span>
                </span>
            </li>
        </ul>
    </section>
</template>

<script setup lang="ts">
import type { StockEvent, StockEventImportance } from '~/composables/stock/api/useStockApi.types';

interface Props {
    events: StockEvent[];
    status: 'loading' | 'ready' | 'error';
    errorMessage?: string;
    /** xl 에서 좁은 열(약 20rem)에 놓인다 — 날짜를 윗줄로 */
    narrowXl?: boolean;
}

withDefaults(defineProps<Props>(), { errorMessage: '', narrowXl: false });

const emit = defineEmits<{ retry: [] }>();

const CHIP: Record<StockEventImportance, string> = {
    HIGH: 'bg-red-100 text-red-800 dark:bg-red-950 dark:text-red-200',
    NORMAL: 'bg-primary/10 text-primary',
    HOLIDAY: 'bg-surface-100 text-muted-color dark:bg-surface-800',
};

const { t } = useI18n();
const time = useDisplayTime();
const headingId = useId();

function when(e: StockEvent): string {
    return e.at ? time.value.slot(e.at) : time.value.serviceDate(e.date);
}
</script>
