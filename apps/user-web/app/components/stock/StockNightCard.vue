<template>
    <!--
        코스피200 야간 추정 카드(stock-page-contract — 가운데 맨 위 주인공, 사용자 2026-12-07 「야선 정보를 메인으로」).
        시세 목록에서 코스피200(기본)을 고르면 가운데 1줄에 이 카드, 다른 항목을 고르면 같은 칸에 차트 카드(그 머리의 「야간 추정」 단추로 돌아온다) — 한 칸에 하나만.
        머리(달 아이콘 · 제목 · 「자체 추정」 칩 · 진행 중/지난밤 마감/다음 야간 기다림(15:30~18:00 — 차트 대신 시작 안내, 시가·고가·저가 「—」) · 오른쪽 「국내 주간장 개장까지 HH:MM:SS」)
        → 큰 값 · 등락(주간 종가 대비 — 주간 종가 스냅샷이 아직 없으면 「주간 종가 기준을 모으는 중」)
        → 시간대 흐름 선 차트(`SessionLineChart` — 주간 종가 점선 · 변동 범위 1단계 위아래 점선)
        → 지표 한 줄(시가 · 고가 · 저가 · 주간 종가 · 실현 변동성(구간 이름) · 갱신 시각)
        → 변동 범위 1~3단계(위 오름 색 · 아래 내림 색 — 「목표가」가 아니라 변동성으로 잰 범위, 기준이 없으면 줄째 숨김) → 출처 한 줄.
        값은 모두 키 없는 공개 API(하이퍼리퀴드)에서 받은 것만 — 가짜 값으로 빈칸을 채우지 않는다(사용자 2026-12-07).
        `fill` 이면 받은 높이를 차트가 채운다(xl 에서 부르는 쪽이 높이를 고정).
        불러오는 중 · 오류(다시 시도)를 다룬다. 값이 없으면(null — 출처가 꺼졌거나 값을 거름) 부르는 쪽이 카드를 그리지 않는다.
    -->
    <section class="gadget-card" :class="fill ? 'flex flex-col' : ''" :aria-labelledby="headingId" data-testid="stock-night">
        <div class="flex min-w-0 flex-wrap items-center gap-x-2 gap-y-1 pt-3 md:pt-2">
            <i class="pi pi-moon text-sm text-primary" aria-hidden="true" />
            <h2 :id="headingId" class="m-0 text-base font-bold" data-testid="stock-night-title">{{ t('stock.nightTitle') }}</h2>
            <span class="inline-flex items-center rounded bg-surface-100 px-1.5 py-0.5 text-[0.6875rem] font-semibold leading-none text-muted-color dark:bg-surface-800">
                <span class="chip-label">{{ t('stock.nightChip') }}</span>
            </span>
            <span v-if="night" class="inline-flex items-center gap-1 text-xs font-semibold" :class="night.state === 'LIVE' ? 'text-green-600 dark:text-green-400' : 'text-muted-color'" data-testid="stock-night-state">
                <span v-if="night.state === 'LIVE'" class="size-1.5 rounded-full bg-current" aria-hidden="true" />
                {{ stateLabel }}
            </span>
            <span v-if="countdown" class="ml-auto inline-flex items-center gap-1.5 whitespace-nowrap text-xs text-muted-color" data-testid="stock-night-countdown">
                {{ t('stock.issueOpenIn') }}
                <span class="text-sm font-extrabold tabular-nums text-color">{{ countdown }}</span>
            </span>
        </div>

        <div v-if="status === 'loading'" class="mt-3 flex flex-1 flex-col gap-3" role="status" :aria-label="t('stock.nightLoading')">
            <div class="h-8 w-1/2 animate-pulse rounded bg-surface-100 dark:bg-surface-800" aria-hidden="true" />
            <div class="min-h-40 flex-1 animate-pulse rounded-lg bg-surface-100 dark:bg-surface-800" aria-hidden="true" />
        </div>
        <ErrorState v-else-if="status === 'error'" :title="t('stock.nightLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
        <template v-else-if="night">
            <div class="mt-2 flex flex-wrap items-end justify-between gap-x-6 gap-y-2">
                <div class="flex flex-wrap items-baseline gap-x-2.5 gap-y-0.5">
                    <span class="text-[2rem] font-extrabold leading-none tabular-nums" data-testid="stock-night-value">{{ UtilStock.value(night.value, 2) }}</span>
                    <template v-if="night.dayClose !== null && night.changePct !== null">
                        <span class="text-sm font-bold tabular-nums" :class="UtilStock.toneClass(night.changePct)">{{ UtilStock.signed(night.change, 2) }} ({{ UtilStock.pct(night.changePct) }})</span>
                        <span class="text-xs text-muted-color">{{ t('stock.nightVsClose', { close: UtilStock.value(night.dayClose, 2) }) }}</span>
                    </template>
                    <span v-else class="text-xs text-muted-color" data-testid="stock-night-no-base">{{ t('stock.nightNoBase') }}</span>
                </div>
            </div>

            <div class="mt-2" :class="fill ? 'flex min-h-0 flex-1 flex-col' : ''">
                <div
                    v-if="night.state === 'WAITING'"
                    class="flex flex-col items-center justify-center gap-1 rounded-lg border border-dashed border-(--line) px-4 text-center"
                    :class="fill ? 'flex-1' : ''"
                    :style="{ minHeight: `${height}px` }"
                    data-testid="stock-night-waiting"
                >
                    <i class="pi pi-clock text-lg text-muted-color" aria-hidden="true" />
                    <p class="m-0 text-sm font-semibold">{{ t('stock.nightWaitingTitle', { from: time.clock(night.from) }) }}</p>
                    <p class="m-0 text-xs text-muted-color">{{ t('stock.nightWaitingHint') }}</p>
                </div>
                <SessionLineChart v-else :class="fill ? 'flex-1' : ''" :points="night.points" :levels="levels" :labels="labels" :format="format" :height="height" :fill="fill" />
            </div>

            <dl class="m-0 mt-2 grid grid-cols-3 gap-x-4 gap-y-1 text-xs sm:grid-cols-6" data-testid="stock-night-stats">
                <div v-for="s in stats" :key="s.key" class="flex min-w-0 flex-col">
                    <dt class="text-muted-color">{{ s.label }}</dt>
                    <dd class="m-0 truncate font-bold tabular-nums" :class="s.tone">{{ s.value }}</dd>
                </div>
            </dl>

            <div v-if="night.ranges.length" class="mt-2 flex flex-wrap items-center gap-x-4 gap-y-1 border-t border-hairline pt-2 text-xs" data-testid="stock-night-ranges">
                <span class="font-semibold text-muted-color">{{ t('stock.nightRange') }}</span>
                <span class="inline-flex flex-wrap gap-x-3 tabular-nums price-up">
                    <span v-for="r in night.ranges" :key="`u${r.step}`">▲{{ r.step }} <b class="font-bold">{{ UtilStock.value(r.up, 2) }}</b></span>
                </span>
                <span class="inline-flex flex-wrap gap-x-3 tabular-nums price-down">
                    <span v-for="r in night.ranges" :key="`d${r.step}`">▼{{ r.step }} <b class="font-bold">{{ UtilStock.value(r.down, 2) }}</b></span>
                </span>
            </div>
            <p class="m-0 mt-1.5 text-[0.6875rem] text-muted-color">{{ t('stock.nightSource') }}</p>
        </template>
    </section>
