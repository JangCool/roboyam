<template>
    <!--
        시세 촛대 차트(Apache ECharts — `echarts/core` 에 촛대·막대·선·격자·툴팁·범례·안쪽 확대만 등록 · SVG 렌더러).
        - 촛대: 오름(종가 ≥ 시가) = `upColor` 채움, 내림 = `downColor` 채움(앱이 준 CSS 식을 풀어 쓴다 — 국내 관례는 오름 빨강 · 내림 파랑). 값 축은 오른쪽, 값 범위에 맞춘다.
        - 이동평균선 5 · 20칸: 얇은 선 두 개(흐린 글자색 · 옅은 회색 점선), 왼쪽 위 작은 범례.
        - 거래량: 아래 별도 격자(전체 높이의 약 20%)에 촛대 색을 옅게 한 막대. 모든 봉의 거래량이 null 이면 그 격자를 그리지 않는다.
        - 툴팁: 날짜 · 시가 · 고가 · 저가 · 종가 · 등락률(앞 봉 종가 대비) · 거래량. 확대·이동은 차트 안 마우스 휠·끌기만(아래 막대 없음 — 손가락 화면에서는 끈다, 화면 스크롤과 다투지 않게).
        - 높이: `height`(px). `fill` 이면 이 부품에 주어진 높이(부모 flex 의 `flex-1` 등)를 차트가 채우고 `height` 는 최소 높이(늘면 크기 감시로 다시 그린다).
        스크린 리더: 요약 `aria-label` + 숨긴 표. 색은 테마 CSS 변수를 읽어 넣고 `<html>` 속성·테마 `<style>` 이 바뀌면 다시 칠한다(`StackedBarChart` 와 같은 방식). 서버를 부르지 않는다.
    -->
    <div class="price-candle" :class="{ 'price-candle--fill': fill }">
        <div
            ref="box"
            class="price-candle__box"
            :style="fill ? { flex: '1 1 auto', minHeight: `${height}px` } : { height: `${height}px` }"
            role="img"
            :aria-label="labels.summary"
            data-testid="price-candle-chart"
        />
        <span ref="probe" class="price-candle__probe" aria-hidden="true" />

        <table class="price-candle__sr">
            <caption>{{ labels.tableCaption }}</caption>
            <thead>
                <tr>
                    <th scope="col">{{ labels.date }}</th>
                    <th scope="col">{{ labels.open }}</th>
                    <th scope="col">{{ labels.high }}</th>
                    <th scope="col">{{ labels.low }}</th>
                    <th scope="col">{{ labels.close }}</th>
                    <th v-if="hasVolume" scope="col">{{ labels.volume }}</th>
                </tr>
            </thead>
            <tbody>
                <tr v-for="p in points" :key="p.t">
                    <th scope="row">{{ fmt.date(p.t) }}</th>
                    <td>{{ fmt.value(p.o) }}</td>
                    <td>{{ fmt.value(p.h) }}</td>
                    <td>{{ fmt.value(p.l) }}</td>
                    <td>{{ fmt.value(p.c) }}</td>
                    <td v-if="hasVolume">{{ p.vol === null ? '' : fmt.volume(p.vol) }}</td>
                </tr>
            </tbody>
        </table>
    </div>
</template>

<script setup lang="ts">
import { type BarSeriesOption, BarChart, type CandlestickSeriesOption, CandlestickChart, type LineSeriesOption, LineChart } from 'echarts/charts';
import {
    type DataZoomComponentOption,
    DataZoomInsideComponent,
    type GridComponentOption,
    GridComponent,
    type LegendComponentOption,
    LegendComponent,
    type TooltipComponentOption,
    TooltipComponent,
} from 'echarts/components';
import { type ComposeOption, type ECharts, init, use } from 'echarts/core';
import { SVGRenderer } from 'echarts/renderers';
import type { PriceCandleFormat, PriceCandleLabels, PriceCandlePoint } from './PriceCandleChart.types';

