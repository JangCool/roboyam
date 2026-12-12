<template>
    <!--
        공포·탐욕 지수(stock-page-contract, 시안 오른쪽 맨 위) — 0~100, 단계: 극단적 공포 · 공포 · 중립 · 탐욕 · 극단적 탐욕(`UtilStock.fearGreedLevel`).
        PC(md 이상): 받은 대상이 둘 이상이면 머리 오른쪽 탭(코스피 → 코인, 사용자 2026-12-08 「코스피가 먼저」)으로 고른 하나를 반원 계기판(공포 파랑 ↔ 탐욕 빨강 다섯 칸 + 바늘) · 계기판 폭 안의 눈금 이름 | 가는 세로선 | 단계 배지(계기판 칸 색) · 큰 값 · 지난 값 두 줄(이름 | 값 — 코인 「어제」 · 코스피 「직전 마감」, 「1주 전」, 변동폭은 안 붙인다) · 맨 아래 얇은 선 위 출처 한 줄로 보인다(사용자 2026-12-08 「눈금 글자는 계기판 아래에서만, 위아래 다 써」 · 다듬은 시안 반영).
        코스피 = 아이로빗 자체 산출(하이퍼리퀴드 코스피200 선물 · ECB 환율 — 공식 지수 아님, 출처 줄에 「자체 산출 · 참고용」과 기준 시점(장 마감 · 야간)을 늘 보인다) · 코인 = alternative.me.
        md 이상은 옆 카드(오늘의 투표) 높이에 맞춰 늘어난다 — 계기판 묶음이 남는 높이를 채워 세로 가운데에 서고, 출처 줄은 맨 아래에 붙는다.
        모바일: 가로 줄의 작은 카드 — 받은 것을 위아래로(이름 · 값 · 단계 한 줄 + 파랑 → 빨강 띠 위 표시). 계기판은 꾸밈이라 값과 단계를 글자로 함께 둔다(화면 읽기 프로그램은 계기판 이름으로 읽는다).
    -->
    <section class="gadget-card md:flex md:flex-col md:pb-2.5!" :aria-labelledby="headingId" data-testid="stock-fear-greed">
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
                    class="inline-flex h-[1.1875rem] cursor-pointer items-center rounded-full px-2 text-[0.6875rem] font-semibold leading-none focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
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
            <!-- PC — 고른 하나의 계기판. 눈금 이름(극단적 공포 · 중립 · 극단적 탐욕)은 계기판 폭 안에서만 · 출처는 카드 맨 아래(xl 고정 높이를 위아래로 다 쓴다) -->
            <!-- 계기판 영역 : 숫자 영역 = 7 : 3(사용자 2026-12-13). 계기판은 132px 폭 · 납작한 반원(세로 = 가로 × 0.82) · 얇은 띠(9) — 눈금 이름은 호의 왼쪽 끝 · 가운데 · 오른쪽 끝에 -->
            <div v-if="current" class="flex min-h-0 flex-1 flex-col max-md:hidden">
                <div class="flex flex-1 items-center gap-3.5">
                    <div class="flex min-w-0 flex-[7_1_0] flex-col items-center">
                        <svg :viewBox="GAUGE_VIEW" class="block h-auto w-[8.25rem]" role="img" :aria-label="gaugeLabel(current)">
                            <path :d="flatArc(0, 25)" fill="none" stroke-width="9" style="stroke: var(--price-down)" />
                            <path :d="flatArc(25, 45)" fill="none" stroke-width="9" style="stroke: var(--price-down); opacity: 0.5" />
                            <path :d="flatArc(45, 55)" fill="none" stroke-width="9" style="stroke: var(--p-content-border-color)" />
                            <path :d="flatArc(55, 75)" fill="none" stroke-width="9" style="stroke: var(--price-up); opacity: 0.5" />
                            <path :d="flatArc(75, 100)" fill="none" stroke-width="9" style="stroke: var(--price-up)" />
                            <line x1="100" y1="100" :x2="needle.x" :y2="needle.y" stroke-width="3" stroke-linecap="round" style="stroke: var(--p-text-color)" />
                            <circle cx="100" cy="100" r="5" style="fill: var(--p-text-color)" />
                        </svg>
                        <!-- 눈금 이름은 한 줄 고정(계기판 폭 안) — 긴 말(영어)은 줄인 글자(fearGreedScale)로 -->
                        <div class="mt-1 grid w-[8.25rem] grid-cols-[1fr_auto_1fr] whitespace-nowrap text-[0.59375rem] leading-none text-muted-color" aria-hidden="true">
                            <span class="text-left">{{ t('stock.fearGreedScale.low') }}</span>
                            <span class="text-center">{{ t('stock.fearGreedScale.mid') }}</span>
                            <span class="text-right">{{ t('stock.fearGreedScale.high') }}</span>
                        </div>
                    </div>
                    <span class="my-1 self-stretch border-l border-hairline" aria-hidden="true" />
                    <div class="min-w-0 flex-[3_1_0]">
                        <div class="flex flex-wrap items-center gap-x-2 gap-y-1">
                            <span class="text-[1.75rem] font-extrabold leading-none tabular-nums">{{ current.value }}</span>
                            <span class="inline-flex rounded-full px-2 py-0.5 text-[0.6875rem] font-bold leading-none" :class="levelBadgeClass(current.value)" :style="levelBadgeStyle(current.value)">
                                {{ UtilStockMessages.fearGreedLabel(t, current.value) }}
                            </span>
                        </div>
                        <dl class="m-0 mt-1.5 grid grid-cols-[auto_auto] justify-start gap-x-2.5 gap-y-0.5 whitespace-nowrap text-xs tabular-nums">
                            <dt class="text-muted-color">{{ t(current.target === 'KR' ? 'stock.fearGreedPastLabel.prevClose' : 'stock.fearGreedPastLabel.yesterday') }}</dt>
                            <dd class="m-0">{{ current.yesterday ?? '—' }}</dd>
                            <dt class="text-muted-color">{{ t('stock.fearGreedPastLabel.weekAgo') }}</dt>
                            <dd class="m-0">{{ current.weekAgo ?? '—' }}</dd>
                        </dl>
                    </div>
                </div>
                <div class="mt-2 flex min-w-0 items-center gap-1 border-t border-hairline pt-1.5 text-[0.6875rem] text-muted-color">
                    <i class="pi pi-info-circle shrink-0 text-[0.6875rem]" aria-hidden="true" />
                    <p class="m-0 min-w-0 flex-1 truncate">{{ sourceText(current) }}</p>
                    <!-- 「채팅에 인용」 — 아래 오른쪽(사용자 2026-12-09) · 고른 대상 -->
                    <StockChatQuoteButton small :label="t(`stock.fearGreedTarget.${current.target}`)" class="-my-1" data-testid="stock-fear-greed-quote" @quote="emit('quote', `fg:${current.target}`)" />
                </div>
            </div>

            <!-- 모바일 — 받은 것을 위아래로 한 줄씩(사용자 2026-12-08 「가로 2단이 아니라 세로 2단」): 이름 · 값 · 단계 한 줄 + 아래 띠 -->
            <div class="flex flex-col gap-2.5 md:hidden">
                <div v-for="item in items" :key="item.target">
                    <div class="flex items-baseline gap-1.5 text-[0.6875rem] text-muted-color">
                        {{ t(`stock.fearGreedTarget.${item.target}`) }}
                        <b class="text-[1.0625rem] tabular-nums text-color">{{ item.value }}</b>
                        <span class="ml-auto font-bold" :class="UtilStock.fearGreedTone(item.value)">{{ UtilStockMessages.fearGreedLabel(t, item.value) }}</span>
                    </div>
                    <div class="relative mt-1.5 h-1.5 rounded-full" :style="{ background: SCALE }" aria-hidden="true">
                        <span class="absolute -top-[3px] -ml-px h-3 w-[3px] rounded-sm bg-(--p-text-color)" :style="{ left: `${item.value}%` }" />
                    </div>
                </div>
                <!-- 모바일 「채팅에 인용」 — 아래 오른쪽(사용자 2026-12-09), 대상마다 하나 -->
                <div class="-mb-1 flex justify-end gap-1">
                    <button
                        v-for="item in items"
                        :key="item.target"
                        type="button"
                        class="inline-flex min-h-7 cursor-pointer items-center gap-1 rounded-md px-1.5 text-[0.6875rem] font-semibold text-muted-color hover:bg-surface-100 hover:text-primary focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800"
                        :aria-label="`${t('stock.chatQuoteToChat')} — ${t(`stock.fearGreedTarget.${item.target}`)}`"
                        :title="t('stock.chatQuoteToChat')"
                        :data-testid="`stock-fear-greed-quote-m-${item.target}`"
                        @click="emit('quote', `fg:${item.target}`)"
                    >
                        <TablerIcon name="message-forward" class="size-3.5" />{{ t(`stock.fearGreedTarget.${item.target}`) }}
                    </button>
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