</template>

<script setup lang="ts">
import type { SessionLineFormat, SessionLineLabels, SessionLineLevel } from '#layers/chart/components/SessionLineChart.types';
import type { StockNight } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';

interface Props {
    night: StockNight | null;
    status: 'loading' | 'ready' | 'error';
    errorMessage?: string;
    /** 차트 높이(px) — `fill` 이면 최소 높이 */
    height?: number;
    /** 받은 높이를 차트가 채운다(부르는 쪽이 카드 높이를 고정할 때) */
    fill?: boolean;
}

const props = withDefaults(defineProps<Props>(), { errorMessage: '', height: 170, fill: false });

const emit = defineEmits<{ retry: [] }>();

const { t } = useI18n();
const display = useDisplayTime();
const time = computed(() => display.value);
const headingId = useId();

const countdown = useStockCountdown(() => props.night?.nextOpenAt ?? null);

/** 차트 기준선 — 주간 종가(점선) + 변동 범위 1단계 위아래(그보다 먼 단계는 아래 줄에만) */
const levels = computed<SessionLineLevel[]>(() => {
    const n = props.night;
    if (!n) return [];
    const first = n.ranges.find((r) => r.step === 1);
    const out: SessionLineLevel[] = n.dayClose === null ? [] : [{ value: n.dayClose, label: t('stock.nightCloseLine'), tone: 'base' }];
    if (first) out.push({ value: first.up, label: '▲1', tone: 'up' }, { value: first.down, label: '▼1', tone: 'down' });
    return out;
});