use([CandlestickChart, BarChart, LineChart, GridComponent, TooltipComponent, LegendComponent, DataZoomInsideComponent, SVGRenderer]);

type ChartOption = ComposeOption<
    CandlestickSeriesOption | BarSeriesOption | LineSeriesOption | GridComponentOption | TooltipComponentOption | LegendComponentOption | DataZoomComponentOption
>;

interface Props {
    /** 봉(오래된 차례) */
    points: PriceCandlePoint[];
    labels: PriceCandleLabels;
    format?: Partial<PriceCandleFormat>;
    /** 오름 봉 색 CSS 식 */
    upColor?: string;
    /** 내림 봉 색 CSS 식 */
    downColor?: string;
    /** 높이(px) — `fill` 이면 최소 높이 */
    height?: number;
    /** 부모 높이를 채운다 */
    fill?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
    format: () => ({}),
    upColor: 'var(--price-up, #dc2626)',
    downColor: 'var(--price-down, #2563eb)',
    height: 280,
    fill: false,
});

const DEFAULT_FORMAT: PriceCandleFormat = {
    value: (v) => v.toLocaleString('en-US'),
    volume: (v) => v.toLocaleString('en-US'),
    pct: (v) => `${v > 0 ? '+' : ''}${v.toFixed(2)}%`,
    date: (t) => t,
    shortDate: (t) => t,
};
const fmt = computed<PriceCandleFormat>(() => ({ ...DEFAULT_FORMAT, ...props.format }));
const hasVolume = computed(() => props.points.some((p) => p.vol !== null));

const box = ref<HTMLElement | null>(null);
const probe = ref<HTMLElement | null>(null);

function resolveColor(expr: string): string {
    const el = probe.value;
    if (!el) return '';
    el.style.color = '';
    el.style.color = expr;
    return getComputedStyle(el).color;
}

/** `rgb(r, g, b)` → 투명도를 넣은 `rgba(…)`. 다른 꼴이면 그대로 */
function withAlpha(rgb: string, alpha: number): string {
    const m = rgb.match(/^rgba?\(\s*([\d.]+)[\s,]+([\d.]+)[\s,]+([\d.]+)/);
    return m ? `rgba(${m[1]}, ${m[2]}, ${m[3]}, ${alpha})` : rgb;
}

function escapeHtml(s: string): string {
    return s.replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c] ?? c);
}

/** n칸 이동평균(종가) — 칸이 모자라면 빈 칸('-') */
function movingAverage(n: number): (number | '-')[] {
    const out: (number | '-')[] = [];
    let sum = 0;
    props.points.forEach((p, i) => {
        sum += p.c;
        if (i >= n) sum -= props.points[i - n]!.c;
        out.push(i >= n - 1 ? sum / n : '-');
    });
    return out;
}

