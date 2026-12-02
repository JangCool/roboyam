<template>
    <!--
        로고 옆 작은 링크 줄 — 운영자가 메뉴 관리에서 「로고 옆에 두기」를 켠 최상위 항목(`logoOrder` 차례, menu-logo-side-contract). 항목이 없으면 아무것도 그리지 않는다.
        모바일 상단 바(`AppHeader` — 테마 공통)와 데스크톱 셸(기본 = 같은 `AppHeader`, 다음식·네이버식 = 자기 윗줄)이 로고 다음에 놓는다. 공지 띠 규칙(`useNoticeInBar`)은 적용하지 않는다(늘 보인다).
        데이터는 다른 메뉴와 같은 `useMenuItems('logo')`(`UtilMenu.split` 의 `logo` 몫), 링크는 `AppMenuLink`, 지금 있는 곳은 `aria-current="page"` + 굵은 글자.
        흐린 글자·진한 글자는 `text-muted-color`·`text-color` 라 흰 윗줄에서는 일반 색, 주 색상 바(`.app-nav`, 기본 테마) 위에서는 흰 글자다. 사이 구분선은 글자색을 옅게 쓴다.
        이름의 글자 색·굵게·배지는 다른 메뉴와 같은 `AppMenuItemLabel`(좁은 줄이라 작은 배지 `compact`). 고른 글자 색은 지금 있는 곳·hover 에서도 유지된다.
        테마별 글자 크기 같은 차이는 2단계 CSS 가 `.logo-links` 로 잡는다(`main.css`). 로딩·오류 안내는 그리지 않는다(메뉴 쪽이 맡는다).
        로고와 줄 사이에 세로 구분선을 하나 긋는다(항목 사이 선과 같은 모양). 윗줄 폭이 모자라면 옆으로 민다 — 넘칠 때의 표시(`overflow`)는 공통 `AppScrollRow` 가 그리고, 지금 있는 곳을 가운데로 끌어온다(`useCenterActive`).
        줄은 높이 40(`h-10`)으로 두고 링크(줄 높이 12)를 가운데에 놓아, 얇은 스크롤은 그 아래 여백 안 바닥 7px 에 그린다(윗줄 높이 48·56·60 안이라 윗줄은 그대로다).
        화살표 단추 그라데이션은 놓인 면의 바탕(`--scroll-fade-bg` — 주 색상 바 · 흰 윗줄 · 페이지 바탕)에서 사라진다.
    -->
    <nav v-if="rows.length" :aria-label="t('shell.quickLinks')" class="logo-links flex min-w-0 items-center" data-testid="logo-links" data-cache-area="menu.public">
        <!-- 로고와 줄 사이 세로 구분선 — 항목 사이 선과 같은 모양(사용자 2026-12-02 「로고와 공지 사이에 |」) -->
        <span class="mx-1 h-3.5 w-px shrink-0 bg-current" :class="dividerClass" aria-hidden="true" data-testid="logo-links-divider" />
        <AppScrollRow ref="row" :mode="overflow" class="min-w-0" scroller-class="flex h-10 items-center">
            <ul class="m-0 flex list-none items-center p-0">
                <li v-for="(item, index) in rows" :key="item.key" class="flex shrink-0 items-center">
                    <span v-if="index > 0" class="h-3 w-px bg-current" :class="dividerClass" aria-hidden="true" />
                    <AppMenuLink
                        :node="item.node"
                        class="flex items-center gap-1 rounded px-2.5 leading-3 focus-visible:outline-2 focus-visible:outline-primary"
                        :class="onBar ? 'text-[12.5px]' : 'text-[13.5px]'"
                        :class="linkClass(item.active)"
                        :data-active="item.active ? 'true' : undefined"
                        :aria-current="item.active ? 'page' : undefined"
                    >
                        <AppMenuItemLabel :node="item.node" compact />
                    </AppMenuLink>
                </li>
            </ul>
        </AppScrollRow>
    </nav>
</template>

<script setup lang="ts">
import type { MenuOverflow } from '~/utils/util-menu-position';

interface Props {
    /** 줄이 넘칠 때의 표시(운영자 설정 > 테마 기본, 셸이 넘긴다) — 얇은 스크롤 · 양끝 화살표 단추 */
    overflow?: MenuOverflow;
    /**
     * 상단 바(`AppHeader` — 모바일 바·기본 테마 주 색상 바) 안인가 — 글자를 흐리게 두지 않고 바 글자색(야간·주 색상 바면 흰 글자) 보통 굵기로,
     * 지금 있는 곳만 굵게(사용자 2026-12-02 「얇은 글자로 하얀색, 클릭하면 두껍게」). 다음식·네이버식 윗줄은 예전처럼 흐린 작은 링크
     */
    onBar?: boolean;
}
const props = withDefaults(defineProps<Props>(), { overflow: 'SCROLLBAR', onBar: false });

/** 구분선 진하기 — 상단 바 안이면 글자와 같은 흰 계열로 또렷하게(사용자 2026-12-02 「구분선도 색 맞춰 하얀색」), 그 밖에서는 옅게 */
const dividerClass = computed(() => (props.onBar ? 'opacity-70' : 'opacity-25'));

/** 링크 글자 — 지금 있는 곳은 굵게. 상단 바 안이면 한 단계 작은 글자(12.5px, 사용자 2026-12-02 「조금 작게」). 상단 바 안이면 평소에도 진한 글자(보통 굵기), 그 밖에서는 흐린 글자 */
function linkClass(active: boolean): string {
    if (props.onBar) return active ? 'font-bold text-color' : 'font-normal text-color';
    return active ? 'font-semibold text-color' : 'text-muted-color hover:text-color';
}

const { t } = useI18n();
const { bar } = useMenuItems('logo');
/** 링크 줄(`AppScrollRow`)과 그 안의 스크롤 상자 — 지금 있는 곳 가운데로 끌어오기가 쓴다 */
const { row, scroller } = useScrollRowRef();

/** 링크 줄 — 로고 몫은 최상위 항목뿐이라 제목 없는 구역의 항목들이다(`UtilMenu.split` 이 logoOrder 차례로 준다) */
const rows = computed(() => bar.value.flatMap((section) => section.entries.flatMap((entry) => (entry.kind === 'item' ? [entry.row] : []))));

// 지금 있는 곳이 화면 밖이면 가운데로 끌어온다(다른 가로 메뉴와 같은 방식)
useCenterActive(scroller, [() => rows.value.find((item) => item.active)?.key ?? null, () => rows.value.length], { onMount: true });
</script>
