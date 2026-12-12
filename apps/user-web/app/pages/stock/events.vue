<template>
    <!--
        경제 일정 전체 `/stock/events`(stock-page-contract — 사용자 2026-12-08 「전체 일정은 별도 페이지에서 타임라인으로」, 주식 페이지 일정 카드의 「전체 일정 ›」).
        배치: 공시 소식 화면과 같은 틀(보통 본문 폭 + 사이트 사이드 메뉴 — 셸이 그린다).
        머리: 「‹ 주식 · 경제 일정」 → 달 넘기기(‹ 2026년 12월 › · 「이번 달」) → 나라 거르기(전체 · 한국 · 미국 · 유럽 · 일본) + 「중요만」.
        상태는 주소에 둔다 — `?m=YYYY-MM`(없으면 이번 달) · `?c=KR` · `?high=1`(뒤로 가기 기록을 쌓지 않는다).
        타임라인: 날짜마다 세로선 위 점 + 그날 일정 줄(시각 · 나라 · 제목 · 중요도 칩). 지난 날은 흐리게, 오늘은 주 색상 점·글자로 강조하고 일정이 없어도 「오늘」 자리를 둔다.
        시각은 표시 시간대(`useDisplayTime().clock`), 날짜 묶음은 서비스 날짜(한국 달력 — 서버 `date`). 시각 없는 줄은 휴장이면 「종일」, 그 밖은 「미정」.
        서버: `GET /api/stock/events?from&to`(그 달 1일 ~ 말일).
    -->
    <div data-testid="stock-events-page">
        <section class="gadget-card min-w-0" :aria-labelledby="headingId">
            <div class="gadget-head flex min-w-0 items-center gap-1.5 pt-1">
                <NuxtLink
                    :to="UtilStock.PATH"
                    class="inline-flex shrink-0 items-center gap-1 rounded text-[0.8125rem] text-muted-color hover:text-color focus-visible:outline-2 focus-visible:outline-primary"
                    data-testid="stock-events-back"
                >
                    <i class="pi pi-angle-left text-xs" aria-hidden="true" />{{ t('stock.disclosuresBack') }}
                </NuxtLink>
                <span class="text-muted-color" aria-hidden="true">·</span>
                <i class="pi pi-calendar text-sm text-primary" aria-hidden="true" />
                <h1 :id="headingId" class="m-0 truncate text-lg font-bold">{{ t('stock.eventsTitle') }}</h1>
                <!-- 즐겨찾기 ☆ — 이 주소를 가리키는 공개 메뉴 링크 항목(PATH)이 있을 때만(게시판 제목 옆과 같은 ☆, board-favorites-contract) -->
                <PageLinkFavoriteStar />
            </div>
            <p class="m-0 mt-1 text-[0.8125rem] leading-relaxed text-muted-color">{{ t('stock.eventsPageLead') }}</p>

            <!-- 달 넘기기 -->
            <div class="mt-3 flex items-center gap-1.5" data-testid="stock-events-month">
                <NuxtLink :to="linkTo({ m: shift(-1) })" replace class="grid size-8 place-items-center rounded-full border border-hairline hover:bg-surface-100 focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800" :aria-label="t('stock.eventsPrevMonth')" data-testid="stock-events-prev">
                    <i class="pi pi-angle-left text-sm" aria-hidden="true" />
                </NuxtLink>
                <h2 class="m-0 min-w-[7.5rem] text-center text-base font-bold tabular-nums" aria-live="polite">{{ monthLabel }}</h2>
                <NuxtLink :to="linkTo({ m: shift(1) })" replace class="grid size-8 place-items-center rounded-full border border-hairline hover:bg-surface-100 focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800" :aria-label="t('stock.eventsNextMonth')" data-testid="stock-events-next">
                    <i class="pi pi-angle-right text-sm" aria-hidden="true" />
                </NuxtLink>
                <NuxtLink v-if="month !== thisMonth" :to="linkTo({ m: null })" replace class="ml-1 inline-flex h-8 items-center rounded-full border border-hairline px-3 text-[0.8125rem] hover:bg-surface-100 focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800" data-testid="stock-events-this-month">
                    {{ t('stock.eventsThisMonth') }}
                </NuxtLink>
            </div>

            <!-- 나라 · 중요만 -->
            <div class="mt-3 flex items-center gap-1.5">
                <nav class="flex min-w-0 flex-1 gap-1.5 overflow-x-auto pb-1 [scrollbar-width:none]" :aria-label="t('stock.eventsCountriesLabel')" data-testid="stock-events-countries">
                    <NuxtLink
                        v-for="c in countryOptions"
                        :key="c.value ?? 'ALL'"
                        :to="linkTo({ c: c.value })"
                        replace
                        class="inline-flex h-8 shrink-0 items-center rounded-full border px-3 text-[0.8125rem] focus-visible:outline-2 focus-visible:outline-primary"
                        :class="country === c.value ? 'border-(--p-text-color) bg-(--p-text-color) font-semibold text-(--p-content-background)' : 'border-hairline hover:bg-surface-100 dark:hover:bg-surface-800'"
                        :aria-current="country === c.value ? 'page' : undefined"
                        :data-testid="`stock-events-country-${c.value ?? 'ALL'}`"
                    >
                        {{ c.label }}
                    </NuxtLink>
                </nav>
                <NuxtLink
                    :to="linkTo({ high: highOnly ? null : '1' })"
                    replace
                    class="inline-flex h-8 shrink-0 items-center gap-1 rounded-full border px-3 text-[0.8125rem] focus-visible:outline-2 focus-visible:outline-primary"
                    :class="highOnly ? 'border-red-300 bg-red-50 font-semibold text-red-800 dark:border-red-800 dark:bg-red-950 dark:text-red-200' : 'border-hairline hover:bg-surface-100 dark:hover:bg-surface-800'"
                    :aria-pressed="highOnly"
                    data-testid="stock-events-high"
                >
                    <i :class="highOnly ? 'pi pi-check-square' : 'pi pi-stop'" class="text-xs" aria-hidden="true" />{{ t('stock.eventsHighOnly') }}
                </NuxtLink>
            </div>

            <div v-if="status === 'loading'" class="mt-4" role="status" :aria-label="t('stock.eventsLoading')">
                <div v-for="n in 6" :key="n" class="flex gap-4 py-2.5" aria-hidden="true">
                    <div class="h-4 w-14 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                    <div class="h-4 flex-1 animate-pulse rounded bg-surface-100 dark:bg-surface-800" :class="n % 2 ? 'max-w-md' : 'max-w-xs'" />
                </div>
            </div>
            <ErrorState v-else-if="status === 'error'" :title="t('stock.eventsLoadFailed')" :description="errorMessage" retry @retry="load" />
            <EmptyState v-else-if="days.length === 0" :title="t('stock.eventsMonthEmpty')" icon="pi pi-calendar" />
            <ol v-else class="relative m-0 mt-4 list-none p-0 pl-24" data-testid="stock-events-timeline">
                <!-- 세로선 -->
                <span class="absolute bottom-2 left-[5rem] top-2 w-px bg-surface-300 dark:bg-surface-600" aria-hidden="true" />
                <li
                    v-for="d in days"
                    :key="d.date"
                    class="relative pb-4 last:pb-0"
                    :class="d.past ? 'opacity-55' : ''"
                    :aria-current="d.today ? 'date' : undefined"
                    data-testid="stock-events-day"
                    :data-today="d.today || undefined"
                >
                    <span class="absolute -left-24 top-0.5 w-[4.25rem] whitespace-nowrap text-right text-[0.8125rem] font-semibold tabular-nums" :class="d.today ? 'text-primary' : ''">{{ d.label }}</span>
                    <span
                        class="absolute top-1 rounded-full"
                        :class="d.today ? '-left-[1.4375rem] size-3.5 bg-primary' : '-left-[1.3125rem] size-2.5 border border-surface-400 bg-[var(--p-content-background)] dark:border-surface-500'"
                        aria-hidden="true"
                    />
                    <p v-if="d.items.length === 0" class="m-0 inline-flex rounded bg-primary/10 px-2 py-1 text-xs font-semibold text-primary">{{ t('stock.eventsTodayNone') }}</p>
                    <ul v-else class="m-0 flex list-none flex-col gap-1.5 p-0" :class="d.today ? '-mx-2 rounded-lg bg-primary/5 px-2 py-1.5' : ''">
                        <li v-for="e in d.items" :key="e.id" class="flex min-w-0 items-center gap-2 text-sm leading-5" data-testid="stock-events-item">
                            <span class="w-11 shrink-0 tabular-nums text-muted-color">{{ when(e) }}</span>
                            <span class="w-6 shrink-0 text-[0.6875rem] font-semibold text-muted-color" :title="t(`stock.eventCountry.${e.country}`)">{{ e.country }}</span>
                            <span class="min-w-0 flex-1 truncate" :class="e.importance === 'HIGH' ? 'font-semibold' : ''">{{ e.title }}</span>
                            <span class="inline-flex shrink-0 items-center rounded px-1.5 py-0.5 text-[0.6875rem] font-semibold leading-none" :class="UtilStock.EVENT_CHIP[e.importance]">
                                {{ t(`stock.importance.${e.importance}`) }}
                            </span>
                        </li>
                    </ul>
                </li>
            </ol>

            <p class="m-0 mt-4 border-t border-hairline pt-2.5 text-[0.6875rem] leading-relaxed text-muted-color">{{ t('stock.eventsSource') }}</p>
        </section>
    </div>
