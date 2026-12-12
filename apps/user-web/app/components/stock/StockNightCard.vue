<template>
    <!--
        코스피200 추정 카드 — 주간·야간 바꾸기 단추 하나(사용자 2026-12-08 「버튼 2개 두지 말고 하나로」 · 사용자 2026-12-08 「주간 차트도, 시간대에 따라 주간·야간 탭으로」, stock-page-contract — 가운데 맨 위 주인공, 사용자 2026-12-07 「야선 정보를 메인으로」).
        시세 목록에서 코스피200(기본)을 고르면 가운데 1줄에 이 카드, 다른 항목을 고르면 같은 칸에 차트 카드(그 머리의 「야간 추정」 단추로 돌아온다) — 한 칸에 하나만.
        처음에는 시간대로 고른다: 주간장 진행 중(09:00~15:30) · 막 끝난 주간(15:30~18:00, 야간 기다림) = 주간, 야간 진행 중(18:00~06:00) · 아침(06:00~09:00) · 주말 = 야간.
        사용자가 단추를 누르면 그 뒤로는 그대로 둔다. 두 쪽은 같은 모양의 값(`StockNight` · `StockDay`)을 같은 틀로 그리고, 기준선 이름만 다르다(야간 = 주간 종가 · 주간 = 전일 종가).
        머리 첫 줄(해·달 아이콘 · 제목 · 오른쪽 끝 바꾸기 단추(지금 쪽 이름 + ⇄)) — 진행 상태는 바꾸기 단추의 해·달 아이콘 색(진행 중 초록 숨쉬기 · 쉬면 회색, 2026-12-09 「진행 중 · 마감까지」 줄을 뺌)
        → 큰 값 · 등락(기준 대비 — 기준 스냅샷이 아직 없으면 「기준을 모으는 중」)
        → 시간대 흐름 선 차트(`SessionLineChart` — 기준 점선 · 변동 범위 1단계 위아래 점선)
        → 지표 한 줄(시가 · 고가 · 저가 · 기준 · 실현 변동성(구간 이름) · 갱신 시각)
        → 변동 범위 1~3단계(위 오름 색 · 아래 내림 색 — 「목표가」가 아니라 변동성으로 잰 범위, 기준이 없으면 줄째 숨김) → 출처 한 줄.
        값은 모두 키 없는 공개 API(하이퍼리퀴드)에서 받은 것만 — 가짜 값으로 빈칸을 채우지 않는다(사용자 2026-12-07). 주간 값 서버(`GET /api/stock/day`)는 화면 확정 뒤 — 그 전엔 주간 쪽이 「불러오지 못했어요」.
        `fill` 이면 받은 높이를 차트가 채운다(xl 에서 부르는 쪽이 높이를 고정).
        쪽마다 불러오는 중 · 오류(다시 시도)를 다룬다. 둘 다 값이 없으면(null — 출처가 꺼졌거나 값을 거름) 부르는 쪽이 카드를 그리지 않는다.
    -->
    <section class="gadget-card" :class="fill ? 'flex flex-col' : ''" :aria-labelledby="headingId" data-testid="stock-night">
        <div class="flex min-w-0 items-center gap-x-2 pt-3 md:pt-2">
            <i class="pi text-sm text-primary" :class="tab === 'DAY' ? 'pi-sun' : 'pi-moon'" aria-hidden="true" />
            <h2 :id="headingId" class="m-0 text-base font-bold" data-testid="stock-night-title">{{ t('stock.sessionTitle') }}</h2>
            <button
                type="button"
                class="ml-auto inline-flex shrink-0 cursor-pointer items-center gap-1 rounded-md bg-surface-100 px-2 py-1 text-xs font-bold text-color hover:bg-surface-200 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary max-md:px-3 max-md:py-2 dark:bg-surface-800 dark:hover:bg-surface-700"
                :aria-label="t('stock.sessionSwitch', { name: t(`stock.sessionTab.${other}`) })"
                :title="stateLabel ? `${stateLabel} · ${t('stock.sessionSwitch', { name: t(`stock.sessionTab.${other}`) })}` : t('stock.sessionSwitch', { name: t(`stock.sessionTab.${other}`) })"
                :aria-controls="panelId"
                data-testid="stock-session-toggle"
                @click="toggle"
            >
                <!-- 해·달 아이콘 색이 장 상태 — 진행 중이면 초록으로 숨쉬며 고리가 퍼지고(라이브 채팅 「● 실시간」과 같은 움직임), 쉬면 회색. 「진행 중 · 마감까지」 줄은 뺐다(사용자 2026-12-09) -->
                <span class="relative inline-grid size-3.5 place-items-center" :class="live ? 'text-green-600 dark:text-green-400' : 'text-muted-color'" aria-hidden="true" data-testid="stock-night-state">
                    <span v-if="live" class="session-ring absolute inset-0 rounded-full bg-current" />
                    <i class="pi relative text-[0.6875rem]" :class="[tab === 'DAY' ? 'pi-sun' : 'pi-moon', live ? 'session-breathe' : '']" />
                </span>
                {{ t(`stock.sessionTab.${tab}`) }}
                <span v-if="stateLabel" class="sr-only">({{ stateLabel }})</span>
                <i class="pi pi-arrow-right-arrow-left text-[0.625rem] text-muted-color" aria-hidden="true" />
            </button>
        </div>

        <div :id="panelId" :class="fill ? 'flex min-h-0 flex-1 flex-col' : ''" :data-testid="`stock-session-panel-${tab}`">
            <div v-if="curStatus === 'loading'" class="mt-3 flex flex-1 flex-col gap-3" role="status" :aria-label="t(isDay ? 'stock.dayLoading' : 'stock.nightLoading')">
                <div class="h-8 w-1/2 animate-pulse rounded bg-surface-100 dark:bg-surface-800" aria-hidden="true" />
                <div class="min-h-40 flex-1 animate-pulse rounded-lg bg-surface-100 dark:bg-surface-800" aria-hidden="true" />
            </div>
            <ErrorState
                v-else-if="curStatus === 'error'"
                :title="t(isDay ? 'stock.dayLoadFailed' : 'stock.nightLoadFailed')"
                :description="isDay ? dayError : errorMessage"
                retry
                @retry="retry"
            />
            <template v-else-if="cur">
                <div class="mt-2 flex flex-wrap items-end justify-between gap-x-6 gap-y-2">
                    <div class="flex flex-wrap items-baseline gap-x-2.5 gap-y-0.5">
                        <span class="text-[2rem] font-extrabold leading-none tabular-nums" data-testid="stock-night-value">{{ UtilStock.value(cur.value, 2) }}</span>
                        <template v-if="cur.dayClose !== null && cur.changePct !== null">
                            <span class="text-sm font-bold tabular-nums" :class="UtilStock.toneClass(cur.changePct)">{{ UtilStock.signed(cur.change, 2) }} ({{ UtilStock.pct(cur.changePct) }})</span>
                            <span class="text-xs text-muted-color">{{ t(isDay ? 'stock.dayVsClose' : 'stock.nightVsClose', { close: UtilStock.value(cur.dayClose, 2) }) }}</span>
                        </template>
                        <span v-else class="text-xs text-muted-color" data-testid="stock-night-no-base">{{ noBase }}</span>
                    </div>
                </div>

                <!-- md 이상: 왼쪽(차트 + 시가·고가 줄) | 오른쪽 변동 범위 세로 사다리(▲3…▲1 · 현재 · ▼1…▼3 — 사용자 2026-12-12 시안). 휴대폰은 아래 한 줄 그대로 -->
                <div class="mt-2 md:flex md:gap-4" :class="fill ? 'flex min-h-0 flex-1 flex-col md:flex-row' : ''">
                <div class="min-w-0 md:flex-1" :class="fill ? 'flex min-h-0 flex-1 flex-col' : ''">
                <div :class="fill ? 'flex min-h-0 flex-1 flex-col' : ''">
                    <div
                        v-if="cur.state === 'WAITING'"
                        class="flex flex-col items-center justify-center gap-1 rounded-lg border border-dashed border-(--line) px-4 text-center"
                        :class="fill ? 'flex-1' : ''"
                        :style="{ minHeight: `${height}px` }"
                        data-testid="stock-night-waiting"
                    >
                        <i class="pi pi-clock text-lg text-muted-color" aria-hidden="true" />
                        <p class="m-0 text-sm font-semibold">{{ t('stock.nightWaitingTitle', { from: time.clock(cur.from) }) }}</p>
                        <p class="m-0 text-xs text-muted-color">{{ t('stock.nightWaitingHint') }}</p>
                    </div>
                    <SessionLineChart v-else :key="tab" :class="fill ? 'min-h-0 flex-1' : ''" :points="cur.points" :levels="levels" :labels="labels" :format="format" :height="height" :fill="fill" />
                </div>

                <dl class="m-0 mt-2 grid grid-cols-3 gap-x-4 gap-y-1 text-xs sm:grid-cols-6" data-testid="stock-night-stats">
                    <div v-for="s in stats" :key="s.key" class="flex min-w-0 flex-col">
                        <dt class="text-muted-color">{{ s.label }}</dt>
                        <dd class="m-0 truncate font-bold tabular-nums" :class="s.tone">{{ s.value }}</dd>
                    </div>
                </dl>
                </div>

                <div
                    v-if="cur.ranges.length"
                    class="hidden w-[7.75rem] shrink-0 flex-col justify-between border-l border-hairline pl-3.5 text-[0.6875rem] leading-snug tabular-nums md:flex"
                    data-testid="stock-night-ranges-ladder"
                >
                    <p class="m-0 whitespace-nowrap font-semibold text-muted-color">{{ t('stock.nightRangeShort') }} <span class="font-normal">{{ t('stock.nightRangeBasis') }}</span></p>
                    <p v-for="r in rangesDesc" :key="`u${r.step}`" class="m-0 flex items-baseline justify-between price-up">
                        <span><span class="mr-0.5 align-[1.5px] text-[0.375rem]" aria-hidden="true">▲</span>{{ r.step }}</span><b class="font-semibold">{{ UtilStock.value(r.up, 2) }}</b>
                    </p>
                    <p class="m-0 flex items-baseline justify-between border-y border-dashed border-surface-300 text-color dark:border-surface-600">
                        <span>{{ t('stock.nightRangeNow') }}</span><b class="font-semibold">{{ UtilStock.value(cur.value, 2) }}</b>
                    </p>
                    <p v-for="r in cur.ranges" :key="`d${r.step}`" class="m-0 flex items-baseline justify-between price-down">
                        <span><span class="mr-0.5 align-[1.5px] text-[0.375rem]" aria-hidden="true">▼</span>{{ r.step }}</span><b class="font-semibold">{{ UtilStock.value(r.down, 2) }}</b>
                    </p>
                </div>
                </div>

                <div v-if="cur.ranges.length" class="mt-2 flex flex-wrap items-center gap-x-4 gap-y-1 border-t border-hairline pt-2 text-xs md:hidden" data-testid="stock-night-ranges">
                    <span class="font-semibold text-muted-color">{{ t('stock.nightRange') }}</span>
                    <span class="inline-flex flex-wrap gap-x-3 tabular-nums price-up">
                        <span v-for="r in cur.ranges" :key="`u${r.step}`">▲{{ r.step }} <b class="font-bold">{{ UtilStock.value(r.up, 2) }}</b></span>
                    </span>
                    <span class="inline-flex flex-wrap gap-x-3 tabular-nums price-down">
                        <span v-for="r in cur.ranges" :key="`d${r.step}`">▼{{ r.step }} <b class="font-bold">{{ UtilStock.value(r.down, 2) }}</b></span>
                    </span>
                </div>
                <!-- 출처 한 줄(사용자 2026-12-08 「설명글이 장황해, 1줄로」 — 좁으면 말줄임) + 오른쪽 끝 「채팅에 인용」(사용자 2026-12-09 「아래 우측」) -->
                <div class="mt-1 flex min-w-0 items-center gap-2">
                    <p class="m-0 min-w-0 flex-1 truncate text-[0.6875rem] text-muted-color">{{ t(isDay ? 'stock.daySource' : 'stock.nightSource') }}</p>
                    <StockChatQuoteButton small :label="t('stock.sessionTitle')" data-testid="stock-night-quote" @quote="emit('quote', isDay ? 'day' : 'night')" />
                </div>
            </template>
        </div>
    </section>
