<template>
    <!--
        채팅 인용 카드의 작은 차트(사용자 2026-12-09 「코스피200 · 공포탐욕을 인용하면 차트가 떠서 보이게」) — 서버가 보낼 때 적어 둔 값(V319)으로 그린다.
        LINE: 영역 선(마지막 값이 기준보다 높으면 오름 색 · 낮으면 내림 색, 기준이 없으면 처음 값과 비교) + 기준 점선 + 끝 점.
        GAUGE: 공포·탐욕 반원 계기판(가젯과 같은 다섯 칸 · 바늘) + 큰 값.
        꾸밈 그림이다 — 값은 카드 제목 글자에 있다(aria-hidden).
    -->
    <div v-if="chart.type === 'LINE' && line" class="mt-1.5 overflow-hidden rounded-md border border-hairline bg-surface-0 dark:bg-surface-900" aria-hidden="true" data-testid="stock-chat-quote-chart">
        <svg :viewBox="`0 0 ${W} ${H}`" preserveAspectRatio="none" class="block h-16 w-full">
            <defs>
                <linearGradient :id="gradId" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="0%" :style="{ stopColor: color, stopOpacity: 0.28 }" />
                    <stop offset="100%" :style="{ stopColor: color, stopOpacity: 0 }" />
                </linearGradient>
            </defs>
            <line v-if="line.baseY !== null" x1="0" :x2="W" :y1="line.baseY" :y2="line.baseY" stroke-width="1" stroke-dasharray="3 3" vector-effect="non-scaling-stroke" style="stroke: var(--p-text-muted-color); opacity: 0.6" />
            <path :d="line.area" :fill="`url(#${gradId})`" />
            <path :d="line.path" fill="none" stroke-width="1.75" stroke-linejoin="round" vector-effect="non-scaling-stroke" :style="{ stroke: color }" />
        </svg>
    </div>
    <div v-else-if="chart.type === 'GAUGE' && chart.value != null" class="mt-1.5 flex items-center gap-3 rounded-md border border-hairline bg-surface-0 px-2.5 py-1.5 dark:bg-surface-900" aria-hidden="true" data-testid="stock-chat-quote-chart">
        <svg viewBox="0 0 200 112" class="block h-auto w-24 shrink-0">
            <path :d="UtilStock.gaugeArc(0, 25)" fill="none" stroke-width="16" style="stroke: var(--price-down)" />
            <path :d="UtilStock.gaugeArc(25, 45)" fill="none" stroke-width="16" style="stroke: var(--price-down); opacity: 0.5" />
            <path :d="UtilStock.gaugeArc(45, 55)" fill="none" stroke-width="16" style="stroke: var(--p-content-border-color)" />
            <path :d="UtilStock.gaugeArc(55, 75)" fill="none" stroke-width="16" style="stroke: var(--price-up); opacity: 0.5" />
            <path :d="UtilStock.gaugeArc(75, 100)" fill="none" stroke-width="16" style="stroke: var(--price-up)" />
            <line x1="100" y1="100" :x2="needle.x" :y2="needle.y" stroke-width="5" stroke-linecap="round" style="stroke: var(--p-text-color)" />
            <circle cx="100" cy="100" r="8" style="fill: var(--p-text-color)" />
        </svg>
        <div class="min-w-0">
            <div class="text-2xl font-extrabold leading-none tabular-nums">{{ chart.value }}</div>
            <div class="mt-1 text-[0.6875rem] font-bold" :class="UtilStock.fearGreedTone(chart.value)">{{ UtilStockMessages.fearGreedLabel(t, chart.value) }}</div>
        </div>
    </div>
</template>

<script setup lang="ts">
import type { StockChatQuoteChart } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';
import UtilStockMessages from '~/utils/util-stock-messages';

const props = defineProps<{ chart: StockChatQuoteChart }>();

const { t } = useI18n();
const gradId = useId();

const W = 240;
const H = 64;
const PAD = 5;

/** 선 · 영역 · 기준선 좌표(값 범위에 기준도 넣어 기준선이 늘 보이게) */
const line = computed(() => {
    const pts = (props.chart.points ?? []).filter((v) => Number.isFinite(v));
    if (pts.length < 2) return null;
    const base = props.chart.base ?? null;
    const all = base !== null ? [...pts, base] : pts;
    let min = Math.min(...all);
    let max = Math.max(...all);
    if (max - min < 1e-9) {
        min -= 1;
        max += 1;
    }
    const y = (v: number): number => PAD + (1 - (v - min) / (max - min)) * (H - PAD * 2);
    const x = (i: number): number => (i / (pts.length - 1)) * W;
    const path = pts.map((v, i) => `${i ? 'L' : 'M'}${x(i).toFixed(1)} ${y(v).toFixed(1)}`).join('');
    return { path, area: `${path}L${W} ${H}L0 ${H}Z`, baseY: base !== null ? Number(y(base).toFixed(1)) : null };
});
/** 오름 · 내림 색 — 기준(없으면 처음 값) 대비 마지막 값 */
const color = computed(() => {
    const pts = props.chart.points ?? [];
    const ref = props.chart.base ?? pts[0] ?? 0;
    const last = pts.at(-1) ?? ref;
    return last > ref ? 'var(--price-up)' : last < ref ? 'var(--price-down)' : 'var(--p-text-muted-color)';
});
const needle = computed(() => UtilStock.gaugeNeedle(props.chart.value ?? 50));
</script>