</template>

<script setup lang="ts">
import type { LocationQueryRaw } from 'vue-router';
import UtilTime from '#layers/display-time/utils/util-time';
import type { StockEvent } from '~/composables/stock/api/useStockApi.types';
import { ApiError } from '~/composables/common/useApiClient';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilStock from '~/utils/util-stock';

type Country = (typeof UtilStock.EVENT_COUNTRIES)[number];

const { t, locale } = useI18n();
const route = useRoute();
const api = useStockApi();
const displayTime = useDisplayTime();
const headingId = useId();

const today = UtilTime.serviceDayOf(Date.now()) ?? '';
const thisMonth = today.slice(0, 7);

function one(key: string): string | undefined {
    const raw = route.query[key];
    const v = Array.isArray(raw) ? raw[0] : raw;
    return typeof v === 'string' ? v : undefined;
}
/** `?m=YYYY-MM` — 모양이 틀리면 이번 달 */
const month = computed(() => {
    const v = one('m');
    return v && /^\d{4}-(0[1-9]|1[0-2])$/.test(v) ? v : thisMonth;
});
const country = computed<Country | null>(() => {
    const v = one('c');
    return (UtilStock.EVENT_COUNTRIES as readonly string[]).includes(v ?? '') ? (v as Country) : null;
});
const highOnly = computed(() => one('high') === '1');