</template>

<script setup lang="ts">
import type { SessionLineFormat, SessionLineLabels, SessionLineLevel } from '#layers/chart/components/SessionLineChart.types';
import type { StockDay, StockNight } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';

type Session = 'DAY' | 'NIGHT';
type Status = 'loading' | 'ready' | 'error';

interface Props {
    night: StockNight | null;
    status: Status;
    errorMessage?: string;
    /** 주간 추정(「주간」 탭) — 서버가 아직 없으면 오류 */
    day?: StockDay | null;
    dayStatus?: Status;
    dayError?: string;
    /** 차트 높이(px) — `fill` 이면 최소 높이 */
    height?: number;
    /** 받은 높이를 차트가 채운다(부르는 쪽이 카드 높이를 고정할 때) */
    fill?: boolean;
}

const props = withDefaults(defineProps<Props>(), { errorMessage: '', day: null, dayStatus: 'loading', dayError: '', height: 170, fill: false });

const emit = defineEmits<{ retry: []; 'retry-day': []; quote: [ref: string] }>();

const { t } = useI18n();
const display = useDisplayTime();
const time = computed(() => display.value);
const headingId = useId();
const panelId = useId();

// ── 주간·야간 ──
/** 사용자가 바꾸기 단추를 눌렀다 — 그 뒤로는 시간대로 바꾸지 않는다 */
const userPicked = ref(false);
const tab = ref<Session>('NIGHT');
/** 시간대로 고른 쪽 — 진행 중인 쪽, 둘 다 쉬면 막 끝난 쪽(15:30~18:00 야간 기다림 = 주간 · 06:00~09:00 · 주말 = 야간) */
const autoTab = computed<Session>(() => UtilStock.autoSession(props.day, props.night));
watch(autoTab, (v) => {
    if (!userPicked.value) tab.value = v;
}, { immediate: true });