const emit = defineEmits<{ retry: []; quote: [ref: string] }>();

/** 모바일 띠 — 공포 파랑 → 중립 → 탐욕 빨강 */
const SCALE =
    'linear-gradient(90deg, var(--price-down), color-mix(in srgb, var(--price-down) 45%, transparent) 35%, var(--p-content-border-color) 50%, color-mix(in srgb, var(--price-up) 45%, transparent) 65%, var(--price-up))';

const { t } = useI18n();
const headingId = useId();

/** 받은 대상만 단추로 — 지금 서버는 코인 하나라 단추를 숨긴다 */
const targets = computed(() => UtilStock.FEAR_GREED_TARGETS.filter((tg) => props.items.some((i) => i.target === tg)));
const target = ref<StockFearGreedTarget>(UtilStock.FEAR_GREED_TARGETS[0] ?? 'KR');
const current = computed(() => props.items.find((i) => i.target === target.value) ?? props.items[0] ?? null);
/** 납작한 계기판 — 가로 반지름 80 · 세로 반지름 80 × 0.82(사용자 2026-12-13 「게이지바 높낮이 이쁘게」), 바늘은 그 안쪽 92% */
const GAUGE_RX = 80;
const GAUGE_RY = GAUGE_RX * 0.82;
/** 그림 범위 — 띠 두께(9)와 가운데 점(5)을 넣고 위아래·좌우 5씩 */
const GAUGE_VIEW = '10 25 180 85';
function flatPoint(value: number, rx: number, ry: number): [string, string] {
    const angle = Math.PI * (1 - value / 100);
    return [(100 + rx * Math.cos(angle)).toFixed(1), (100 - ry * Math.sin(angle)).toFixed(1)];
}
function flatArc(from: number, to: number): string {
    const [sx, sy] = flatPoint(from + 1, GAUGE_RX, GAUGE_RY);
    const [ex, ey] = flatPoint(to - 1, GAUGE_RX, GAUGE_RY);
    return `M${sx} ${sy}A${GAUGE_RX} ${GAUGE_RY.toFixed(1)} 0 0 1 ${ex} ${ey}`;
}
const needle = computed(() => {
    const [x, y] = flatPoint(Math.min(100, Math.max(0, current.value?.value ?? 50)), 62 * 0.92, 62 * 0.82 * 0.92);
    return { x, y };
});