function option(): ChartOption {
    const text = resolveColor('var(--p-text-color, #334155)');
    const muted = resolveColor('var(--p-text-muted-color, #64748b)');
    const faint = resolveColor('var(--p-surface-400, #94a3b8)');
    const line = resolveColor('var(--p-content-border-color, #e2e8f0)');
    const bg = resolveColor('var(--p-content-background, #ffffff)');
    const up = resolveColor(props.upColor) || text;
    const down = resolveColor(props.downColor) || muted;
    const font = box.value ? getComputedStyle(box.value).fontFamily : 'sans-serif';
    const f = fmt.value;
    const l = props.labels;
    const pts = props.points;
    const withVol = hasVolume.value;
    const axisText = { color: muted, fontSize: 11, fontFamily: font };
    const dates = pts.map((p) => p.t);
    // 오른쪽 값 축 글자 폭만큼 오른쪽 여백(두 격자의 그림 칸을 맞추려고 containLabel 대신 직접 잰다)
    const widest = pts.reduce((w, p) => Math.max(w, f.value(p.h).length, f.value(p.l).length), 4);
    const right = Math.round(widest * 6.6 + 12);
    const coarse = window.matchMedia?.('(pointer: coarse)').matches === true;

    const xBase = {
        type: 'category' as const,
        data: dates,
        boundaryGap: true,
        axisLine: { lineStyle: { color: line } },
        axisTick: { show: false },
        axisPointer: { label: { show: false } },
    };
    const xLabels = { ...axisText, hideOverlap: true, formatter: (v: string) => f.shortDate(v) };

    const grid: GridComponentOption[] = withVol
        ? [
              { left: 8, right, top: 28, bottom: '28%' },
              { left: 8, right, top: '75%', bottom: 22 },
          ]
        : [{ left: 8, right, top: 28, bottom: 22 }];

    const series: ChartOption['series'] = [
        {
            type: 'candlestick',
            name: l.close,
            data: pts.map((p) => [p.o, p.c, p.l, p.h]),
            barMaxWidth: 10,
            itemStyle: { color: up, color0: down, borderColor: up, borderColor0: down, borderWidth: 1 },
            emphasis: { disabled: true },
        },
        {
            type: 'line',
            name: l.ma5,
            data: movingAverage(5),
            showSymbol: false,
            smooth: false,
            lineStyle: { color: muted, width: 1 },
            itemStyle: { color: muted },
            emphasis: { disabled: true },
        },
        {
            type: 'line',
            name: l.ma20,
            data: movingAverage(20),
            showSymbol: false,
            smooth: false,
            lineStyle: { color: faint, width: 1, type: [4, 3] },
            itemStyle: { color: faint },
            emphasis: { disabled: true },
        },
    ];
    if (withVol) {
        series.push({
            type: 'bar',
            name: l.volume,
            xAxisIndex: 1,
            yAxisIndex: 1,
            barMaxWidth: 10,
            data: pts.map((p) => ({ value: p.vol ?? 0, itemStyle: { color: withAlpha(p.c >= p.o ? up : down, 0.4) } })),
            emphasis: { disabled: true },
        });
    }

    return {
        animation: !window.matchMedia?.('(prefers-reduced-motion: reduce)').matches,
        textStyle: { fontFamily: font },
        legend: {
            data: [l.ma5, l.ma20],
            left: 4,
            top: 2,
            itemWidth: 14,
            itemHeight: 2,
            itemGap: 10,
            icon: 'rect',
            selectedMode: false,
            textStyle: { color: muted, fontSize: 10, fontFamily: font },
        },
        grid,
        axisPointer: { link: [{ xAxisIndex: 'all' }] },
        tooltip: {
            trigger: 'axis',
            confine: true,
            axisPointer: { type: 'line', lineStyle: { color: muted, type: [3, 3] } },
            backgroundColor: bg,
            borderColor: line,
            borderWidth: 1,
            padding: [6, 10],
            textStyle: { color: text, fontSize: 12, fontFamily: font },
            extraCssText: 'border-radius:8px;box-shadow:0 4px 12px rgb(0 0 0 / 0.12);',
            formatter: (params: unknown) => {
                const first = (Array.isArray(params) ? params[0] : params) as { dataIndex?: number } | undefined;
                const i = first?.dataIndex;
                const p = typeof i === 'number' ? pts[i] : undefined;
                if (!p || typeof i !== 'number') return '';
                const prev = pts[i - 1];
                const change = prev && prev.c !== 0 ? ((p.c - prev.c) / prev.c) * 100 : null;
                const tone = change === null || change === 0 ? text : change > 0 ? up : down;
                const row = (name: string, value: string, color = text) =>
                    `<div style="display:flex;justify-content:space-between;gap:16px"><span style="color:${muted}">${escapeHtml(name)}</span><span style="font-weight:600;color:${color}">${escapeHtml(value)}</span></div>`;
                return (
                    `<div style="font-variant-numeric:tabular-nums;min-width:140px">` +
                    `<div style="color:${muted};margin-bottom:2px">${escapeHtml(f.date(p.t))}</div>` +
                    row(l.open, f.value(p.o)) +
                    row(l.high, f.value(p.h), up) +
                    row(l.low, f.value(p.l), down) +
                    row(l.close, f.value(p.c)) +
                    (change === null ? '' : row(l.change, f.pct(change), tone)) +
                    (p.vol === null ? '' : row(l.volume, f.volume(p.vol))) +
                    `</div>`
                );
            },
        },
        xAxis: withVol
            ? [
                  { ...xBase, gridIndex: 0, axisLabel: { show: false } },
                  { ...xBase, gridIndex: 1, axisLabel: xLabels },
              ]
            : [{ ...xBase, gridIndex: 0, axisLabel: xLabels }],
        yAxis: withVol
            ? [
                  { type: 'value', gridIndex: 0, position: 'right', scale: true, splitNumber: 4, axisLabel: { ...axisText, formatter: (v: number) => f.value(v) }, splitLine: { lineStyle: { color: line, type: [2, 3] } } },
                  { type: 'value', gridIndex: 1, position: 'right', splitNumber: 1, axisLabel: { show: false }, splitLine: { show: false } },
              ]
            : [{ type: 'value', gridIndex: 0, position: 'right', scale: true, splitNumber: 4, axisLabel: { ...axisText, formatter: (v: number) => f.value(v) }, splitLine: { lineStyle: { color: line, type: [2, 3] } } }],
        dataZoom: [
            {
                type: 'inside',
                xAxisIndex: withVol ? [0, 1] : [0],
                disabled: coarse,
                zoomOnMouseWheel: true,
                moveOnMouseMove: true,
                minValueSpan: 10,
            },
        ],
        series,
    };
}