/** 바꾸기 단추 하나(사용자 2026-12-08 「버튼 2개 두지 말고 하나로」) — 지금 시간대를 보이고, 누르면 다른 쪽으로 */
const other = computed<Session>(() => (tab.value === 'DAY' ? 'NIGHT' : 'DAY'));
function toggle(): void {
    userPicked.value = true;
    tab.value = other.value;
}

const isDay = computed(() => tab.value === 'DAY');
/** 지금 탭의 값 · 상태 */
const cur = computed<StockNight | null>(() => (isDay.value ? props.day : props.night));
const curStatus = computed<Status>(() => (isDay.value ? props.dayStatus : props.status));
function retry(): void {
    if (isDay.value) emit('retry-day');
    else emit('retry');
}

// ── 카운트다운 — 주간 진행 중이면 마감까지, 아니면 다음 개장까지 ──
/** 지금 보이는 쪽이 진행 중인가 — 바꾸기 단추 아이콘이 초록으로 숨쉰다 */
const live = computed(() => cur.value?.state === 'LIVE');

const baseLabel = computed(() => t(isDay.value ? 'stock.dayCloseLine' : 'stock.nightCloseLine'));
const noBase = computed(() => t(isDay.value ? 'stock.dayNoBase' : 'stock.nightNoBase'));

