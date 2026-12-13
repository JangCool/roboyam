<template>
    <!--
        경제 일정 가젯(`ECONOMY_SCHEDULE` — 사용자 2026-12-14 「영상짤 밑에 경제 일정 가젯 동일한 UI로 다가오는 일정 UI로」). 설정은 가젯 유형(`cardStyle`)·줄 수(`count` 1~5), 서버 `data` 는 늘 null.
        줄은 주식 페이지 경제 일정(`GET /api/stock/events`, 오늘부터 6주)을 브라우저에서 받아 남은 날 이른 순(같은 날은 시각 순)으로 줄 수까지. 지난 일정(오늘 지난 시각 포함)은 뺀다.
        줄 모양은 AI·로봇 일정 가젯(`GadgetLabSchedule`)과 같다: [날짜 — 오늘이면 「D-day」 주황 굵은 글자, 다른 날은 짧은 날짜(`12.16`) 흐린 글자 — 3자 고정 폭] 제목(한 줄 말줄임) …… [중요도 칩 — 높음·보통·휴장, 주식 페이지와 같은 색] [시각].
        시각은 표시 시간대 시각만(`clock` — 날은 앞 날짜 칸이 말한다), 하루 종일·시각 미정이면 없다. 가젯 폭이 좁으면(20rem 미만) 시각은 감춘다(사용자 「자리가 애매하면 안나와도돼」).
        날은 서비스 날짜(한국 달력) 기준, 오늘만 「D-day」, 나머지는 그 날짜(표시 날짜 형식 `shortDate`, 사용자 2026-12-14). 줄을 누르면 경제 일정 전체 화면(`/stock/events`), 「더보기」도 운영자가 정한 것이 없으면 그 화면.
        받는 동안은 자리 줄(깜빡임), 받지 못하면 빈 안내(가젯 전체를 오류로 바꾸지 않는다).
    -->
    <GadgetFrame :gadget="frameGadget" empty-icon="pi pi-calendar-clock" :empty="state !== 'loading' && rows.length === 0">
        <div v-if="state === 'loading'" class="flex flex-col gap-2 py-1" role="status" :aria-label="t('common.loading')">
            <div v-for="n in maxRows" :key="n" class="h-5 animate-pulse rounded bg-surface-200 dark:bg-surface-800" :class="n % 2 ? 'w-11/12' : 'w-3/4'" aria-hidden="true" />
        </div>
        <ul v-else class="@container m-0 list-none p-0" data-testid="home-economy-schedule">
            <li v-for="row in rows" :key="row.key" :class="listRows ? 'border-b border-surface last:border-b-0' : ''" data-testid="home-economy-schedule-row">
                <NuxtLink
                    :to="UtilStock.EVENTS_PATH"
                    class="gadget-hover flex items-center gap-2 rounded focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                    :class="listRows ? 'py-2' : 'py-1'"
                >
                    <span class="inline-block w-[3em] shrink-0 whitespace-nowrap text-xs tabular-nums" :class="row.days === 0 ? 'font-bold text-amber-600 dark:text-amber-400' : 'text-muted-color'">{{ row.dLabel }}</span>
                    <span class="min-w-0 flex-1 truncate leading-snug" :class="look === 'card' ? 'text-[0.9375rem]' : 'text-sm'">{{ row.title }}</span>
                    <span class="inline-flex shrink-0 items-center rounded px-1.5 py-0.5 text-[0.6875rem] font-semibold leading-none" :class="UtilStock.EVENT_CHIP[row.importance]">{{ t(`stock.importance.${row.importance}`) }}</span>
                    <span v-if="row.clock" class="hidden shrink-0 whitespace-nowrap text-xs tabular-nums text-muted-color @min-[20rem]:inline" data-testid="home-economy-schedule-time">{{ row.clock }}</span>
                </NuxtLink>
            </li>
        </ul>
    </GadgetFrame>
</template>

