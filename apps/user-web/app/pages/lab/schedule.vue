<template>
    <!--
        대회·일정 `/lab/schedule?kind=`(AI·로봇 연구소, 사용자 2026-12-12 — 시안 `design/maker-area-mockup/index.html` ④). 연구소 가젯 「마감 다가오는 일정」의 「전체 ›」·일정 줄이 오는 곳. 일정은 운영자가 고른 실제 일정의 정적 목록(`LAB_EVENTS` — 서버 API 생기기 전까지).
        머리: 게시판 머리와 같은 `PageTitleHead` — 제목은 게시판 제목처럼 표시색(보라 `UtilLab.SCHEDULE_COLOR`) + 옆 ☆(이 주소의 공개 메뉴 링크 항목이 있으면 스스로 놓는다) · 소개 한 줄 ·
          채운 주 색상 「일정 제보」(아직 없는 기능 — 개발 서버에서만, 준비 중 토스트, 휴대폰은 소개 아래, 넓으면 오른쪽) · 굵은 밑줄.
        분류 알약(전체 · 대회 · 해커톤 · 지원사업 · 행사·세미나 — 작은 테두리 알약, 고른 것은 회색 바탕 굵게, 주소 `?kind=`, 뒤로 가기 기록을 쌓지 않는다)
        → 「이번 주 / 다음 주 / 그 뒤」(작은 회색 굵은 글, 주는 월요일 시작) 묶음마다 둥근 카드 한 장(`gadget-news-card`) 안에 줄, 줄 사이 구분선.
        줄: [왼쪽 고정 칸 가운데 — 마감은 D-n(주황 굵게) 위 · 날짜 12.15 아래 / 행사 날(`eventDay`)은 날짜(회색 굵게) 위 · 요일 아래] 제목(굵게) / 「분류 · 대상 · 방식」 …… ☆(마감 전날 알림 — 켜면 채운 노란 ★).
          왼쪽 칸 ~ 제목 덩어리가 공식 공고 링크(새 탭)다. ☆ 는 링크 밖 형제 단추(링크 안에 단추를 넣지 않는다) — 알림이 아직 없는 기능이라 개발 서버에서만 그린다.
        지난 일정은 빼고 이른 순. 맨 아래 점선 상자 「운영자가 공고를 보고 올려요 …」.
    -->
    <div class="gadget-card" data-headless data-testid="lab-schedule-page">
        <PageTitleHead :title="t('lab.scheduleTitle')" :description="t('lab.scheduleLead')" :title-style="UtilBoard.textStyle(UtilLab.SCHEDULE_COLOR)" divider title-testid="lab-schedule-title">
            <!-- 일정 제보 — 아직 없는 기능이라 개발 서버에서만(서버 API 생기면 켠다) -->
            <template v-if="previewOnly" #actions>
                <Button type="button" icon="pi pi-send" :label="t('lab.scheduleReport')" size="small" class="shrink-0 whitespace-nowrap" data-testid="lab-schedule-report" @click="onReport" />
            </template>
        </PageTitleHead>

        <!-- 분류 알약 -->
        <nav class="mt-3 flex gap-1.5 overflow-x-auto pb-0.5 [scrollbar-width:none]" :aria-label="t('lab.scheduleKindNav')" data-testid="lab-schedule-kinds">
            <NuxtLink
                v-for="k in kindOptions"
                :key="k.value ?? 'ALL'"
                :to="{ path: UtilLab.SCHEDULE_PATH, query: k.value ? { kind: k.value } : {} }"
                replace
                class="inline-flex h-7 shrink-0 items-center whitespace-nowrap rounded-full border border-hairline px-2.5 text-xs focus-visible:outline-2 focus-visible:outline-primary"
                :class="kind === k.value ? 'bg-surface-100 font-bold text-color dark:bg-surface-800' : 'text-muted-color hover:text-color'"
                :aria-current="kind === k.value ? 'page' : undefined"
                :data-testid="`lab-schedule-kind-${k.value ?? 'ALL'}`"
            >
                {{ k.label }}
            </NuxtLink>
        </nav>

        <EmptyState v-if="groups.length === 0" :title="t('lab.scheduleEmpty')" icon="pi pi-calendar" />
        <template v-else>
            <section v-for="g in groups" :key="g.key" :aria-labelledby="`${headingId}-${g.key}`" :data-testid="`lab-schedule-group-${g.key}`">
                <h2 :id="`${headingId}-${g.key}`" class="m-0 px-1 pb-1.5 pt-3.5 text-[0.8125rem] font-bold text-muted-color">{{ t(`lab.scheduleGroup.${g.key}`) }}</h2>
                <ul class="m-0 list-none rounded-xl border border-hairline bg-surface-0 p-0 dark:bg-surface-950/40">
                    <li v-for="e in g.items" :key="e.id" class="flex items-center gap-1 border-b border-surface last:border-b-0" :class="previewOnly ? 'pr-1.5' : ''" data-testid="lab-schedule-item">
                        <!-- 공식 공고(새 탭) — 왼쪽 칸 ~ 제목 덩어리 전체. ☆ 단추는 이 링크 밖 형제 -->
                        <a
                            :href="e.url"
                            target="_blank"
                            rel="noopener noreferrer"
                            class="flex min-w-0 flex-1 items-center gap-2.5 rounded-xl py-2.5 pl-3 pr-2 hover:bg-surface-50 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary dark:hover:bg-surface-900"
                            data-testid="lab-schedule-link"
                        >
                            <!-- 왼쪽 고정 칸 — 마감: D-n · 날짜 / 행사 날: 날짜 · 요일 -->
                            <span class="flex w-[2.875rem] shrink-0 flex-col items-center leading-tight">
                                <template v-if="e.eventDay">
                                    <span class="whitespace-nowrap text-[0.9375rem] font-bold tabular-nums text-muted-color">{{ e.dateLabel }}</span>
                                    <span class="text-[0.6875rem] text-muted-color">{{ e.weekday }}</span>
                                </template>
                                <template v-else>
                                    <span class="whitespace-nowrap text-[0.9375rem] font-bold tabular-nums text-amber-600 dark:text-amber-400">{{ e.dLabel }}</span>
                                    <span class="text-[0.6875rem] tabular-nums text-muted-color"><span class="sr-only">{{ t('lab.scheduleDeadline') }} </span>{{ e.dateLabel }}</span>
                                </template>
                            </span>
                            <span class="block min-w-0 flex-1">
                                <span class="block truncate text-sm font-semibold leading-snug">{{ e.title }}</span>
                                <span class="mt-0.5 block truncate text-xs text-muted-color">{{ t(`lab.scheduleKind.${e.kind}`) }} · {{ e.target }} · {{ e.method }}</span>
                            </span>
                            <span class="sr-only">{{ t('lab.scheduleOpenNotice') }}</span>
                            <i class="pi pi-external-link shrink-0 text-[0.625rem] text-muted-color" aria-hidden="true" />
                        </a>
                        <!-- 마감 전날 알림 ☆ — 켜면 채운 노란 ★. 알림이 아직 없는 기능이라 개발 서버에서만(화면 안에서만 바뀐다, 서버 API 생기면 켠다) -->
                        <button
                            v-if="previewOnly"
                            type="button"
                            class="grid size-9 shrink-0 place-items-center rounded-full hover:bg-surface-100 focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800"
                            :class="starred.has(e.id) ? 'text-amber-400' : 'text-muted-color'"
                            :aria-pressed="starred.has(e.id)"
                            :aria-label="`${t('lab.scheduleRemind')}: ${e.title}`"
                            data-testid="lab-schedule-star"
                            @click="toggleStar(e.id)"
                        >
                            <i :class="starred.has(e.id) ? 'pi pi-star-fill' : 'pi pi-star'" class="text-lg" aria-hidden="true" />
                        </button>
                    </li>
                </ul>
            </section>
        </template>

        <p class="m-0 mt-4 rounded-lg border border-dashed border-hairline px-2.5 py-2 text-xs leading-relaxed text-muted-color" data-testid="lab-schedule-note">{{ t('lab.scheduleNote') }}</p>
    </div>
