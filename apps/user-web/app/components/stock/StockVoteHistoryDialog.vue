<template>
    <!--
        지난 투표 결과 창(stock-page-contract, 사용자 2026-12-07 「일별로 지난 투표 결과를 월별 주별로」) — 머리 아래 [일별 · 주별 · 월별] 단추, 최근 순 목록, 끝에 [더 보기](`nextBefore`).
        일별 줄 = 날짜 · 참여 수 · 판정 칩 / 오른다 · 내린다 비율 막대(빨강 · 파랑, 늘 글자와 함께) / 실제 코스피200 등락 · (회원) 내 선택과 맞힘.
        주별 · 월별 줄 = 기간 · 투표한 날 · 참여한 사람 / 다수 적중 날(판정된 날 중) · 실제 오른 날 · 내린 날 · (회원) 내 적중. 주는 월~일(주말에 만든 투표도 그 주에 든다).
        열 때마다 고른 단위를 처음부터 다시 받는다(다른 단위는 처음 고를 때 받는다). 불러오는 중 · 오류(다시 시도) · 빈 목록을 다룬다.
    -->
    <Dialog
        :visible="visible"
        modal
        :header="t('stock.voteHistoryDialogTitle')"
        :style="{ width: 'min(34rem, calc(100vw - 2rem))' }"
        :draggable="false"
        :dismissable-mask="true"
        data-testid="stock-vote-history-dialog"
        @update:visible="emit('update:visible', $event)"
    >
        <div class="flex gap-1" role="group" :aria-label="t('stock.voteHistoryUnits')">
            <button
                v-for="u in UNITS"
                :key="u"
                type="button"
                class="inline-flex min-h-8 cursor-pointer items-center rounded-full px-3 text-[0.8125rem] font-semibold leading-none focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                :class="u === unit ? 'bg-surface-800 text-surface-0 dark:bg-surface-100 dark:text-surface-900' : 'bg-surface-100 text-muted-color hover:text-color dark:bg-surface-800'"
                :aria-pressed="u === unit"
                :data-testid="`stock-vote-history-unit-${u}`"
                @click="pick(u)"
            >
                {{ t(`stock.voteHistoryUnit.${u}`) }}
            </button>
        </div>
        <p class="m-0 mt-2 text-xs leading-relaxed text-muted-color">{{ unit === 'DAY' ? t('stock.voteHistoryDayNote') : t('stock.voteHistoryPeriodNote') }}</p>

        <div class="mt-2 min-h-48">
            <div v-if="page.status === 'loading'" role="status" :aria-label="t('stock.voteHistoryLoading')">
                <div v-for="n in 4" :key="n" class="border-t border-hairline py-3 first:border-t-0" aria-hidden="true">
                    <div class="h-3.5 w-1/3 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                    <div class="mt-2 h-2 animate-pulse rounded-full bg-surface-100 dark:bg-surface-800" />
                </div>
            </div>
            <ErrorState v-else-if="page.status === 'error'" :title="t('stock.voteHistoryLoadFailed')" :description="page.error" retry @retry="reload" />
            <EmptyState v-else-if="page.days.length === 0 && page.periods.length === 0" :title="t('stock.voteHistoryEmpty')" icon="pi pi-calendar" />

            <!-- 일별 -->
            <ol v-else-if="unit === 'DAY'" class="m-0 list-none p-0" data-testid="stock-vote-history-days">
                <li v-for="day in page.days" :key="day.date" class="border-t border-hairline py-3 first:border-t-0">
                    <div class="flex min-w-0 items-center gap-2">
                        <span class="text-sm font-semibold tabular-nums">{{ UtilStock.fullDate(day.date) }}</span>
                        <span class="text-xs tabular-nums text-muted-color">{{ t('stock.voteHistoryPeople', { n: (day.upCount + day.downCount).toLocaleString('en-US') }) }}</span>
                        <span class="flex-1" />
                        <StockVoteOutcomeBadge :day="day" />
                    </div>
                    <template v-if="day.upPct !== null">
                        <div class="mt-1.5 flex justify-between text-xs font-bold tabular-nums">
                            <span class="price-up">{{ t('stock.voteUp') }} {{ day.upPct }}%</span>
                            <span class="price-down">{{ t('stock.voteDown') }} {{ 100 - day.upPct }}%</span>
                        </div>
                        <div class="mt-1 flex h-1.5 overflow-hidden rounded-full" role="img" :aria-label="t('stock.voteRatio', { up: `${day.upPct}%`, down: `${100 - day.upPct}%` })">
                            <span class="h-full" :style="{ width: `${day.upPct}%`, background: 'var(--price-up)' }" />
                            <span class="h-full flex-1" :style="{ background: 'var(--price-down)' }" />
                        </div>
                    </template>
                    <div class="mt-1.5 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs">
                        <span class="tabular-nums">
                            <span class="text-muted-color">{{ t('stock.voteHistoryActual') }}</span>
                            <span class="ml-1 font-semibold" :class="UtilStock.toneClass(day.actualChangePct)">{{ UtilStock.pct(day.actualChangePct) }}</span>
                        </span>
                        <span v-if="member && day.myChoice" class="tabular-nums" data-testid="stock-vote-history-mine">
                            <span class="text-muted-color">{{ t('stock.voteMine') }}</span>
                            <span class="ml-1 font-semibold" :class="day.myChoice === 'UP' ? 'price-up' : 'price-down'">{{ day.myChoice === 'UP' ? t('stock.voteUp') : t('stock.voteDown') }}</span>
                            <span v-if="day.myHit !== null" class="ml-1" :class="day.myHit ? 'font-semibold text-primary' : 'text-muted-color'">· {{ day.myHit ? t('stock.voteHistoryMyHit') : t('stock.voteHistoryMyMiss') }}</span>
                        </span>
                    </div>
                </li>
            </ol>

            <!-- 주별 · 월별 -->
            <ol v-else class="m-0 list-none p-0" data-testid="stock-vote-history-periods">
                <li v-for="row in page.periods" :key="row.from" class="border-t border-hairline py-3 first:border-t-0">
                    <div class="flex min-w-0 flex-wrap items-baseline gap-x-2 gap-y-0.5">
                        <span class="text-sm font-semibold tabular-nums">{{ periodLabel(row) }}</span>
                        <span class="text-xs tabular-nums text-muted-color">{{ t('stock.voteHistoryVoted', { days: row.votedDays, n: row.participants.toLocaleString('en-US') }) }}</span>
                    </div>
                    <div class="mt-1.5 flex min-w-0 items-center gap-2">
                        <div
                            class="h-1.5 min-w-0 flex-1 overflow-hidden rounded-full bg-surface-100 dark:bg-surface-800"
                            role="img"
                            :aria-label="row.judgedDays > 0 ? t('stock.voteHistoryHitRate', { hits: row.majorityHitDays, days: row.judgedDays }) : t('stock.voteHistoryJudgedNone')"
                        >
                            <span class="block h-full rounded-full bg-primary" :style="{ width: `${hitRate(row)}%` }" />
                        </div>
                        <span class="shrink-0 text-xs font-semibold tabular-nums" :class="row.judgedDays > 0 ? 'text-primary' : 'text-muted-color'">
                            {{ row.judgedDays > 0 ? t('stock.voteHistoryHitRate', { hits: row.majorityHitDays, days: row.judgedDays }) : t('stock.voteHistoryJudgedNone') }}
                        </span>
                    </div>
                    <div class="mt-1.5 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs tabular-nums">
                        <span>
                            <span class="text-muted-color">{{ t('stock.voteHistoryActual') }}</span>
                            <span class="price-up ml-1 font-semibold">{{ t('stock.voteHistoryUpDays', { n: row.upDays }) }}</span>
                            <span class="text-muted-color"> · </span>
                            <span class="price-down font-semibold">{{ t('stock.voteHistoryDownDays', { n: row.downDays }) }}</span>
                        </span>
                        <span v-if="member && row.myVotes" data-testid="stock-vote-history-mine">
                            <span class="text-muted-color">{{ t('stock.voteHistoryMyRecord') }}</span>
                            <span class="ml-1 font-semibold">{{ row.myHits ?? 0 }}/{{ row.myVotes }}</span>
                        </span>
                    </div>
                </li>
            </ol>

            <div v-if="page.status === 'ready' && page.nextBefore" class="mt-2 flex justify-center">
                <Button :label="t('stock.voteHistoryMore')" severity="secondary" variant="outlined" size="small" :loading="page.loadingMore" data-testid="stock-vote-history-more" @click="more" />
            </div>
            <p v-if="page.moreError" class="m-0 mt-2 text-center text-xs text-red-600 dark:text-red-400" role="alert">{{ page.moreError }}</p>
        </div>
    </Dialog>