<script setup lang="ts">
import UtilTime from '#layers/display-time/utils/util-time';
import type { Gadget } from '~/composables/gadget/api/useGadgetApi.types';
import type { StockEvent, StockEventImportance } from '~/composables/stock/api/useStockApi.types';
import UtilGadgetNewsCard from '~/utils/util-gadget-news-card';
import UtilStock from '~/utils/util-stock';

interface Props {
    gadget: Gadget;
}

interface Row {
    key: string;
    title: string;
    /** 남은 날(오늘 0) */
    days: number;
    /** 같은 날 안의 차례(밀리초 — 시각 없는 일정은 그날 0시) */
    order: number;
    dLabel: string;
    importance: StockEventImportance;
    /** 시각(표시 시간대) — 하루 종일·시각 미정이면 빈 글자 */
    clock: string;
}

const props = withDefaults(defineProps<Props>(), {});

/** 보이는 줄 수 한도 — 운영자 줄 수(`config.count`, 1~5)가 없으면 이 값 */
const MAX_ROWS = 5;
/** 받는 기간(오늘부터 날 수) — 줄 수(최대 5)를 채우기에 넉넉하게 */
const DAYS = 42;

const { t } = useI18n();
const look = useGadgetLook();
/** 모바일 목록형(한 열) — 뉴스형 한 줄처럼 위아래 8px + 줄마다 구분선 */
const listRows = useGadgetListRows();
const { now } = useGadgetShared();
const time = useDisplayTime();
const api = useStockApi();

const maxRows = computed(() => {
    const n = (props.gadget.config as { count?: unknown } | null)?.count;
    return typeof n === 'number' && Number.isInteger(n) ? Math.min(MAX_ROWS, Math.max(1, n)) : MAX_ROWS;
});

/** 틀의 「더보기」 — 운영자가 정한 것이 없으면 경제 일정 전체 화면 */
const frameGadget = computed<Gadget>(() => ({ ...props.gadget, config: UtilGadgetNewsCard.oneBox(props.gadget.config), more: props.gadget.more ?? { to: UtilStock.EVENTS_PATH, label: t('lab.scheduleAll') } }));

const state = ref<'loading' | 'ready'>('loading');
const events = ref<StockEvent[]>([]);

/** 서비스 날짜(`YYYY-MM-DD`) 사이 날 수 */
function dayDiff(from: string, to: string): number {
    return Math.round((Date.parse(`${to}T00:00:00Z`) - Date.parse(`${from}T00:00:00Z`)) / 86_400_000);
}

const rows = computed<Row[]>(() => {
    const today = UtilTime.serviceDayOf(now.value);
    if (!today) return [];
    return events.value
        .filter((e) => !(e.at && Date.parse(e.at) < now.value))
        .map((e): Row => {
            const days = dayDiff(today, e.date);
            return {
                key: e.id,
                title: e.title,
                days,
                order: e.at ? Date.parse(e.at) : Date.parse(`${e.date}T00:00:00Z`),
                dLabel: days === 0 ? t('lab.dDay') : time.value.shortDate(`${e.date}T12:00:00+09:00`),
                importance: e.importance,
                clock: e.at ? time.value.clock(e.at) : '',
            };
        })
        .filter((r) => r.days >= 0)
        .sort((a, b) => a.days - b.days || a.order - b.order)
        .slice(0, maxRows.value);
});

let controller: AbortController | null = null;

async function load(): Promise<void> {
    const from = UtilTime.serviceDayOf(Date.now());
    if (!from) {
        state.value = 'ready';
        return;
    }
    controller?.abort();
    const own = new AbortController();
    controller = own;
    const to = new Date(Date.parse(`${from}T00:00:00Z`) + DAYS * 86_400_000).toISOString().slice(0, 10);
    try {
        events.value = (await api.events({ from, to }, own.signal)).items;
    } catch {
        // 받지 못하면 빈 안내(가젯 전체를 오류로 바꾸지 않는다)
        if (own.signal.aborted) return;
    }
    state.value = 'ready';
}

onMounted(() => void load());
onBeforeUnmount(() => controller?.abort());
</script>
