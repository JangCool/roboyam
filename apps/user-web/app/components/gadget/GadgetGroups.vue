<template>
    <!--
        인기 소모임 가젯(`GROUPS`) — 지금 뜨는 소모임(`GET /api/groups/trending` 과 같은 줄)을 가젯 개수만큼. 이름 첫 글자 상자 · 이름 · 모집 상태 / 멤버 수 · (주식이면 종목 추천 금지) / 한 줄 소개.
        한 열(모바일) + 템플릿이 `mobile.groupsScroll` 을 고르면 가로로 미는 작은 카드 줄(`gadget-scroll-row` — 첫 글자 상자 · 이름 · 멤버 수 · 모집 상태, 한 칸 8.75rem).
        마우스 올림 효과(설정 `hover`, `main.css`): 줄은 옅은 바탕(`gadget-hover`), 작은 카드는 테두리 상자 바탕(`gadget-hover-box`).
        격자 모양(한 열 아님)에서는 줄이 모자라도 `count` 줄이 다 찼을 때의 높이를 지킨다(보이지 않는 자리 줄 `UtilGadgetGhost`, 빈 문구는 그 위에 겹침 — 사용자 2026-12-02).
        모바일 뉴스형 카드(유형 `cardStyle`, 한 열에서만 — 시안 B안 2026-12-10, 사용자 「인기 소모임도 카드형」): 가젯 틀은 카드 없이, 소모임마다 글 카드와 같은 면·테두리(`gadget-news-card`)의 카드(줄 내용은 같다).
        community 는 이 가젯의 `data` 가 null 이고 컴포넌트가 따로 받았지만, 아이로빗은 가젯 `data.items` 로 받는다(컴포넌트는 서버를 부르지 않는다 — 가정).
    -->
    <GadgetFrame :gadget="gadget" :empty="gadget.empty || real.length === 0" empty-icon="pi pi-users" :ghost="fillOn" :plain="cards">
        <!-- 모바일 뉴스형 카드 — 소모임마다 카드 -->
        <ul v-if="cards" class="m-0 flex list-none flex-col gap-2.5 p-0 pt-1" data-testid="home-groups">
            <li v-for="row in rows" :key="row.id">
                <NuxtLink :to="UtilGroup.detailPath(row.id)" class="gadget-news-card flex items-start gap-3 px-3.5 py-3 hover:brightness-[1.04] focus-visible:outline-2 focus-visible:outline-primary" data-testid="home-group-card">
                    <GroupInitial :name="row.name" :src="row.imageUrl" />
                    <span class="min-w-0 flex-1">
                        <span class="flex items-center gap-1.5">
                            <b class="min-w-0 truncate text-[0.9375rem]">{{ row.name }}</b>
                            <GroupTag :tone="row.recruitState === 'OPEN' ? 'green' : 'gray'">{{ UtilGroupMessages.recruitLabel(t, row.recruitState) }}</GroupTag>
                        </span>
                        <span class="mt-0.5 flex flex-wrap items-center gap-x-1.5 text-xs text-muted-color">
                            <span>{{ UtilGroupMessages.members(t, row) }}</span>
                            <span v-if="row.stockNotice" class="font-semibold text-amber-700 dark:text-amber-400">{{ t('group.stockRowNote') }}</span>
                        </span>
                        <span v-if="row.summary" class="mt-1 block truncate text-[0.8125rem] text-muted-color">{{ row.summary }}</span>
                    </span>
                    <i class="pi pi-angle-right shrink-0 self-center text-xs text-muted-color" aria-hidden="true" />
                </NuxtLink>
            </li>
        </ul>
        <!-- 한 열 — 가로로 미는 작은 카드 -->
        <ul v-else-if="scroll" class="gadget-scroll-row" :style="ROW" :aria-label="t('home.scrollRowLabel', { name: gadget.title })" data-testid="home-groups">
            <li v-for="row in rows" :key="row.id" class="flex">
                <NuxtLink
                    :to="UtilGroup.detailPath(row.id)"
                    class="gadget-hover-box flex w-full min-w-0 flex-col items-start gap-1 rounded-xl border border-surface p-3 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
                    data-testid="home-group-card"
                >
                    <GroupInitial :name="row.name" :src="row.imageUrl" class="mb-1" />
                    <b class="w-full truncate text-sm">{{ row.name }}</b>
                    <span class="text-xs text-muted-color">{{ UtilGroupMessages.members(t, row) }}</span>
                    <span v-if="row.stockNotice" class="text-[0.6875rem] font-semibold text-amber-700 dark:text-amber-400">{{ t('group.stockRowNote') }}</span>
                    <GroupTag class="mt-auto" :tone="row.recruitState === 'OPEN' ? 'green' : 'gray'">{{ UtilGroupMessages.recruitLabel(t, row.recruitState) }}</GroupTag>
                </NuxtLink>
            </li>
        </ul>
        <ul v-else class="m-0 list-none p-0" data-testid="home-groups">
            <li v-for="row in rows" :key="row.id" v-bind="UtilGadgetGhost.attrs(fill.ghosts.has(row))" class="border-b border-surface last:border-b-0">
                <NuxtLink :to="UtilGroup.detailPath(row.id)" class="gadget-hover flex items-start gap-3 py-2.5 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary">
                    <GroupInitial :name="row.name" :src="row.imageUrl" />
                    <span class="min-w-0 flex-1">
                        <span class="flex items-center gap-1.5">
                            <b class="min-w-0 truncate text-sm">{{ row.name }}</b>
                            <GroupTag :tone="row.recruitState === 'OPEN' ? 'green' : 'gray'">{{ UtilGroupMessages.recruitLabel(t, row.recruitState) }}</GroupTag>
                        </span>
                        <span class="mt-0.5 flex flex-wrap items-center gap-x-1.5 text-xs text-muted-color">
                            <span>{{ UtilGroupMessages.members(t, row) }}</span>
                            <span v-if="row.stockNotice" class="font-semibold text-amber-700 dark:text-amber-400">{{ t('group.stockRowNote') }}</span>
                        </span>
                        <span v-if="row.summary" class="mt-1 block truncate text-xs text-muted-color">{{ row.summary }}</span>
                    </span>
                </NuxtLink>
            </li>
        </ul>
    </GadgetFrame>
