<template>
    <!--
        주식 페이지 가운데 차트 카드(stock-page-contract) — 고른 항목의 이름 · 값 · 등락 + 기간 단추(일/주/월) + 마지막 봉의 「시가 · 고가 · 저가 · 거래량」 한 줄 + 촛대 차트(`PriceCandleChart`, `@irobit/chart` — ECharts: 촛대 · 이동평균 5·20 · 거래량 막대) + 출처 한 줄 + 「트레이딩뷰에서 보기」.
        `fill` 이면 카드가 받은 높이를 차트가 채운다(PC xl 에서 부르는 쪽이 카드 높이를 약 330px 로 고정할 때 — `height` 는 최소 높이).
        가격 튐을 거른 항목(`checking`)은 값·등락 대신 「확인 중」. 해외 추정가는 보조 칩이 「해외 추정 · 종가 대비」, 출처 줄이 「국내 거래소 체결가 아님 · 시초가 오차」다. 모바일은 「개장까지 HH:MM:SS」(`nextOpenAt` — 이 부품이 매초 센다)와 추정가 안내 한 줄을 차트 아래에 더 보인다(PC 는 「지금 이슈」 띠가 센다).
        트레이딩뷰 링크는 종목·지수만(`UtilStock.tradingViewUrl`) — 새 창, 출처를 넘기지 않는다(`noopener noreferrer`). 환율·코인·금리는 링크 없음.
        촛대 색은 오름 빨강 · 내림 파랑(`--price-up`·`--price-down`). 거래량이 없는 항목(환율 · 금리 · 유가 · 해외 추정가)은 거래량 칸·막대를 빼고 그린다. 차트는 불러오는 중 · 오류(다시 시도) · 빈 자료를 다룬다.
    -->
    <section class="gadget-card" :class="fill ? 'flex flex-col' : ''" :aria-labelledby="headingId" data-testid="stock-chart-card">
        <div class="flex flex-wrap items-end gap-x-3.5 gap-y-1.5 pt-3 md:pt-2">
            <h2 :id="headingId" class="m-0 text-lg font-bold leading-tight" data-testid="stock-chart-name">{{ name }}</h2>
            <span v-if="quote.checking" class="text-base font-bold leading-none text-muted-color" :title="t('stock.checkingHint')" data-testid="stock-chart-checking"><i class="pi pi-hourglass mr-1 text-xs" aria-hidden="true" />{{ t('stock.checking') }}</span>
            <template v-else>
                <span class="text-[1.625rem] font-extrabold leading-none tabular-nums">{{ UtilStock.value(quote.value, quote.decimals) }}</span>
                <span class="text-sm font-bold tabular-nums" :class="UtilStock.toneClass(quote.changePct)">{{ UtilStock.pct(quote.changePct) }}</span>
            </template>
            <span class="inline-flex items-center rounded bg-surface-100 px-1.5 py-0.5 text-[0.6875rem] font-semibold leading-none text-muted-color dark:bg-surface-800">
                <span class="chip-label">{{ UtilStockMessages.quoteSub(t, quote, group) }}</span>
            </span>
            <button
                v-if="backLabel"
                type="button"
                class="ml-auto inline-flex min-h-7 cursor-pointer items-center gap-1 rounded-full bg-surface-100 px-2.5 text-xs font-semibold leading-none text-muted-color hover:text-color focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary dark:bg-surface-800"
                data-testid="stock-chart-back"
                @click="emit('back')"
            >
                <i class="pi pi-moon text-[0.6875rem]" aria-hidden="true" />{{ backLabel }}
            </button>
            <div class="flex gap-1" :class="backLabel ? '' : 'ml-auto'" role="group" :aria-label="t('stock.periodTabs')" data-testid="stock-period">
                <button
                    v-for="p in UtilStock.PERIODS"
                    :key="p"
                    type="button"
                    class="inline-flex min-h-7 min-w-8 cursor-pointer items-center justify-center rounded-full px-2.5 text-xs font-semibold leading-none focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                    :class="p === period ? 'bg-surface-800 text-surface-0 dark:bg-surface-100 dark:text-surface-900' : 'bg-surface-100 text-muted-color hover:text-color dark:bg-surface-800'"
                    :aria-pressed="p === period"
                    :aria-label="UtilStockMessages.periodName(t, p)"
                    :data-testid="`stock-period-${p}`"
                    @click="emit('period', p)"
                >
                    {{ t(`stock.period.${p}`) }}
                </button>
            </div>
            <StockChatQuoteButton v-if="!quote.checking && quote.value != null" :label="name" data-testid="stock-chart-quote" @quote="emit('quote', `market:${quote.key}`)" />
        </div>

        <dl v-if="last" class="m-0 mt-2 flex flex-wrap gap-x-4 gap-y-0.5 text-xs text-muted-color" data-testid="stock-chart-ohlc">
            <div class="flex gap-1">
                <dt>{{ t('stock.chartOpen') }}</dt>
                <dd class="m-0 font-bold tabular-nums text-color">{{ UtilStock.value(last.o, quote.decimals) }}</dd>
            </div>
            <div class="flex gap-1">
                <dt>{{ t('stock.chartHigh') }}</dt>
                <dd class="m-0 font-bold tabular-nums price-up">{{ UtilStock.value(last.h, quote.decimals) }}</dd>
            </div>
            <div class="flex gap-1">
                <dt>{{ t('stock.chartLow') }}</dt>
                <dd class="m-0 font-bold tabular-nums price-down">{{ UtilStock.value(last.l, quote.decimals) }}</dd>
            </div>
            <div v-if="last.vol !== null" class="flex gap-1">
                <dt>{{ t('stock.chartVolume') }}</dt>
                <dd class="m-0 font-bold tabular-nums text-color">{{ UtilStock.value(last.vol, 0) }}</dd>
            </div>
        </dl>

        <div class="mt-3" :class="fill ? 'flex min-h-0 flex-1 flex-col' : ''" :aria-busy="status === 'loading'">
            <div v-if="status === 'loading'" role="status" :aria-label="t('stock.chartLoading')" class="grid flex-1 place-items-center" :style="{ minHeight: `${height}px` }">
                <div class="h-full w-full animate-pulse rounded-lg bg-surface-100 dark:bg-surface-800" aria-hidden="true" />
            </div>
            <ErrorState v-else-if="status === 'error'" :title="t('stock.chartLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
            <EmptyState v-else-if="points.length === 0" :title="t('stock.chartEmpty')" icon="pi pi-chart-line" />
            <PriceCandleChart v-else :class="fill ? 'flex-1' : ''" :points="points" :labels="labels" :format="format" :height="height" :fill="fill" />
        </div>

        <div class="mt-2 flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-muted-color">
            <span v-if="countdown" class="tabular-nums md:hidden" data-testid="stock-chart-countdown">
                {{ t('stock.openIn') }} <b class="font-bold text-color">{{ countdown }}</b>
            </span>
            <span :class="quote.estimate ? 'max-md:hidden' : ''">{{ UtilStockMessages.sourceLine(t, quote, group, period) }}</span>
            <a
                v-if="tradingViewUrl"
                :href="tradingViewUrl"
                target="_blank"
                rel="noopener noreferrer"
                class="ml-auto inline-flex items-center gap-1 rounded font-semibold text-primary hover:underline focus-visible:outline-2 focus-visible:outline-primary"
                data-testid="stock-tradingview-link"
            >
                {{ t('stock.tradingViewLink') }}
                <i class="pi pi-external-link text-[0.625rem]" aria-hidden="true" />
                <span class="sr-only">({{ t('stock.newWindow') }})</span>
            </a>
        </div>
        <p v-if="quote.estimate" class="m-0 mt-2 text-[0.6875rem] text-muted-color md:hidden" data-testid="stock-estimate-notice">{{ t(quote.market === 'US' ? 'stock.estimateNoticeUs' : 'stock.estimateNotice') }}</p>
    </section>
