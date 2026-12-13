<template>
    <!--
        AI·로봇 일정 가젯(`LAB_SCHEDULE` — 옛 「마감 다가오는 일정」·「다가오는 일정」, AI·로봇 연구소 사용자 2026-12-12). 설정은 가젯 유형(`cardStyle`)·줄 수(`count`), 서버 `data` 는 늘 null.
        줄은 운영자가 고른 AI·로봇 일정 정적 목록(`LAB_EVENTS`, 서버 API 생기기 전까지). 경제 일정은 따로 「경제 일정」 가젯(`GadgetEconomySchedule`)이 같은 줄 모양으로 보인다(사용자 2026-12-14).
        줄 모양은 홈 「뉴스」 가젯의 뉴스형 한 줄(`GadgetPostRow` `LINE`)과 같은 글자·줄 높이·구분선: [날짜 — 오늘이면 「D-day」 주황 굵은 글자, 다른 날은 짧은 날짜(`12.16`, 표시 날짜 형식) 주황 보통 굵기 — 3자 고정 폭] 제목(한 줄 말줄임) …… [분류 작은 회색 글자 — 대회·해커톤 …].
        지난 일정은 빼고 줄 수(`config.count`, 1~5 · 처음 5)까지. 오늘만 「D-day」, 나머지는 날짜(사용자 2026-12-14 「해당날짜만 Dday로 알려주고 나머지는 날짜를」).
        가젯 유형(`cardStyle`): 카드형이면(`ONE`, `EACH` 도 같게 — 글마다 나눌 카드가 없다) 한 열에서 머리는 카드 밖, 줄 목록은 둥근 카드 한 장 안(가젯 틀 `GadgetFrame` `boxed` — 글 목록 「따라 해 보기」와 같은 줄 글자·여백·구분선).
        「더보기」: 운영자가 정한 `more` 가 없으면 대회·일정 화면 「전체 ›」(핫딜 가젯처럼 틀에 넘기는 가젯의 `more` 를 채운다). 줄을 누르면 그 화면.
    -->
    <GadgetFrame :gadget="frameGadget" empty-icon="pi pi-calendar" :empty="rows.length === 0">
        <ul class="m-0 list-none p-0" data-testid="home-lab-schedule">
            <li v-for="row in rows" :key="row.key" :class="listRows ? 'border-b border-surface last:border-b-0' : ''" data-testid="home-lab-schedule-row">
                <NuxtLink
                    :to="row.to"
                    class="gadget-hover flex items-center gap-2 rounded focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                    :class="listRows ? 'py-2' : 'py-1'"
                >
                    <span class="inline-block w-[3em] shrink-0 whitespace-nowrap text-xs tabular-nums text-amber-600 dark:text-amber-400" :class="row.today ? 'font-bold' : 'font-medium'">{{ row.dLabel }}</span>
                    <span class="min-w-0 truncate leading-snug" :class="look === 'card' ? 'text-[0.9375rem]' : 'text-sm'">{{ row.title }}</span>
                    <span class="ml-auto shrink-0 text-xs text-muted-color">{{ row.kindLabel }}</span>
                </NuxtLink>
            </li>
        </ul>
    </GadgetFrame>
</template>

<script setup lang="ts">
import type { Gadget } from '~/composables/gadget/api/useGadgetApi.types';
import { LAB_EVENTS } from '~/composables/lab/lab-events';
import UtilGadgetNewsCard from '~/utils/util-gadget-news-card';
import UtilLab from '~/utils/util-lab';

interface Props {
    gadget: Gadget;
}

interface Row {
    key: string;
    title: string;
    /** 오늘 마감(D-day — 주황 굵게, 다른 날은 날짜를 주황 보통 굵기로) */
    today: boolean;
    dLabel: string;
    kindLabel: string;
    to: string;
}

const props = withDefaults(defineProps<Props>(), {});

/** 보이는 줄 수 한도 — 운영자 줄 수(`config.count`, 1~5)가 없으면 이 값 */
const MAX_ROWS = 5;

const { t } = useI18n();
const look = useGadgetLook();
/** 모바일 목록형(한 열) — 뉴스형 한 줄처럼 위아래 8px + 줄마다 구분선 */
const listRows = useGadgetListRows();
const { now } = useGadgetShared();
const time = useDisplayTime();

/** 보일 줄 수 */
const maxRows = computed(() => {
    const n = (props.gadget.config as { count?: unknown } | null)?.count;
    return typeof n === 'number' && Number.isInteger(n) ? Math.min(MAX_ROWS, Math.max(1, n)) : MAX_ROWS;
});

/** 틀의 「더보기」 — 운영자가 정한 것이 없으면 대회·일정 화면 「전체」 */
const frameGadget = computed<Gadget>(() => ({ ...props.gadget, config: UtilGadgetNewsCard.oneBox(props.gadget.config), more: props.gadget.more ?? { to: UtilLab.SCHEDULE_PATH, label: t('lab.scheduleAll') } }));

/** AI·로봇 일정 — 서버 API 생기기 전까지 코드에 둔 정적 목록(`/lab/schedule` 와 같은 원천) */
const rows = computed<Row[]>(() =>
    UtilLab.upcoming(LAB_EVENTS, now.value)
        .slice(0, maxRows.value)
        .map((e) => {
            const days = UtilLab.daysLeft(e.deadline, now.value) ?? 0;
            return { key: `lab-${e.id}`, title: e.title, today: days === 0, dLabel: days === 0 ? t('lab.dDay') : time.value.shortDate(e.deadline), kindLabel: t(`lab.scheduleKind.${e.kind}`), to: UtilLab.SCHEDULE_PATH };
        }),
);
</script>