let chart: ECharts | null = null;
function render(): void {
    if (!chart) return;
    chart.setOption(option(), { notMerge: true });
}

let frame = 0;
function scheduleRender(): void {
    if (frame) return;
    frame = requestAnimationFrame(() => {
        frame = 0;
        render();
    });
}

let resizeObserver: ResizeObserver | null = null;
let themeObserver: MutationObserver | null = null;

onMounted(() => {
    if (!box.value) return;
    chart = init(box.value, null, { renderer: 'svg' });
    render();
    resizeObserver = new ResizeObserver(() => chart?.resize());
    resizeObserver.observe(box.value);
    themeObserver = new MutationObserver((records) => {
        if (records.some((r) => r.type === 'attributes' || isStyleNode(r.target) || Array.from(r.addedNodes).some(isStyleNode))) scheduleRender();
    });
    themeObserver.observe(document.documentElement, { attributes: true, attributeFilter: ['class', 'style', 'data-theme', 'data-color-scheme', 'data-dark-variant'] });
    themeObserver.observe(document.head, { childList: true, subtree: true, characterData: true });
});

function isStyleNode(node: Node): boolean {
    const el = node.nodeType === Node.TEXT_NODE ? node.parentNode : node;
    return el instanceof HTMLStyleElement;
}

onBeforeUnmount(() => {
    resizeObserver?.disconnect();
    themeObserver?.disconnect();
    if (frame) cancelAnimationFrame(frame);
    chart?.dispose();
    chart = null;
});

watch(
    () => [props.points, props.labels, props.format, props.upColor, props.downColor],
    () => render(),
);
watch(
    () => [props.height, props.fill],
    () => nextTick(() => chart?.resize()),
);
</script>

<style scoped>
.price-candle {
    position: relative;
    min-width: 0;
}
/* 채우기 — 이 부품을 늘린 만큼(부모가 flex 로 높이를 주면) 차트 상자가 따라 는다 */
.price-candle--fill {
    display: flex;
    flex-direction: column;
}
.price-candle__box {
    width: 100%;
}
.price-candle__probe {
    position: absolute;
    width: 0;
    height: 0;
    overflow: hidden;
    visibility: hidden;
    pointer-events: none;
}
.price-candle__sr {
    position: absolute;
    width: 1px;
    height: 1px;
    padding: 0;
    margin: -1px;
    overflow: hidden;
    clip: rect(0, 0, 0, 0);
    white-space: nowrap;
    border: 0;
}
</style>
