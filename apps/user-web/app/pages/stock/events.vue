<template>
    <!--
        경제 일정 전체 `/stock/events`(stock-page-contract — 사용자 2026-12-08 「전체 일정은 별도 페이지에서 타임라인으로」, 주식 페이지 일정 카드의 「전체 일정 ›」).
        모양은 연구소 대회·일정(`/lab/schedule`)과 같은 틀(사용자 2026-12-17 「경제 일정 ui 디자인을 /lab/schedule 페이지랑 동일하게, 원래 있던 기능은 유지」):
        머리 = 게시판 머리와 같은 `PageTitleHead`(제목 표시색 `UtilStock.EVENTS_COLOR` + 옆 ☆ 는 스스로 · 소개 한 줄 · 굵은 밑줄), 그 위에 작은 「‹ 주식」 돌아가기, 오른쪽(휴대폰은 소개 아래)에 달 넘기기(‹ 2026년 12월 › · 「이번 달」).
        → 거르기 알약(전체 · 한국 · 미국 · 유럽 · 일본 · 「중요만」 — 작은 테두리 알약, 고른 것은 회색 바탕 굵게)
        → 날짜마다 작은 회색 굵은 머리(「12.16 (화)」, 오늘은 주 색상 + 「오늘」 칩) 아래 둥근 카드 한 장 안에 그날 일정 줄, 줄 사이 구분선.
          줄: [왼쪽 고정 칸 — 시각(굵게) 위 · 나라 코드 아래] 제목(굵게) / 나라 이름 …… 중요도 칩(높음 빨강 · 보통 주 색상 · 휴장 회색).
          지난 날은 흐리게, 오늘 카드는 옅은 주 색상 바탕이고 일정이 없어도 「오늘 · 일정 없음」 자리를 둔다.
        맨 아래 점선 상자 = 출처 안내.
        상태는 주소에 둔다 — `?m=YYYY-MM`(없으면 이번 달) · `?c=KR` · `?high=1`(뒤로 가기 기록을 쌓지 않는다).
        시각은 표시 시간대(`useDisplayTime().clock`), 날짜 묶음은 서비스 날짜(한국 달력 — 서버 `date`). 시각 없는 줄은 휴장이면 「종일」, 그 밖은 「미정」.
        서버: `GET /api/stock/events?from&to`(그 달 1일 ~ 말일).
    -->
    <div class="gadget-card" data-headless data-testid="stock-events-page">
        <NuxtLink
            :to="UtilStock.PATH"
            class="mb-1.5 inline-flex items-center gap-1 rounded text-xs text-muted-color hover:text-color focus-visible:outline-2 focus-visible:outline-primary"
            data-testid="stock-events-back"
        >
            <i class="pi pi-angle-left text-[0.625rem]" aria-hidden="true" />{{ t('stock.disclosuresBack') }}
        </NuxtLink>
        <PageTitleHead :title="t('stock.eventsTitle')" :description="t('stock.eventsPageLead')" :title-style="UtilBoard.textStyle(UtilStock.EVENTS_COLOR)" divider title-testid="stock-events-title">
            <!-- 달 넘기기 -->
            <template #actions>
                <div class="flex items-center gap-1" data-testid="stock-events-month">
                    <NuxtLink :to="linkTo({ m: shift(-1) })" replace class="grid size-7 place-items-center rounded-full border border-hairline hover:bg-surface-100 focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800" :aria-label="t('stock.eventsPrevMonth')" data-testid="stock-events-prev">
                        <i class="pi pi-angle-left text-xs" aria-hidden="true" />
                    </NuxtLink>
                    <h2 class="m-0 min-w-[6.5rem] text-center text-sm font-bold tabular-nums" aria-live="polite">{{ monthLabel }}</h2>
                    <NuxtLink :to="linkTo({ m: shift(1) })" replace class="grid size-7 place-items-center rounded-full border border-hairline hover:bg-surface-100 focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800" :aria-label="t('stock.eventsNextMonth')" data-testid="stock-events-next">
                        <i class="pi pi-angle-right text-xs" aria-hidden="true" />
                    </NuxtLink>
                    <NuxtLink v-if="month !== thisMonth" :to="linkTo({ m: null })" replace class="ml-1 inline-flex h-7 items-center whitespace-nowrap rounded-full border border-hairline px-2.5 text-xs hover:bg-surface-100 focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800" data-testid="stock-events-this-month">
                        {{ t('stock.eventsThisMonth') }}
                    </NuxtLink>
                </div>
            </template>
        </PageTitleHead>

        <!-- 나라 · 중요만 알약 -->
        <div class="mt-3 flex items-center gap-1.5">
            <nav class="flex min-w-0 flex-1 gap-1.5 overflow-x-auto pb-0.5 [scrollbar-width:none]" :aria-label="t('stock.eventsCountriesLabel')" data-testid="stock-events-countries">
                <NuxtLink
                    v-for="c in countryOptions"
                    :key="c.value ?? 'ALL'"
                    :to="linkTo({ c: c.value })"
                    replace
                    class="inline-flex h-7 shrink-0 items-center whitespace-nowrap rounded-full border border-hairline px-2.5 text-xs focus-visible:outline-2 focus-visible:outline-primary"
                    :class="country === c.value ? PILL_ON : PILL_OFF"
                    :aria-current="country === c.value ? 'page' : undefined"
                    :data-testid="`stock-events-country-${c.value ?? 'ALL'}`"
                >
                    {{ c.label }}
                </NuxtLink>
            </nav>
            <NuxtLink
                :to="linkTo({ high: highOnly ? null : '1' })"
                replace
                class="inline-flex h-7 shrink-0 items-center gap-1 whitespace-nowrap rounded-full border border-hairline px-2.5 text-xs focus-visible:outline-2 focus-visible:outline-primary"
                :class="highOnly ? PILL_ON : PILL_OFF"
                :aria-pressed="highOnly"
                data-testid="stock-events-high"
            >
                <i :class="highOnly ? 'pi pi-check-square' : 'pi pi-stop'" class="text-[0.6875rem]" aria-hidden="true" />{{ t('stock.eventsHighOnly') }}
            </NuxtLink>
        </div>

        <div v-if="status === 'loading'" class="pt-3.5" role="status" :aria-label="t('stock.eventsLoading')">
            <div class="mb-1.5 h-3.5 w-20 animate-pulse rounded bg-surface-100 dark:bg-surface-800" aria-hidden="true" />
            <div class="rounded-xl border border-hairline" aria-hidden="true">
                <div v-for="n in 5" :key="n" class="flex items-center gap-2.5 border-b border-surface px-3 py-2.5 last:border-b-0">
                    <div class="h-8 w-[3.25rem] shrink-0 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                    <div class="h-4 flex-1 animate-pulse rounded bg-surface-100 dark:bg-surface-800" :class="n % 2 ? 'max-w-md' : 'max-w-xs'" />
                </div>
            </div>
        </div>
        <ErrorState v-else-if="status === 'error'" :title="t('stock.eventsLoadFailed')" :description="errorMessage" retry @retry="load" />
        <EmptyState v-else-if="days.length === 0" :title="t('stock.eventsMonthEmpty')" icon="pi pi-calendar" />
        <template v-else>
            <section
                v-for="d in days"
                :key="d.date"
                :class="d.past ? 'opacity-55' : ''"
                :aria-labelledby="`${headingId}-${d.date}`"
                :aria-current="d.today ? 'date' : undefined"
                data-testid="stock-events-day"
                :data-today="d.today || undefined"
            >
                <h2 :id="`${headingId}-${d.date}`" class="m-0 flex items-center gap-1.5 px-1 pb-1.5 pt-3.5 text-[0.8125rem] font-bold tabular-nums" :class="d.today ? 'text-primary' : 'text-muted-color'">
                    {{ d.label }}
                    <span v-if="d.today" class="inline-flex items-center rounded bg-primary px-1 py-0.5 text-[0.625rem] font-bold leading-none text-primary-contrast">{{ t('stock.eventsToday') }}</span>
                </h2>
                <ul class="m-0 list-none rounded-xl border p-0" :class="d.today ? 'border-primary/30 bg-primary/5' : 'border-hairline bg-surface-0 dark:bg-surface-950/40'">
                    <li v-if="d.items.length === 0" class="px-3 py-2.5 text-[0.8125rem] font-semibold text-primary">{{ t('stock.eventsTodayNone') }}</li>
                    <li v-for="e in d.items" :key="e.id" class="flex items-center gap-2.5 border-b border-surface py-2.5 pl-3 pr-2.5 last:border-b-0" data-testid="stock-events-item">
                        <!-- 왼쪽 고정 칸 — 시각 · 나라 코드 -->
                        <span class="flex w-[3.25rem] shrink-0 flex-col items-center leading-tight">
                            <span class="whitespace-nowrap text-[0.9375rem] font-bold tabular-nums" :class="d.today ? 'text-primary' : 'text-muted-color'">{{ when(e) }}</span>
                            <span class="text-[0.6875rem] font-semibold text-muted-color" aria-hidden="true">{{ e.country }}</span>
                        </span>
                        <span class="block min-w-0 flex-1">
                            <span class="block truncate text-sm font-semibold leading-snug">{{ e.title }}</span>
                            <span class="mt-0.5 block truncate text-xs text-muted-color">{{ countryName(e.country) }}</span>
                        </span>
                        <span class="inline-flex shrink-0 items-center rounded px-1.5 py-0.5 text-[0.6875rem] font-semibold leading-none" :class="UtilStock.EVENT_CHIP[e.importance]">
                            {{ t(`stock.importance.${e.importance}`) }}
                        </span>
                    </li>
                </ul>
            </section>
        </template>

        <p class="m-0 mt-4 rounded-lg border border-dashed border-hairline px-2.5 py-2 text-xs leading-relaxed text-muted-color" data-testid="stock-events-source">{{ t('stock.eventsSource') }}</p>
    </div>
</template>

<script setup lang="ts">
import type { LocationQueryRaw } from 'vue-router';
import UtilTime from '#layers/display-time/utils/util-time';
import type { StockEvent } from '~/composables/stock/api/useStockApi.types';
import { ApiError } from '~/composables/common/useApiClient';
import UtilBoard from '~/utils/util-board';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilStock from '~/utils/util-stock';

type Country = (typeof UtilStock.EVENT_COUNTRIES)[number];

const { t, te, locale } = useI18n();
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

/** 거르기 알약 — 고른 것은 회색 바탕 굵게(연구소 대회·일정 분류 알약과 같은 모양) */
const PILL_ON = 'bg-surface-100 font-bold text-color dark:bg-surface-800';
const PILL_OFF = 'text-muted-color hover:text-color';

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

/** 나라 이름 — 모르는 코드는 코드 그대로 */
function countryName(code: string): string {
    const key = `stock.eventCountry.${code}`;
    return te(key) ? t(key) : code;
}

useSeoMeta({
    title: () => t('stock.eventsTitle'),
    description: () => t('stock.eventsPageLead'),
});
</script>