</template>

<script setup lang="ts">
import type { Gadget } from '~/composables/gadget/api/useGadgetApi.types';
import UtilGroup from '~/utils/util-group';
import UtilGroupMessages from '~/utils/util-group-messages';
import UtilGadget from '~/utils/util-gadget';
import UtilGadgetGhost from '~/utils/util-gadget-ghost';
import UtilGadgetNewsCard from '~/utils/util-gadget-news-card';

interface Props {
    gadget: Gadget;
}

const props = withDefaults(defineProps<Props>(), {});

const { t } = useI18n();
/** 받은 소모임 줄 */
const real = computed(() => UtilGadget.groupRows(props.gadget.data, props.gadget.config));
/**
 * 꽉 찬 높이(사용자 2026-12-02) — 격자 모양(한 열 아님)이면 설정 `count`(1~6, 기본 3)만큼 줄이 다 찼을 때의 높이를 지킨다: 모자란 줄은 마지막 줄을 본뜬 보이지 않는 자리 줄(대표 그림은 비워 같은 크기 첫 글자 상자),
 * 없으면 가짜 줄(한 줄 소개 있음) + 빈 문구는 그 위에 겹친다(`GadgetFrame` `ghost`)
 */
const fillOn = useGadgetFillRows();
const fill = computed(() => UtilGadgetGhost.fill(real.value, UtilGadgetGhost.count(props.gadget.config, 'count', { initial: 3, min: 1, max: 6 }), fillOn.value, UtilGadgetGhost.group));
const rows = computed(() => fill.value.rows);

/** 가로로 미는 작은 카드 줄 — 한 열(모바일)이고 템플릿이 골랐을 때만 */
const stacked = useGadgetStacked();
const mobile = useGadgetLookOptions().mobile;
const scroll = computed(() => stacked.value && mobile.groupsScroll);
/** 모바일 뉴스형 카드(유형 `cardStyle` + 한 열) — 가로 줄·보통 줄보다 먼저 */
const cards = computed(() => stacked.value && UtilGadgetNewsCard.on(props.gadget.config));
const ROW = { '--row-item': '8.75rem' };
</script>