const countryOptions = computed(() => [{ value: null, label: t('stock.eventsCountryAll') }, ...UtilStock.EVENT_COUNTRIES.map((c) => ({ value: c, label: t(`stock.eventCountry.${c}`) }))]);

/** 지금 주소에서 일부만 바꾼 주소(null 이면 뺀다) */
function linkTo(patch: { m?: string | null; c?: string | null; high?: string | null }): { path: string; query: LocationQueryRaw } {
    const q: Record<string, string> = {};
    const m = 'm' in patch ? patch.m : month.value === thisMonth ? null : month.value;
    const c = 'c' in patch ? patch.c : country.value;
    const high = 'high' in patch ? patch.high : highOnly.value ? '1' : null;
    if (m && m !== thisMonth) q.m = m;
    if (c) q.c = c;
    if (high) q.high = high;
    return { path: UtilStock.EVENTS_PATH, query: q };
}
/** 이번 달에서 `n` 달 옮긴 `YYYY-MM` */
function shift(n: number): string {
    const [y, m] = month.value.split('-').map(Number) as [number, number];
    const d = new Date(Date.UTC(y, m - 1 + n, 1));
    return d.toISOString().slice(0, 7);
}
const monthLabel = computed(() => {
    const [y, m] = month.value.split('-').map(Number) as [number, number];
    return new Intl.DateTimeFormat(locale.value, { year: 'numeric', month: 'long', timeZone: 'UTC' }).format(new Date(Date.UTC(y, m - 1, 15)));
});

const events = ref<StockEvent[]>([]);
const status = ref<'loading' | 'ready' | 'error'>('loading');
const errorMessage = ref('');
let controller: AbortController | null = null;

async function load(): Promise<void> {
    controller?.abort();
    const own = new AbortController();
    controller = own;
    status.value = 'loading';
    const [y, m] = month.value.split('-').map(Number) as [number, number];
    const from = `${month.value}-01`;
    const to = new Date(Date.UTC(y, m, 0)).toISOString().slice(0, 10);
    try {
        events.value = (await api.events({ from, to }, own.signal)).items;
        status.value = 'ready';
    } catch (e) {
        if (e instanceof ApiError && e.code === 'ABORTED') return;
        errorMessage.value = UtilBoardMessages.of(t, e);
        status.value = 'error';
    }
}
watch(month, load, { immediate: true });
onBeforeUnmount(() => controller?.abort());

interface Day {
    date: string;
    label: string;
    today: boolean;
    past: boolean;
    items: StockEvent[];
}
/** 날짜(서비스 날짜)로 묶은 일정 — 거르기를 적용하고, 이번 달이면 일정이 없어도 오늘 자리를 둔다 */
const days = computed<Day[]>(() => {
    const weekday = new Intl.DateTimeFormat(locale.value, { weekday: 'short', timeZone: 'UTC' });
    const list = events.value.filter((e) => (!country.value || e.country === country.value) && (!highOnly.value || e.importance === 'HIGH'));
    const map = new Map<string, StockEvent[]>();
    for (const e of list) map.set(e.date, [...(map.get(e.date) ?? []), e]);
    if (month.value === thisMonth && today && !map.has(today) && list.length > 0) map.set(today, []);
    return [...map.entries()]
        .sort(([a], [b]) => a.localeCompare(b))
        .map(([date, items]) => {
            const [y, m, d] = date.split('-').map(Number) as [number, number, number];
            return { date, label: `${m}.${d} (${weekday.format(new Date(Date.UTC(y, m - 1, d, 12)))})`, today: date === today, past: today !== '' && date < today, items };
        });
});

function when(e: StockEvent): string {
    if (e.at) return displayTime.value.clock(e.at);
    return e.importance === 'HOLIDAY' ? t('stock.eventsAllDay') : t('stock.eventsTimeTbd');
}

useSeoMeta({
    title: () => t('stock.eventsTitle'),
    description: () => t('stock.eventsPageLead'),
});
</script>
