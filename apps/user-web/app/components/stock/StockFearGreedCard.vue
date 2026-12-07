<template>
    <!--
        공포·탐욕 지수(stock-page-contract, 시안 오른쪽 맨 위) — 0~100, 단계: 극단적 공포 · 공포 · 중립 · 탐욕 · 극단적 탐욕(`UtilStock.fearGreedLevel`).
        PC(md 이상): 받은 대상이 둘 이상이면 머리 오른쪽 단추로 고른 하나를(지금 서버는 키 없는 alternative.me 코인 지수 하나만 — 국장은 키 없는 출처가 없어 뺐다) 반원 계기판(공포 파랑 ↔ 탐욕 빨강 다섯 칸 + 바늘) · 큰 값 · 단계 · 「어제 · 1주 전」 · 눈금 이름 · 출처 한 줄로 보인다.
        xl 은 오른쪽 열에서 이슈 + 차트 높이에 맞춰 늘어난다 — 계기판 묶음을 남는 높이의 세로 가운데에 둬 아래가 비어 보이지 않게 한다.
        모바일: 채팅 탭 위 가로 줄의 작은 카드 — 받은 것을 나란히(값 · 단계 · 파랑 → 빨강 띠 위 표시). 계기판은 꾸밈이라 값과 단계를 글자로 함께 둔다(화면 읽기 프로그램은 계기판 이름으로 읽는다).
    -->
    <section class="gadget-card xl:flex xl:flex-col" :aria-labelledby="headingId" data-testid="stock-fear-greed">
        <div class="gadget-head flex h-11 min-w-0 items-center gap-1.5 md:h-12">
            <i class="pi pi-gauge text-sm text-primary" aria-hidden="true" />
            <h2 :id="headingId" class="m-0 shrink-0 text-base font-bold max-md:text-sm">{{ t('stock.fearGreedTitle') }}</h2>
            <span class="min-w-0 truncate text-[0.6875rem] text-muted-color md:hidden">· {{ t('stock.fearGreedStripNote') }}</span>
            <span class="flex-1" />
            <div v-if="targets.length > 1" class="flex shrink-0 gap-0.5 max-md:hidden" role="group" :aria-label="t('stock.fearGreedTabs')">
                <button
                    v-for="tg in targets"
                    :key="tg"
                    type="button"
                    class="inline-flex min-h-7 cursor-pointer items-center rounded-full px-2 text-xs font-semibold leading-none focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                    :class="tg === target ? 'bg-surface-800 text-surface-0 dark:bg-surface-100 dark:text-surface-900' : 'bg-surface-100 text-muted-color hover:text-color dark:bg-surface-800'"
                    :aria-pressed="tg === target"
                    :data-testid="`stock-fear-greed-${tg}`"
                    @click="target = tg"
                >
                    {{ t(`stock.fearGreedTarget.${tg}`) }}
                </button>
            </div>
        </div>

        <div v-if="status === 'loading'" role="status" :aria-label="t('stock.sentimentLoading')" class="flex items-center gap-3">
            <div class="h-16 w-28 animate-pulse rounded-t-full bg-surface-100 dark:bg-surface-800" aria-hidden="true" />
            <div class="h-8 flex-1 animate-pulse rounded bg-surface-100 dark:bg-surface-800" aria-hidden="true" />
        </div>
        <ErrorState v-else-if="status === 'error'" :title="t('stock.sentimentLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
        <template v-else>
            <!-- PC — 고른 하나의 계기판 -->
            <div v-if="current" class="max-md:hidden xl:flex xl:flex-1 xl:flex-col xl:justify-center">
                <div class="flex items-center gap-3">
                    <svg width="132" height="76" viewBox="0 0 200 112" class="shrink-0" role="img" :aria-label="gaugeLabel(current)">
                        <path :d="UtilStock.gaugeArc(0, 25)" fill="none" stroke-width="16" style="stroke: var(--price-down)" />
                        <path :d="UtilStock.gaugeArc(25, 45)" fill="none" stroke-width="16" style="stroke: var(--price-down); opacity: 0.5" />
                        <path :d="UtilStock.gaugeArc(45, 55)" fill="none" stroke-width="16" style="stroke: var(--p-content-border-color)" />
                        <path :d="UtilStock.gaugeArc(55, 75)" fill="none" stroke-width="16" style="stroke: var(--price-up); opacity: 0.5" />
                        <path :d="UtilStock.gaugeArc(75, 100)" fill="none" stroke-width="16" style="stroke: var(--price-up)" />
                        <line x1="100" y1="100" :x2="needle.x" :y2="needle.y" stroke-width="4" stroke-linecap="round" style="stroke: var(--p-text-color)" />
                        <circle cx="100" cy="100" r="7" style="fill: var(--p-text-color)" />
                    </svg>
                    <div class="min-w-0 flex-1">
                        <div class="flex items-baseline gap-1.5">
                            <span class="text-[1.875rem] font-extrabold leading-none tabular-nums">{{ current.value }}</span>
                            <span class="text-sm font-bold" :class="UtilStock.fearGreedTone(current.value)">{{ UtilStockMessages.fearGreedLabel(t, current.value) }}</span>
                        </div>
                        <div class="mt-1.5 text-xs tabular-nums text-muted-color">{{ t('stock.fearGreedPast', { yesterday: current.yesterday, weekAgo: current.weekAgo }) }}</div>
                    </div>
                </div>
                <div class="mt-1.5 flex justify-between text-[0.625rem] text-muted-color" aria-hidden="true">
                    <span>{{ t('stock.fearGreedLevel.EXTREME_FEAR') }}</span>
                    <span>{{ t('stock.fearGreedLevel.NEUTRAL') }}</span>
                    <span>{{ t('stock.fearGreedLevel.EXTREME_GREED') }}</span>
                </div>
                <p class="m-0 mt-1 text-[0.6875rem] text-muted-color">{{ t(`stock.fearGreedSource.${current.target}`) }}</p>
            </div>

            <!-- 모바일 — 받은 것을 나란히(하나면 한 칸) -->
            <div class="grid gap-3 md:hidden" :class="items.length > 1 ? 'grid-cols-2' : 'grid-cols-1'">
                <div v-for="item in items" :key="item.target">
                    <div class="flex items-baseline gap-1 text-[0.6875rem] text-muted-color">
                        {{ t(`stock.fearGreedTarget.${item.target}`) }}
                        <b class="text-[1.0625rem] tabular-nums text-color">{{ item.value }}</b>
                    </div>
                    <div class="text-[0.6875rem] font-bold" :class="UtilStock.fearGreedTone(item.value)">{{ UtilStockMessages.fearGreedLabel(t, item.value) }}</div>
                    <div class="relative mt-1.5 h-1.5 rounded-full" :style="{ background: SCALE }" aria-hidden="true">
                        <span class="absolute -top-[3px] -ml-px h-3 w-[3px] rounded-sm bg-(--p-text-color)" :style="{ left: `${item.value}%` }" />
                    </div>
                </div>
            </div>
        </template>
    </section>
