<template>
    <!--
        경제 일정(stock-page-contract) — 이번 주(월요일부터) · 다음 주 일정 줄(언제 · 무엇 · 중요도 칩)을 「이번 주」「다음 주」 머리줄로 나눈다. 제목은 서버(운영자) 문구 그대로.
        지난 날 일정은 흐리게, 처음 열 때는 오늘(없으면 다음 일정) 줄이 맨 위에 오도록 스크롤해 둔다.
        시각이 정해진 일정은 표시 시간대의 「12월 9일 (화) 22:30」 꼴(`useDisplayTime().slot`), 하루 종일·시각 미정은 날짜만(`serviceDate`).
        `narrowXl` 이면 xl(오른쪽 좁은 열)에서 날짜를 윗줄, 제목·칩을 아랫줄로 둔다.
        중요도: 높음 = 빨강 옅은 칩 · 보통 = 주 색상 옅은 칩 · 휴장 = 회색 칩(늘 글자와 함께).
        머리 「전체 일정 ›」 = 달력 타임라인 화면(`/stock/events`).
        몸통 높이는 늘 「줄 7개」 그대로다 — 일정이 적거나 없어도(불러오는 중 · 오류 · 빈 목록 포함) 같은 높이, 넘으면 안에서 스크롤한다.
        오늘(서비스 날짜 — 한국 달력) 일정 줄은 옅은 주 색상 바탕 · 굵은 글자 · 「오늘」 칩으로 강조한다.
        모바일(md 미만)은 높이를 고정하지 않고 이번 주 일정 3개만(오늘부터 다가오는 것 먼저, 모자라면 이번 주 지난 것으로 채운다) 보인다 —
        나머지와 다음 주는 아래 「더보기」로 펼친다(사용자 2026-12-08). md 이상은 위 7줄 고정 그대로.
    -->
    <section class="gadget-card" :aria-labelledby="headingId" data-testid="stock-events">
        <div class="gadget-head flex h-11 min-w-0 items-center gap-1.5 md:h-12">
            <i class="pi pi-calendar text-sm text-primary" aria-hidden="true" />
            <h2 :id="headingId" class="m-0 truncate text-base font-bold">{{ t('stock.eventsTitle') }}</h2>
            <span class="flex-1" />
            <NuxtLink
                :to="UtilStock.EVENTS_PATH"
                class="gadget-more shrink-0 whitespace-nowrap rounded text-[0.8125rem] text-muted-color hover:text-color hover:underline focus-visible:outline-2 focus-visible:outline-primary"
                data-testid="stock-events-more"
            >
                {{ t('stock.eventsMore') }} ›
            </NuxtLink>
        </div>

        <div ref="body" class="relative flex flex-col max-md:min-h-[6.75rem] md:overflow-y-auto md:overscroll-contain md:[scrollbar-width:thin]" :class="bodyClass" data-testid="stock-events-body">
            <div v-if="status === 'loading'" role="status" :aria-label="t('stock.eventsLoading')">
                <div v-for="n in ROWS" :key="n" class="flex items-center border-t border-hairline first:border-t-0" :class="[rowClass, n > MOBILE_ROWS ? 'max-md:hidden' : '']" aria-hidden="true">
                    <div class="h-3.5 animate-pulse rounded bg-surface-100 dark:bg-surface-800" :class="n % 2 ? 'w-11/12' : 'w-3/4'" />
                </div>
            </div>
            <div v-else-if="status === 'error'" class="flex flex-1 flex-col justify-center">
                <ErrorState :title="t('stock.eventsLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
            </div>
            <div v-else-if="events.length === 0" class="flex flex-1 flex-col justify-center">
                <EmptyState :title="t('stock.eventsEmpty')" icon="pi pi-calendar" />
            </div>
            <ul v-else class="m-0 list-none p-0">
                <template v-for="(e, i) in events" :key="e.id">
                    <li v-if="weekStarts(i)" class="flex h-7 items-end px-1.5 pb-1 text-xs font-bold text-muted-color" :class="[i > 0 ? 'mt-1' : '', folded && !weekKept(e) ? 'max-md:hidden' : '']" data-testid="stock-event-week">
                        {{ isNextWeek(e) ? t('stock.eventsNextWeek') : t('stock.eventsThisWeek') }}
                    </li>
                    <li
                        class="flex items-center gap-2 rounded border-t border-hairline px-1.5 text-[0.8125rem] leading-5"
                        :class="[rowClass, narrowXl ? 'xl:flex-wrap xl:content-center xl:gap-y-1' : '', isToday(e) ? 'bg-primary/5 font-semibold' : '', isPast(e) ? 'opacity-55' : '', folded && !keepIds.has(e.id) ? 'max-md:hidden' : '']"
                        :data-upcoming="isPast(e) ? undefined : true"
                        :aria-current="isToday(e) ? 'date' : undefined"
                        data-testid="stock-event"
                        :data-today="isToday(e) || undefined"
                    >
                        <span class="w-36 shrink-0 truncate tabular-nums" :class="[narrowXl ? 'xl:w-full xl:text-xs xl:leading-4' : '', isToday(e) ? 'text-primary' : 'text-muted-color']">
                            <span v-if="isToday(e)" class="mr-1 inline-flex items-center rounded bg-primary px-1 py-0.5 align-[1px] text-[0.625rem] font-bold leading-none text-primary-contrast">{{ t('stock.eventsToday') }}</span>{{ when(e) }}
                        </span>
                        <span class="min-w-0 flex-1 truncate">{{ e.title }}</span>
                        <span class="inline-flex shrink-0 items-center rounded px-1.5 py-0.5 text-[0.6875rem] font-semibold leading-none" :class="CHIP[e.importance]">
                            <span class="chip-label">{{ t(`stock.importance.${e.importance}`) }}</span>
                        </span>
                        <StockChatQuoteButton small :label="e.title" class="-my-0.5" @quote="emit('quote', `event:${e.id}`)" />
                    </li>
                </template>
            </ul>
        </div>
        <!-- 모바일 접기·펼치기(md 이상은 늘 전부 — 안에서 스크롤) -->
        <button
            v-if="status === 'ready' && hiddenCount > 0"
            type="button"
            class="mt-1 flex w-full cursor-pointer items-center justify-center gap-1 rounded-lg border border-hairline py-2 text-[0.8125rem] font-semibold text-muted-color hover:text-color focus-visible:outline-2 focus-visible:outline-primary md:hidden"
            :aria-expanded="expanded"
            data-testid="stock-events-toggle"
            @click="expanded = !expanded"
        >
            {{ expanded ? t('stock.showLess') : t('stock.showMore', { n: hiddenCount }) }}
            <i :class="expanded ? 'pi pi-chevron-up' : 'pi pi-chevron-down'" class="text-[0.625rem]" aria-hidden="true" />
        </button>
    </section>