</template>

<script setup lang="ts">
import { LAB_EVENT_KINDS, type LabEventKind } from '~/composables/lab/api/useLabApi.types';
import { LAB_EVENTS } from '~/composables/lab/lab-events';
import UtilBoard from '~/utils/util-board';
import UtilLab, { type LabEventGroup } from '~/utils/util-lab';

/** 묶음 차례 */
const GROUPS: readonly LabEventGroup[] = ['THIS_WEEK', 'NEXT_WEEK', 'LATER'];

const { t, locale } = useI18n();
const route = useRoute();
const toast = useAppToast();
const headingId = useId();
const now = Date.now();
/** 아직 없는 기능(마감 알림 ☆ · 일정 제보)을 그리는가 — 개발 서버에서만. 운영 빌드에는 가짜 동작이 나가지 않게 뺀다(서버 API 생기면 켠다) */
const previewOnly = import.meta.dev;

/** `?kind=` — 모르는 값이면 전체 */
const kind = computed<LabEventKind | null>(() => {
    const raw = route.query.kind;
    const v = Array.isArray(raw) ? raw[0] : raw;
    return (LAB_EVENT_KINDS as readonly string[]).includes(v ?? '') ? (v as LabEventKind) : null;
});
const kindOptions = computed(() => [{ value: null, label: t('lab.scheduleKindAll') }, ...LAB_EVENT_KINDS.map((k) => ({ value: k, label: t(`lab.scheduleKind.${k}`) }))]);