</template>

<script setup lang="ts">
import type { StockFearGreed, StockFearGreedTarget } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';
import UtilStockMessages from '~/utils/util-stock-messages';

interface Props {
    items: StockFearGreed[];
    status: 'loading' | 'ready' | 'error';
    errorMessage?: string;
}

const props = withDefaults(defineProps<Props>(), { errorMessage: '' });

const emit = defineEmits<{ retry: [] }>();

/** 모바일 띠 — 공포 파랑 → 중립 → 탐욕 빨강 */
const SCALE =
    'linear-gradient(90deg, var(--price-down), color-mix(in srgb, var(--price-down) 45%, transparent) 35%, var(--p-content-border-color) 50%, color-mix(in srgb, var(--price-up) 45%, transparent) 65%, var(--price-up))';

const { t } = useI18n();
const headingId = useId();

/** 받은 대상만 단추로 — 지금 서버는 코인 하나라 단추를 숨긴다 */
const targets = computed(() => UtilStock.FEAR_GREED_TARGETS.filter((tg) => props.items.some((i) => i.target === tg)));
const target = ref<StockFearGreedTarget>('COIN');
const current = computed(() => props.items.find((i) => i.target === target.value) ?? props.items[0] ?? null);
const needle = computed(() => UtilStock.gaugeNeedle(current.value?.value ?? 50));

function gaugeLabel(item: StockFearGreed): string {
    return t('stock.fearGreedGauge', { target: t(`stock.fearGreedTarget.${item.target}`), value: item.value, level: UtilStockMessages.fearGreedLabel(t, item.value) });
}
</script>