</template>

<script setup lang="ts">
import UtilTime from '#layers/display-time/utils/util-time';
import UtilStock from '~/utils/util-stock';
import type { StockEvent } from '~/composables/stock/api/useStockApi.types';

interface Props {
    events: StockEvent[];
    status: 'loading' | 'ready' | 'error';
    errorMessage?: string;
    /** xl 에서 좁은 열(약 20rem)에 놓인다 — 날짜를 윗줄로 */
    narrowXl?: boolean;
}

const props = withDefaults(defineProps<Props>(), { errorMessage: '', narrowXl: false });

const emit = defineEmits<{ retry: []; quote: [ref: string] }>();

/** 몸통 높이의 기준 줄 수 — 넘으면 스크롤 */
const ROWS = 7;

const CHIP = UtilStock.EVENT_CHIP;

const { t } = useI18n();
const time = useDisplayTime();
const headingId = useId();

/** 줄 높이 — 한 줄 2.25rem, 좁은 열(xl)의 두 줄은 2.75rem(테두리 포함) */
const rowClass = computed(() => (props.narrowXl ? 'h-9 xl:h-[3.25rem]' : 'h-9'));
/** 몸통 높이 = 줄 높이 × `ROWS`(7) — md 이상만(모바일은 줄 수만큼) */
const bodyClass = computed(() => (props.narrowXl ? 'md:h-[15.75rem] xl:h-[20.5rem]' : 'md:h-[15.75rem]'));
/** 모바일에서 접어 둔 채 보일 이번 주 일정 수 */
const MOBILE_ROWS = 3;

