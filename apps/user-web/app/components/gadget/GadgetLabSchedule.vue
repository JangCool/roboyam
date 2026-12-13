<template>
    <!--
        다가오는 일정 가젯(`LAB_SCHEDULE` — 옛 「마감 다가오는 일정」, AI·로봇 연구소 사용자 2026-12-12). 설정은 가젯 유형(`cardStyle`)·줄 수(`count`)·경제 일정 섞기(`economy`), 서버 `data` 는 늘 null.
        줄은 운영자가 고른 AI·로봇 일정 정적 목록(`LAB_EVENTS`, 서버 API 생기기 전까지) — `economy` 가 켜져 있으면(홈, 사용자 2026-12-14 「경제 일정이랑 같이 보여줘」)
        주식 페이지 경제 일정(`GET /api/stock/events`, 오늘부터 6주)도 같은 줄 모양으로 섞는다: 남은 날 이른 순, 두 쪽이 다 있으면 줄 수의 절반(내림, 최대 2)씩은 서로 몫으로 남긴다
        (경제 일정이 몰린 주에 AI·로봇 일정이 다 밀려나지 않게). 경제 일정은 화면에서 받아(처음 그림은 AI·로봇 일정만) 받지 못하면 AI·로봇 일정만 보인다.
        줄 모양은 홈 「뉴스」 가젯의 뉴스형 한 줄(`GadgetPostRow` `LINE`)과 같은 글자·줄 높이·구분선: [D-n 주황 굵은 글자 — 3자 고정 폭] 제목(한 줄 말줄임) …… [분류 작은 회색 글자 — 대회·해커톤 … / 경제·휴장].
        지난 일정은 빼고 줄 수(`config.count`, 1~5 · 처음 5)까지. 오늘이면 「D-day」. 경제 일정의 남은 날은 서비스 날짜(한국 달력) 기준.
        가젯 유형(`cardStyle`): 카드형이면(`ONE`, `EACH` 도 같게 — 글마다 나눌 카드가 없다) 한 열에서 머리는 카드 밖, 줄 목록은 둥근 카드 한 장 안(가젯 틀 `GadgetFrame` `boxed` — 글 목록 「따라 해 보기」와 같은 줄 글자·여백·구분선).
        「더보기」: 운영자가 정한 `more` 가 없으면 대회·일정 화면 「전체 ›」(핫딜 가젯처럼 틀에 넘기는 가젯의 `more` 를 채운다). AI·로봇 줄은 그 화면으로, 경제 줄은 경제 일정 전체 화면(`/stock/events`)으로.
    -->
    <GadgetFrame :gadget="frameGadget" empty-icon="pi pi-calendar" :empty="rows.length === 0">
        <ul class="m-0 list-none p-0" data-testid="home-lab-schedule">
            <li v-for="row in rows" :key="row.key" :class="listRows ? 'border-b border-surface last:border-b-0' : ''" data-testid="home-lab-schedule-row" :data-source="row.source">
                <NuxtLink
                    :to="row.to"
                    class="gadget-hover flex items-center gap-2 rounded focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                    :class="listRows ? 'py-2' : 'py-1'"
                >
                    <span class="inline-block w-[3em] shrink-0 whitespace-nowrap text-xs font-bold tabular-nums text-amber-600 dark:text-amber-400">{{ row.dLabel }}</span>
                    <span class="min-w-0 truncate leading-snug" :class="look === 'card' ? 'text-[0.9375rem]' : 'text-sm'">{{ row.title }}</span>
                    <span class="ml-auto shrink-0 text-xs text-muted-color">{{ row.kindLabel }}</span>
                </NuxtLink>
            </li>
        </ul>
    </GadgetFrame>
</template>

<script setup lang="ts">
import UtilTime from '#layers/display-time/utils/util-time';
import type { Gadget } from '~/composables/gadget/api/useGadgetApi.types';
import { LAB_EVENTS } from '~/composables/lab/lab-events';
import type { StockEvent } from '~/composables/stock/api/useStockApi.types';
import UtilGadgetNewsCard from '~/utils/util-gadget-news-card';
import UtilLab from '~/utils/util-lab';
import UtilStock from '~/utils/util-stock';

interface Props {
    gadget: Gadget;
}

/** 한 줄 — AI·로봇 일정(`lab`) 또는 경제 일정(`economy`) */
interface Row {
    key: string;
    source: 'lab' | 'economy';
    title: string;
    /** 남은 날(오늘 0) */
    days: number;
    /** 같은 날 안의 차례(밀리초 — 시각 없는 경제 일정은 그날 0시) */
    order: number;
    dLabel: string;
    kindLabel: string;
    to: string;
}

const props = withDefaults(defineProps<Props>(), {});

/** 보이는 줄 수 한도 — 운영자 줄 수(`config.count`, 1~5)가 없으면 이 값 */
const MAX_ROWS = 5;
/** 경제 일정을 받는 기간(오늘부터 날 수) — 줄 수(최대 5)를 채우기에 넉넉하게 */
const ECONOMY_DAYS = 42;
/** 두 쪽이 다 있을 때 서로 몫으로 남기는 줄 수 한도 */
const RESERVE_MAX = 2;