/** 차트 기준선 — 기준(야간 = 주간 종가 · 주간 = 전일 종가, 점선) + 변동 범위 1단계 위아래(그보다 먼 단계는 아래 줄에만) */
/** 변동 범위 사다리 위쪽 — 큰 단계부터(▲3 · ▲2 · ▲1) */
const rangesDesc = computed(() => [...(cur.value?.ranges ?? [])].sort((a, b) => b.step - a.step));

const levels = computed<SessionLineLevel[]>(() => {
    const n = cur.value;
    if (!n) return [];
    const first = n.ranges.find((r) => r.step === 1);
    const out: SessionLineLevel[] = n.dayClose === null ? [] : [{ value: n.dayClose, label: baseLabel.value, tone: 'base' }];
    if (first) out.push({ value: first.up, label: '▲1', tone: 'up' }, { value: first.down, label: '▼1', tone: 'down' });
    return out;
});

const labels = computed<SessionLineLabels>(() => {
    const n = cur.value;
    return {
        summary: n
            ? t(isDay.value ? 'stock.daySummary' : 'stock.nightSummary', { from: time.value.clock(n.from), to: time.value.clock(n.updatedAt), value: UtilStock.value(n.value, 2), pct: n.changePct === null ? noBase.value : UtilStock.pct(n.changePct), high: UtilStock.value(n.high, 2), low: UtilStock.value(n.low, 2) })
            : '',
        tableCaption: `${t('stock.sessionTitle')} · ${t(`stock.sessionTab.${tab.value}`)}`,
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

/** 머리의 상태 글자 — 야간: 진행 중 · 지난밤 마감 · 다음 야간 기다림(15:30~18:00) / 주간: 진행 중 · 주간장 마감 */
const stateLabel = computed(() => {
    const n = cur.value;
    if (!n) return '';
    const tv = time.value;
    if (isDay.value) return n.state === 'LIVE' ? t('stock.dayLive', { from: tv.clock(n.from), to: tv.clock(n.to) }) : t('stock.dayClosed', { to: tv.clock(n.to) });
    if (n.state === 'LIVE') return t('stock.nightLive', { from: tv.clock(n.from), to: tv.clock(n.to) });
    if (n.state === 'WAITING') return t('stock.nightWaiting', { from: tv.clock(n.from) });
    return t('stock.nightClosed', { to: tv.clock(n.to) });
});

const stats = computed(() => {
    const n = cur.value;
    if (!n) return [];
    // 기다리는 동안(WAITING)은 야간 시가·고가·저가가 아직 없다 — 서버가 지금 값을 채워 주지만 「—」로 둔다
    const waiting = n.state === 'WAITING';
    return [
        { key: 'open', label: t('stock.chartOpen'), value: waiting ? UtilStock.NO_CHANGE : UtilStock.value(n.open, 2), tone: '' },
        { key: 'high', label: t('stock.chartHigh'), value: waiting ? UtilStock.NO_CHANGE : UtilStock.value(n.high, 2), tone: waiting ? '' : 'price-up' },
        { key: 'low', label: t('stock.chartLow'), value: waiting ? UtilStock.NO_CHANGE : UtilStock.value(n.low, 2), tone: waiting ? '' : 'price-down' },
        { key: 'close', label: baseLabel.value, value: n.dayClose === null ? UtilStock.NO_CHANGE : UtilStock.value(n.dayClose, 2), tone: '' },
        { key: 'vol', label: t('stock.nightRealizedVol'), value: n.realizedVol === null ? UtilStock.NO_CHANGE : `${n.realizedVol.toFixed(1)} · ${volBand(n.realizedVol)}`, tone: '' },
        { key: 'at', label: t('stock.nightUpdated'), value: time.value.clock(n.updatedAt), tone: '' },
    ];
});
</script>

<style scoped>
/* 장 진행 중 — 아이콘은 커졌다 작아지고, 뒤 고리는 커지며 사라진다(StockLiveChatCard 의 실시간 점과 같은 박자) */
.session-breathe {
    animation: session-breathe 1.6s ease-in-out infinite;
}
.session-ring {
    animation: session-ring 1.6s ease-out infinite;
}
@keyframes session-breathe {
    0%,
    100% {
        transform: scale(0.85);
    }
    50% {
        transform: scale(1.15);
    }
}
@keyframes session-ring {
    0% {
        transform: scale(0.6);
        opacity: 0.45;
    }
    100% {
        transform: scale(1.9);
        opacity: 0;
    }
}
@media (prefers-reduced-motion: reduce) {
    .session-breathe,
    .session-ring {
        animation: none;
    }
    .session-ring {
        opacity: 0;
    }
}
</style>