// 서버 API 생기기 전까지 코드에 둔 정적 목록(운영자가 고른 실제 일정) — 가젯 「마감 다가오는 일정」과 같은 원천. 서버가 붙으면 `GET /api/lab/events`(후보)
const events = UtilLab.upcoming(LAB_EVENTS, now);

/** 분류로 거른 일정을 주 묶음으로 — 빈 묶음은 뺀다 */
const groups = computed(() => {
    const weekday = new Intl.DateTimeFormat(locale.value, { weekday: 'short' });
    const rows = events
        .filter((e) => !kind.value || e.kind === kind.value)
        .map((e) => {
            const days = UtilLab.daysLeft(e.deadline, now) ?? 0;
            return {
                ...e,
                dLabel: days === 0 ? t('lab.dDay') : t('lab.dMinus', { n: days }),
                dateLabel: UtilLab.dateLabel(e.deadline),
                weekday: weekday.format(new Date(e.deadline)),
                group: UtilLab.groupOf(e.deadline, now),
            };
        });
    return GROUPS.map((key) => ({ key, items: rows.filter((e) => e.group === key) })).filter((g) => g.items.length > 0);
});

/** 알림을 켠 일정 — 화면 안에서만(목업) */
const starred = ref(new Set<string>());
function toggleStar(id: string): void {
    const next = new Set(starred.value);
    // MOCK: 서버가 붙으면 마감 알림 구독(후보 `PUT·DELETE /api/lab/events/{id}/remind`)
    if (next.has(id)) {
        next.delete(id);
        toast.show(t('lab.scheduleRemindOff'));
    } else {
        next.add(id);
        toast.show(t('lab.scheduleRemindOn'));
    }
    starred.value = next;
}

/** 일정 제보 — 아직 없는 기능(목업 안내) */
function onReport(): void {
    toast.show(t('lab.scheduleReportSoon'));
}

useSeoMeta({
    title: () => t('lab.scheduleTitle'),
    description: () => t('lab.scheduleLead'),
});
</script>