const { t } = useI18n();
const look = useGadgetLook();
/** 모바일 목록형(한 열) — 뉴스형 한 줄처럼 위아래 8px + 줄마다 구분선 */
const listRows = useGadgetListRows();
const { now } = useGadgetShared();
const api = useStockApi();

const config = computed(() => (props.gadget.config ?? {}) as { count?: unknown; economy?: unknown });

/** 보일 줄 수 */
const maxRows = computed(() => {
    const n = config.value.count;
    return typeof n === 'number' && Number.isInteger(n) ? Math.min(MAX_ROWS, Math.max(1, n)) : MAX_ROWS;
});
/** 경제 일정도 섞는가(홈 — 운영자 설정 `economy`) */
const withEconomy = computed(() => config.value.economy === true);

/** 틀의 「더보기」 — 운영자가 정한 것이 없으면 대회·일정 화면 「전체」 */
const frameGadget = computed<Gadget>(() => ({ ...props.gadget, config: UtilGadgetNewsCard.oneBox(props.gadget.config), more: props.gadget.more ?? { to: UtilLab.SCHEDULE_PATH, label: t('lab.scheduleAll') } }));

function dLabel(days: number): string {
    return days === 0 ? t('lab.dDay') : t('lab.dMinus', { n: days });
}

/** AI·로봇 일정 — 서버 API 생기기 전까지 코드에 둔 정적 목록(`/lab/schedule` 와 같은 원천) */
const labRows = computed<Row[]>(() =>
    UtilLab.upcoming(LAB_EVENTS, now.value).map((e) => {
        const days = UtilLab.daysLeft(e.deadline, now.value) ?? 0;
        return { key: `lab-${e.id}`, source: 'lab', title: e.title, days, order: Date.parse(e.deadline), dLabel: dLabel(days), kindLabel: t(`lab.scheduleKind.${e.kind}`), to: UtilLab.SCHEDULE_PATH };
    }),
);

const economy = ref<StockEvent[]>([]);

/** 서비스 날짜(`YYYY-MM-DD`) 사이 날 수 */
function dayDiff(from: string, to: string): number {
    return Math.round((Date.parse(`${to}T00:00:00Z`) - Date.parse(`${from}T00:00:00Z`)) / 86_400_000);
}

/** 경제 일정 — 오늘(서비스 날짜)부터 */
const economyRows = computed<Row[]>(() => {
    const today = UtilTime.serviceDayOf(now.value);
    if (!today) return [];
    return economy.value
        .map((e): Row => {
            const days = dayDiff(today, e.date);
            return {
                key: `economy-${e.id}`,
                source: 'economy',
                title: e.title,
                days,
                order: e.at ? Date.parse(e.at) : Date.parse(`${e.date}T00:00:00Z`),
                dLabel: dLabel(days),
                kindLabel: e.importance === 'HOLIDAY' ? t('stock.importance.HOLIDAY') : t('lab.scheduleEconomy'),
                to: UtilStock.EVENTS_PATH,
            };
        })
        .filter((r) => r.days >= 0);
});

function byDay(a: Row, b: Row): number {
    return a.days - b.days || a.order - b.order;
}

const rows = computed<Row[]>(() => {
    const n = maxRows.value;
    const lab = labRows.value;
    if (!withEconomy.value || economyRows.value.length === 0) return lab.slice(0, n);
    const eco = [...economyRows.value].sort(byDay);
    // 두 쪽이 다 있으면 서로 몫(줄 수 절반 내림, 최대 2)을 먼저 남기고 나머지는 남은 날 이른 순
    const reserve = Math.min(RESERVE_MAX, Math.floor(n / 2));
    const picked = new Set<Row>([...lab.slice(0, reserve), ...eco.slice(0, reserve)]);
    for (const row of [...lab, ...eco].sort(byDay)) {
        if (picked.size >= n) break;
        picked.add(row);
    }
    return [...picked].sort(byDay).slice(0, n);
});

let controller: AbortController | null = null;

async function loadEconomy(): Promise<void> {
    const from = UtilTime.serviceDayOf(Date.now());
    if (!withEconomy.value || !from) return;
    controller?.abort();
    const own = new AbortController();
    controller = own;
    const to = new Date(Date.parse(`${from}T00:00:00Z`) + ECONOMY_DAYS * 86_400_000).toISOString().slice(0, 10);
    try {
        economy.value = (await api.events({ from, to }, own.signal)).items;
    } catch {
        // 경제 일정을 받지 못하면 AI·로봇 일정만 보인다(가젯 전체를 오류로 바꾸지 않는다)
    }
}

onMounted(() => void loadEconomy());
watch(withEconomy, () => void loadEconomy());
onBeforeUnmount(() => controller?.abort());
</script>