</template>

<script setup lang="ts">
import type { StockVoteHistoryDay, StockVoteHistoryPeriod, StockVoteHistoryUnit } from '~/composables/stock/api/useStockApi.types';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilStock from '~/utils/util-stock';

interface Props {
    visible: boolean;
    /** 로그인 회원 — 내 선택 · 내 적중을 보인다 */
    member?: boolean;
}

const props = withDefaults(defineProps<Props>(), { member: false });

const emit = defineEmits<{ 'update:visible': [value: boolean] }>();

interface UnitPage {
    status: 'idle' | 'loading' | 'ready' | 'error';
    error: string;
    days: StockVoteHistoryDay[];
    periods: StockVoteHistoryPeriod[];
    nextBefore: string | null;
    loadingMore: boolean;
    moreError: string;
}

const UNITS: readonly StockVoteHistoryUnit[] = ['DAY', 'WEEK', 'MONTH'];

const { t, locale } = useI18n();
const api = useStockApi();

const unit = ref<StockVoteHistoryUnit>('DAY');
function emptyPage(): UnitPage {
    return { status: 'idle', error: '', days: [], periods: [], nextBefore: null, loadingMore: false, moreError: '' };
}
const pages = reactive<Record<StockVoteHistoryUnit, UnitPage>>({ DAY: emptyPage(), WEEK: emptyPage(), MONTH: emptyPage() });
const page = computed(() => pages[unit.value]);