</template>

<script setup lang="ts">
import type { PriceCandleFormat, PriceCandleLabels } from '#layers/chart/components/PriceCandleChart.types';
import type { StockBoardGroup, StockPeriod, StockQuote, StockSeriesPoint } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';
import UtilStockMessages from '~/utils/util-stock-messages';

interface Props {
    quote: StockQuote;
    group: StockBoardGroup;
    /** 보이는 이름(언어에 맞춘 것) */
    name: string;
    period: StockPeriod;
    /** 종가 줄(오래된 차례) — 받은 것이 고른 항목·기간의 것일 때만 */
    points?: StockSeriesPoint[];
    status: 'loading' | 'ready' | 'error';
    errorMessage?: string;
    /** 차트 높이(px) — `fill` 이면 최소 높이 */
    height?: number;
    /** 카드가 받은 높이를 차트가 채운다(부르는 쪽이 카드 높이를 늘릴 때) */
    fill?: boolean;
    /** 다음 국내 주간장 개장 시각(ISO-8601) — 모바일에 「개장까지」를 센다. 모르면 null */
    nextOpenAt?: string | null;
    /** 야간 추정 카드로 돌아가는 단추 글 — 비면 단추 없음 */
    backLabel?: string;
}

const props = withDefaults(defineProps<Props>(), { points: () => [], errorMessage: '', height: 280, fill: false, nextOpenAt: null, backLabel: '' });

const emit = defineEmits<{ period: [period: StockPeriod]; retry: []; back: []; quote: [ref: string] }>();

const { t } = useI18n();
const time = useDisplayTime();
const headingId = useId();

const countdown = useStockCountdown(() => props.nextOpenAt);

const tradingViewUrl = computed(() => UtilStock.tradingViewUrl(props.quote));

/** 마지막 봉 — 머리 아래 「시가 · 고가 · 저가 · 거래량」 */
const last = computed(() => props.points[props.points.length - 1] ?? null);

const labels = computed<PriceCandleLabels>(() => ({
    summary: props.points.length ? UtilStockMessages.chartSummary(t, props.name, props.quote, props.period, props.points) : '',
    tableCaption: t('stock.chartTable', { name: props.name, period: UtilStockMessages.periodName(t, props.period) }),
    date: t('stock.chartDate'),
    open: t('stock.chartOpen'),
    high: t('stock.chartHigh'),
    low: t('stock.chartLow'),
    close: t('stock.chartClose'),
    change: t('stock.chartChange'),
    volume: t('stock.chartVolume'),
    ma5: t('stock.chartMa5'),
    ma20: t('stock.chartMa20'),
}));

const format = computed<PriceCandleFormat>(() => {
    const decimals = props.quote.decimals;
    const period = props.period;
    const tv = time.value;
    return {
        value: (v) => UtilStock.value(v, decimals),
        volume: (v) => UtilStock.value(v, 0),
        pct: (v) => UtilStock.pct(v),
        date: (ymd) => tv.serviceDate(ymd),
        shortDate: (ymd) => UtilStock.axisDate(ymd, period),
    };
});
</script>
