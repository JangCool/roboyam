<template>
    <!--
        시간대 흐름 선 차트(Apache ECharts — `echarts/core` 에 선·격자·툴팁·기준선만 등록 · SVG 렌더러). 야간 추정처럼 한 시간대 안의 값 흐름을 그린다.
        - 선: 마지막 값이 기준값(`tone: 'base'` 기준선, 없으면 첫 값) 이상이면 오름 색, 아래면 내림 색. 선 아래는 같은 색을 아주 옅게 채운다.
        - 기준선(`levels`): 가로 점선 + 오른쪽 끝 짧은 이름. 값 축 범위는 흐름과 기준선을 모두 담는다(멀리 떨어진 선은 부르는 쪽이 빼서 넘긴다).
        - 툴팁: 시각 · 값. 확대·이동 없음(한 시간대만 보인다).
        - 높이: `height`(px). `fill` 이면 부모가 준 높이를 채우고 `height` 는 최소 높이. 부모가 CSS 변수 `--session-line-min` 을 주면 그 값이 최소 높이다(높이가 고정된 카드에서 남은 자리만큼 줄어들게 — 주식 데스크톱 코스피200 추정, 사용자 2026-12-12).
        스크린 리더: 요약 `aria-label` + 숨긴 표. 색은 테마 CSS 변수를 읽어 넣고 `<html>` 속성·테마 `<style>` 이 바뀌면 다시 칠한다(`PriceCandleChart` 와 같은 방식). 서버를 부르지 않는다.
    -->
    <div class="session-line" :class="{ 'session-line--fill': fill }">
        <div
            ref="box"
            class="session-line__box"
            :style="fill ? { flex: '1 1 auto', minHeight: `var(--session-line-min, ${height}px)` } : { height: `${height}px` }"
            role="img"
            :aria-label="labels.summary"
            data-testid="session-line-chart"
        />
        <span ref="probe" class="session-line__probe" aria-hidden="true" />

        <table class="session-line__sr">
            <caption>{{ labels.tableCaption }}</caption>
            <thead>
                <tr>
                    <th scope="col">{{ labels.time }}</th>
                    <th scope="col">{{ labels.value }}</th>
                </tr>
            </thead>
            <tbody>
                <tr v-for="p in tablePoints" :key="p.t">
                    <th scope="row">{{ fmt.time(p.t) }}</th>
                    <td>{{ fmt.value(p.v) }}</td>
                </tr>
            </tbody>
        </table>
    </div>
</template>

<script setup lang="ts">
import { type LineSeriesOption, LineChart } from 'echarts/charts';
import { type GridComponentOption, GridComponent, type MarkLineComponentOption, MarkLineComponent, type TooltipComponentOption, TooltipComponent } from 'echarts/components';
import { type ComposeOption, type ECharts, graphic, init, use } from 'echarts/core';
import { SVGRenderer } from 'echarts/renderers';
import type { SessionLineFormat, SessionLineLabels, SessionLineLevel, SessionLinePoint } from './SessionLineChart.types';

use([LineChart, GridComponent, TooltipComponent, MarkLineComponent, SVGRenderer]);

type ChartOption = ComposeOption<LineSeriesOption | GridComponentOption | TooltipComponentOption | MarkLineComponentOption>;

interface Props {
    /** 흐름(오래된 차례) */
    points: SessionLinePoint[];
    labels: SessionLineLabels;
    /** 가로 기준선 — 기준값(`base`) · 범위 선(`up`·`down`) */
    levels?: SessionLineLevel[];
    format?: Partial<SessionLineFormat>;
    /** 오름 색 CSS 식 */
    upColor?: string;
    /** 내림 색 CSS 식 */
    downColor?: string;
    /** 높이(px) — `fill` 이면 최소 높이 */
    height?: number;
    /** 부모 높이를 채운다 */
    fill?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
    levels: () => [],
    format: () => ({}),
    upColor: 'var(--price-up, #dc2626)',
    downColor: 'var(--price-down, #2563eb)',
    height: 200,
    fill: false,
});

const DEFAULT_FORMAT: SessionLineFormat = {
    value: (v) => v.toLocaleString('en-US'),
    time: (t) => t,
    shortTime: (t) => t,
};
const fmt = computed<SessionLineFormat>(() => ({ ...DEFAULT_FORMAT, ...props.format }));

/** 숨긴 표는 30분마다 한 줄(5분 흐름이면 6칸에 하나) + 마지막 — 읽을 만한 길이로 */
const tablePoints = computed(() => {
    const pts = props.points;
    const every = Math.max(1, Math.ceil(pts.length / 24));
    return pts.filter((_, i) => i % every === 0 || i === pts.length - 1);
});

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

/** y축 눈금 칸 수(글자는 하나 더 — 5개) */
const Y_SPLITS = 4;

/** `from`~`to` 를 덮는 깔끔한 간격(1·1.5·2·2.5·3·4·5·6·8 × 10ⁿ)의 Y_SPLITS 칸 범위 — 눈금 글자가 늘 Y_SPLITS + 1 개 */
function yTicks(from: number, to: number): { min: number; max: number; step: number } {
    const span = to > from ? to - from : Math.abs(to) * 0.01 || 1;
    const exp = Math.pow(10, Math.floor(Math.log10(span / Y_SPLITS)));
    for (const m of [1, 1.5, 2, 2.5, 3, 4, 5, 6, 8, 10, 15, 20, 25, 30, 40, 50, 60, 80, 100]) {
        const step = m * exp;
        const min = Math.floor(from / step) * step;
        if (min + step * Y_SPLITS >= to - step * 1e-9) return { min, max: min + step * Y_SPLITS, step };
    }
    return { min: from, max: to, step: span / Y_SPLITS };
}