let controller: AbortController | null = null;

async function fetchPage(u: StockVoteHistoryUnit, before: string | null, signal: AbortSignal): Promise<{ days: StockVoteHistoryDay[]; periods: StockVoteHistoryPeriod[]; nextBefore: string | null }> {
    if (u === 'DAY') {
        const res = await api.voteHistoryDays(before, UtilStock.VOTE_HISTORY_DAY_PAGE, signal);
        return { days: res.items, periods: [], nextBefore: res.nextBefore };
    }
    const res = await api.voteHistoryPeriods(u, before, UtilStock.VOTE_HISTORY_PERIOD_PAGE, signal);
    return { days: [], periods: res.items, nextBefore: res.nextBefore };
}

async function load(u: StockVoteHistoryUnit): Promise<void> {
    controller?.abort();
    controller = new AbortController();
    const signal = controller.signal;
    pages[u] = { ...emptyPage(), status: 'loading' };
    try {
        const res = await fetchPage(u, null, signal);
        pages[u] = { ...emptyPage(), status: 'ready', ...res };
    } catch (e) {
        if (signal.aborted) return;
        pages[u] = { ...emptyPage(), status: 'error', error: UtilBoardMessages.of(t, e) };
    }
}

async function more(): Promise<void> {
    const u = unit.value;
    const p = pages[u];
    if (!p.nextBefore || p.loadingMore) return;
    p.loadingMore = true;
    p.moreError = '';
    try {
        const res = await fetchPage(u, p.nextBefore, new AbortController().signal);
        p.days.push(...res.days);
        p.periods.push(...res.periods);
        p.nextBefore = res.nextBefore;
    } catch (e) {
        p.moreError = UtilBoardMessages.of(t, e);
    } finally {
        p.loadingMore = false;
    }
}

function pick(u: StockVoteHistoryUnit): void {
    unit.value = u;
    if (pages[u].status === 'idle') void load(u);
}

function reload(): void {
    void load(unit.value);
}

/** 열 때마다 처음부터 — 다른 단위는 처음 고를 때 받는다 */
watch(
    () => props.visible,
    (open) => {
        if (!open) {
            controller?.abort();
            return;
        }
        for (const u of UNITS) pages[u] = emptyPage();
        void load(unit.value);
    },
    { immediate: true },
);
onBeforeUnmount(() => controller?.abort());

/** 주 = 「2026.12.07 ~ 12.13」, 달 = 「2026년 12월」 */
function periodLabel(row: StockVoteHistoryPeriod): string {
    if (unit.value === 'WEEK') return t('stock.voteHistoryWeekRange', { from: UtilStock.fullDate(row.from), to: UtilStock.monthDay(row.to) });
    const [y = '', m = ''] = row.from.split('-');
    return new Intl.DateTimeFormat(locale.value, { year: 'numeric', month: 'long', timeZone: 'UTC' }).format(new Date(Date.UTC(Number(y), Number(m) - 1, 1)));
}

function hitRate(row: StockVoteHistoryPeriod): number {
    return row.judgedDays > 0 ? Math.round((row.majorityHitDays / row.judgedDays) * 100) : 0;
}
</script>