/** 오늘(서비스 날짜) — 자정을 넘기면 강조가 옮겨 가도록 1분마다 다시 잰다 */
const today = ref(UtilTime.serviceDayOf(Date.now()) ?? '');
let timer: ReturnType<typeof setInterval> | undefined;
onMounted(() => {
    timer = setInterval(() => (today.value = UtilTime.serviceDayOf(Date.now()) ?? ''), 60_000);
});
onBeforeUnmount(() => clearInterval(timer));

function isToday(e: StockEvent): boolean {
    return today.value !== '' && e.date === today.value;
}

/** 지난 날 일정(오늘 것은 지나지 않은 것으로 본다) */
function isPast(e: StockEvent): boolean {
    return today.value !== '' && e.date < today.value;
}

/** 다음 주 월요일 — 이 날부터 「다음 주」 */
const nextFrom = computed(() => (today.value ? UtilStock.eventWeeks(today.value).nextFrom : ''));
function isNextWeek(e: StockEvent): boolean {
    return nextFrom.value !== '' && e.date >= nextFrom.value;
}
/** 모바일에서 펼쳤나 */
const expanded = ref(false);
const folded = computed(() => !expanded.value);
/** 접어 둔 채 보일 일정 — 이번 주에서 오늘부터 다가오는 것 3개, 모자라면 이번 주 지난 것(가까운 것)으로 채운다. 이번 주가 비면 맨 앞 3개 */
const keepIds = computed(() => {
    const week = props.events.filter((e) => !isNextWeek(e));
    let pick = week.filter((e) => !isPast(e)).slice(0, MOBILE_ROWS);
    if (pick.length < MOBILE_ROWS) pick = [...week.filter((e) => isPast(e)).slice(-(MOBILE_ROWS - pick.length)), ...pick];
    if (pick.length === 0) pick = props.events.slice(0, MOBILE_ROWS);
    return new Set(pick.map((e) => e.id));
});
const hiddenCount = computed(() => props.events.filter((e) => !keepIds.value.has(e.id)).length);
/** 이 일정과 같은 주에 접어도 보이는 일정이 있나 — 없으면 그 주 머리줄도 숨긴다 */
function weekKept(e: StockEvent): boolean {
    const next = isNextWeek(e);
    return props.events.some((o) => isNextWeek(o) === next && keepIds.value.has(o.id));
}
/** 주 머리줄을 이 줄 앞에 둔다 — 첫 줄 · 이번 주에서 다음 주로 넘어가는 줄 */
function weekStarts(i: number): boolean {
    const e = props.events[i]!;
    return i === 0 || isNextWeek(e) !== isNextWeek(props.events[i - 1]!);
}

/** 오늘(없으면 다음 일정) 줄을 맨 위로 — 지난 일정은 위로 스크롤해 본다. 그 줄이 주 머리줄 바로 뒤면 머리줄부터 보인다 */
const body = useTemplateRef<HTMLElement>('body');
watch(
    () => [props.status, props.events] as const,
    async () => {
        if (props.status !== 'ready' || !import.meta.client) return;
        await nextTick();
        const el = body.value;
        const row = el?.querySelector<HTMLElement>('[data-upcoming]');
        if (!el || !row) return;
        const head = row.previousElementSibling as HTMLElement | null;
        const target = head?.dataset.testid === 'stock-event-week' ? head : row;
        el.scrollTop = target.offsetTop;
    },
    { immediate: true },
);

function when(e: StockEvent): string {
    return e.at ? time.value.slot(e.at) : time.value.serviceDate(e.date);
}
</script>