function escapeHtml(s: string): string {
    return s.replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c] ?? c);
}

function option(): ChartOption {
    const text = resolveColor('var(--p-text-color, #334155)');
    const muted = resolveColor('var(--p-text-muted-color, #64748b)');
    const line = resolveColor('var(--p-content-border-color, #e2e8f0)');
    const bg = resolveColor('var(--p-content-background, #ffffff)');
    const up = resolveColor(props.upColor) || text;
    const down = resolveColor(props.downColor) || muted;
    const font = box.value ? getComputedStyle(box.value).fontFamily : 'sans-serif';
    const f = fmt.value;
    const pts = props.points;
    const axisText = { color: muted, fontSize: 11, fontFamily: font };

    const base = props.levels.find((lv) => lv.tone === 'base')?.value ?? pts[0]?.v ?? 0;
    const lastValue = pts[pts.length - 1]?.v ?? base;
    const tone = lastValue >= base ? up : down;
    const toneOf = (lv: SessionLineLevel) => (lv.tone === 'up' ? up : lv.tone === 'down' ? down : muted);

    // 값 축 범위 — 흐름과 기준선을 모두 담고 위아래로 조금 띄운다
    const all = [...pts.map((p) => p.v), ...props.levels.map((lv) => lv.value)];
    const lo = all.length ? Math.min(...all) : 0;
    const hi = all.length ? Math.max(...all) : 1;
    const pad = Math.max((hi - lo) * 0.08, Math.abs(hi) * 0.001);
    const y = yTicks(lo - pad, hi + pad);
    const widest = all.reduce((w, v) => Math.max(w, f.value(v).length), 4);

    return {
        animation: !window.matchMedia?.('(prefers-reduced-motion: reduce)').matches,
        textStyle: { fontFamily: font },
        grid: { left: 8, right: Math.round(widest * 6.6 + 14), top: 12, bottom: 22 },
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
                const p = typeof first?.dataIndex === 'number' ? pts[first.dataIndex] : undefined;
                if (!p) return '';
                const color = p.v >= base ? up : down;
                return `<div style="font-variant-numeric:tabular-nums"><div style="color:${muted};margin-bottom:2px">${escapeHtml(f.time(p.t))}</div><div style="font-weight:700;color:${color}">${escapeHtml(f.value(p.v))}</div></div>`;
            },
        },
        xAxis: {
            type: 'category',
            data: pts.map((p) => p.t),
            boundaryGap: false,
            axisLine: { lineStyle: { color: line } },
            axisTick: { show: false },
            axisLabel: { ...axisText, hideOverlap: true, formatter: (v: string) => f.shortTime(v) },
        },
        yAxis: {
            type: 'value',
            position: 'right',
            // 눈금 글자 5개(사용자 2026-12-11 「y축 숫자 5개만」) — 깔끔한 간격 4칸으로 범위를 맞춘다(splitNumber 는 어림이라 6개가 나왔다)
            min: y.min,
            max: y.max,
            interval: y.step,
            axisLabel: { ...axisText, formatter: (v: number) => f.value(v) },
            splitLine: { lineStyle: { color: line, type: [2, 3] } },
        },
        series: [
            {
                type: 'line',
                data: pts.map((p) => p.v),
                showSymbol: false,
                smooth: false,
                lineStyle: { color: tone, width: 1.6 },
                itemStyle: { color: tone },
                areaStyle: {
                    origin: 'start',
                    color: new graphic.LinearGradient(0, 0, 0, 1, [
                        { offset: 0, color: withAlpha(tone, 0.18) },
                        { offset: 1, color: withAlpha(tone, 0) },
                    ]),
                },
                emphasis: { disabled: true },
                markLine: {
                    silent: true,
                    symbol: 'none',
                    animation: false,
                    data: props.levels.map((lv) => ({
                        yAxis: lv.value,
                        lineStyle: { color: toneOf(lv), type: lv.tone === 'base' ? [4, 3] : [2, 3], width: 1, opacity: lv.tone === 'base' ? 0.9 : 0.7 },
                        // 첫 글자 ▲·▼ 는 작게(사용자 2026-12-12 「차트 안의 화살표도 작게」) — 숫자는 그대로 10
                        label: { show: true, position: 'insideEndTop', formatter: /^[▲▼]/.test(lv.label) ? `{a|${lv.label[0]}}${lv.label.slice(1)}` : lv.label, color: toneOf(lv), fontSize: 10, fontFamily: font, rich: { a: { fontSize: 6, color: toneOf(lv), fontFamily: font, padding: [0, 1, 1, 0] } } },
                    })),
                },
            },
        ],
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

function isStyleNode(node: Node): boolean {
    const el = node.nodeType === Node.TEXT_NODE ? node.parentNode : node;
    return el instanceof HTMLStyleElement;
}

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

onBeforeUnmount(() => {
    resizeObserver?.disconnect();
    themeObserver?.disconnect();
    if (frame) cancelAnimationFrame(frame);
    chart?.dispose();
    chart = null;
});

watch(
    () => [props.points, props.levels, props.labels, props.format, props.upColor, props.downColor],
    () => render(),
);
watch(
    () => [props.height, props.fill],
    () => nextTick(() => chart?.resize()),
);
</script>

<style scoped>
.session-line {
    position: relative;
    min-width: 0;
}
.session-line--fill {
    min-height: 0;
    display: flex;
    flex-direction: column;
}
.session-line__box {
    width: 100%;
}
.session-line__probe {
    position: absolute;
    width: 0;
    height: 0;
    overflow: hidden;
    visibility: hidden;
    pointer-events: none;
}
.session-line__sr {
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