/** 단계 배지 — 계기판 칸 색과 같게: 공포 쪽 파랑 · 탐욕 쪽 빨강(옅은 바탕) · 중립 회색 */
function levelBadgeClass(value: number): string {
    return UtilStock.fearGreedLevel(value) === 'NEUTRAL' ? 'bg-surface-100 text-muted-color dark:bg-surface-800' : '';
}

function levelBadgeStyle(value: number): Record<string, string> | undefined {
    const level = UtilStock.fearGreedLevel(value);
    if (level === 'NEUTRAL') return undefined;
    const side = level === 'GREED' || level === 'EXTREME_GREED' ? 'up' : 'down';
    return { color: `var(--price-${side})`, background: `var(--price-${side}-soft-bg)` };
}

/** 출처 줄 — 코스피는 자체 산출 · 기준 시점(장 마감 · 야간) */
function sourceText(item: StockFearGreed): string {
    if (item.target !== 'KR') return t(`stock.fearGreedSource.${item.target}`);
    return t('stock.fearGreedSource.KR', { basis: t(`stock.fearGreedSession.${item.session ?? 'DAY'}`) });
}

function gaugeLabel(item: StockFearGreed): string {
    return t('stock.fearGreedGauge', { target: t(`stock.fearGreedTarget.${item.target}`), value: item.value, level: UtilStockMessages.fearGreedLabel(t, item.value) });
}
</script>