const labels = computed<SessionLineLabels>(() => {
    const n = props.night;
    return {
        summary: n
            ? t('stock.nightSummary', { from: time.value.clock(n.from), to: time.value.clock(n.updatedAt), value: UtilStock.value(n.value, 2), pct: n.changePct === null ? t('stock.nightNoBase') : UtilStock.pct(n.changePct), high: UtilStock.value(n.high, 2), low: UtilStock.value(n.low, 2) })
            : '',
        tableCaption: t('stock.nightTitle'),
        time: t('stock.nightTime'),
        value: t('stock.nightValue'),
    };
});

const format = computed<SessionLineFormat>(() => {
    const tv = time.value;
    return { value: (v) => UtilStock.value(v, 2), time: (iso) => tv.clock(iso), shortTime: (iso) => tv.clock(iso) };
});

/** 실현 변동성 구간 이름 — 15 미만 잔잔 · 25 미만 보통 · 35 미만 활발 · 그 이상 거셈 */
function volBand(v: number): string {
    if (v < 15) return t('stock.nightVol.CALM');
    if (v < 25) return t('stock.nightVol.NORMAL');
    if (v < 35) return t('stock.nightVol.ACTIVE');
    return t('stock.nightVol.WILD');
}

/** 머리의 상태 글자 — 진행 중 · 지난밤 마감 · 다음 야간 기다림(15:30~18:00) */
const stateLabel = computed(() => {
    const n = props.night;
    if (!n) return '';
    const tv = time.value;
    if (n.state === 'LIVE') return t('stock.nightLive', { from: tv.clock(n.from), to: tv.clock(n.to) });
    if (n.state === 'WAITING') return t('stock.nightWaiting', { from: tv.clock(n.from) });
    return t('stock.nightClosed', { to: tv.clock(n.to) });
});

const stats = computed(() => {
    const n = props.night;
    if (!n) return [];
    // 기다리는 동안(WAITING)은 야간 시가·고가·저가가 아직 없다 — 서버가 지금 값을 채워 주지만 「—」로 둔다
    const waiting = n.state === 'WAITING';
    return [
        { key: 'open', label: t('stock.chartOpen'), value: waiting ? UtilStock.NO_CHANGE : UtilStock.value(n.open, 2), tone: '' },
        { key: 'high', label: t('stock.chartHigh'), value: waiting ? UtilStock.NO_CHANGE : UtilStock.value(n.high, 2), tone: waiting ? '' : 'price-up' },
        { key: 'low', label: t('stock.chartLow'), value: waiting ? UtilStock.NO_CHANGE : UtilStock.value(n.low, 2), tone: waiting ? '' : 'price-down' },
        { key: 'close', label: t('stock.nightCloseLine'), value: n.dayClose === null ? UtilStock.NO_CHANGE : UtilStock.value(n.dayClose, 2), tone: '' },
        { key: 'vol', label: t('stock.nightRealizedVol'), value: n.realizedVol === null ? UtilStock.NO_CHANGE : `${n.realizedVol.toFixed(1)} · ${volBand(n.realizedVol)}`, tone: '' },
        { key: 'at', label: t('stock.nightUpdated'), value: time.value.clock(n.updatedAt), tone: '' },
    ];
});
</script>
