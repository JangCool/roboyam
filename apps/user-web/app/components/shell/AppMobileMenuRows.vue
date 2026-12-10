<template>
    <!--
        모바일 메뉴 + 즐겨찾기 두 줄(운영자 설정 「모바일 상단 메뉴」 `MENU` > 테마 기본 — 아이로빗 기본) — 운영자가 고른 「모바일 탭」 대신 데스크톱 메뉴와 같은 구조로 그린다.
          첫 줄: 최상위 항목(인기글 … — 하단 탭에 있는 홈·최신글·커뮤니티·소모임 등은 뺀다, `useBottomTabs`)은 링크, 사이드 몫 그룹(커뮤니티·소모임 …)은 이름 칸 — 데스크톱 첫 줄과 같다. 구분선(`divider`)도 데스크톱처럼 긋는다.
            로고 옆 항목(운영자 「로고 옆에 두기」 — 아이로빗은 「공지」)은 상단 바의 로고 옆 줄(`AppHeader` › `AppLogoLinks`)에 있으므로 첫 줄에서 뺀다(menu-logo-side-contract).
            그룹 칸은 「누르면 가는 곳」(`group.path`)이 있으면 그곳으로 가는 링크(간 뒤 그 그룹을 연다), 없으면 그 그룹을 고르는 단추(다시 누르면 닫는다) — 고른 그룹이 아래 격자에 펼쳐진다.
          둘째 줄(즐겨찾기 줄)은 모바일에서 뺐다(사용자 2026-12-10) — 아래는 예전 설명. 둘째 줄 = 즐겨찾기 줄(`docs/features/board-favorites-contract.md`): 회원이 담은 게시판(☆, 회원이 정한 차례) — 없으면(비회원·모두 뺀 회원) 기본 즐겨찾기 그룹(사이트 테마 메뉴 설정 `barGroupIds` — 메뉴 위치와 무관, 서버 기본 목록과 같은 규칙)의 게시판. 방금 담은 칸은 맨 앞에서 약 1초 노랗게.
            예전의 「그룹을 누르면 둘째 줄이 그 그룹 칸으로 바뀌기」와 메뉴 설명 줄은 없앴다(게시판 즐겨찾기 계약 「세션 정리 결정」).
          그 아래 게시판 격자(모바일만): **지금 고른 그룹 하나**(데스크톱 사이드와 같은 `useSideGroupPick` — 누른 그룹, 아니면 지금 화면이 든 그룹·그룹 화면)의 소제목 + 3열 칸(이름·색 점·☆, 사용자 2026-12-01).
            고른 그룹도 없고 지금 화면이 어느 그룹에도 들지 않으면(홈·인기글·공지 …) 격자와 손잡이 줄을 그리지 않는다 — 즐겨찾기 줄만. 즐겨찾기 없는 회원에게만 격자 위에 안내 「☆ 를 누르면 …」.
          게시판 영역(그룹 화면에서만 — 2026-12-10): 접힘 = 즐겨찾기 칸만, 펼침 = 그룹 게시판 전부. 접기·펼치기는 영역 아래 선 가운데에 걸친 작은 화살표 단추(손잡이 줄은 없앴다, 늘 접힘으로 시작 — 기억하지 않는다, 그룹 칸을 누르면 펼친다). 즐겨찾기 편집은 떠 있는 「+」 단추(`WriteFloatButton` — 펼치면 글쓰기 · 즐겨찾기 편집)로 옮겼다(사용자 2026-12-01).
        두 줄(`nav.app-top-tabs`)만 메뉴 붙이기(`data-sticky-menu`)로 창 위에 붙는다 — 격자·손잡이 줄은 그 옆 형제라 본문과 함께 위로 지나간다.
        상단 띠·사이드 나누기는 데스크톱과 같은 `useMenuItems('bar' | 'side')`(`UtilMenu.split`), 즐겨찾기·격자는 `useBoardFavorites`.
        그룹 이름의 글자 색·굵게·배지는 항목과 같은 `AppMenuItemLabel` — 좁은 탭이라 배지는 작게(`compact`, `AppTopTabs` 와 같다).
        두 줄 모두 옆으로 밀고 활성 칸을 가운데로 끌어온다. 넘치면 양끝에 그라데이션 화살표(`AppScrollRow` `ARROWS` + `touch` — 게시판 말머리 줄과 같다, 사용자 결정 2026-11-05). 겉모양은 테마 CSS(`app-top-tabs` 고리 클래스)가 정한다.
    -->
    <nav v-if="visible" v-bind="$attrs" :aria-label="t('menu.tabsLabel')" class="app-top-tabs border-b border-surface bg-surface-0 text-sm dark:bg-surface-900" data-testid="mobile-menu-rows">
        <AppScrollRow ref="firstRow" mode="ARROWS" touch scroller-class="flex whitespace-nowrap px-2">
            <template v-if="state === 'loading'">
                <span v-for="n in 5" :key="n" class="mx-2 my-3 h-3.5 w-12 animate-pulse rounded bg-surface-200 dark:bg-surface-800" aria-hidden="true" />
            </template>
            <template v-else>
                <template v-for="tab in tabs" :key="tab.key">
                    <span v-if="tab.divider === 'BEFORE'" class="mx-1 my-auto h-4 w-px shrink-0 bg-hairline-strong" aria-hidden="true" />
                    <AppMenuLink
                        v-if="tab.kind === 'item'"
                        :node="tab.row.node"
                        :data-active="tab.key === underlineKey ? 'true' : undefined"
                        :class="tabClass(tab.key === underlineKey)"
                        :aria-current="tab.row.active ? 'page' : undefined"
                    >
                        <AppMenuItemLabel :node="tab.row.node" compact />
                    </AppMenuLink>
                    <!-- 그룹에 「누르면 가는 곳」이 있으면 링크 — 간 뒤에도 그 그룹을 격자에 연다 -->
                    <AppMenuLink
                        v-else-if="tab.group?.path"
                        :node="{ path: tab.group.path, newTab: tab.group.newTab === true, extra: tab.group.extra ?? null }"
                        :data-active="tab.key === underlineKey ? 'true' : undefined"
                        :class="tabClass(tab.key === underlineKey)"
                        @click="afterNavigate(tab.group, () => openGroup(tab.key))"
                    >
                        <AppMenuItemLabel :node="tab.group" compact />
                    </AppMenuLink>
                    <!-- 없으면 고르기 단추 — 격자가 그 그룹으로 바뀌고 펼쳐진다(다시 누르면 닫는다, 데스크톱 사이드 탭과 같다) -->
                    <button
                        v-else
                        type="button"
                        :data-active="tab.key === underlineKey ? 'true' : undefined"
                        :class="tabClass(tab.key === underlineKey)"
                        :aria-controls="gridId"
                        :aria-expanded="tab.key === sidePick.picked.value"
                        @click="pickGroup(tab.key)"
                    >
                        <AppMenuItemLabel v-if="tab.group" :node="tab.group" compact />
                        <template v-else>{{ localizedName(tab.title, tab.titleEn) }}</template>
                    </button>
                    <span v-if="tab.divider === 'AFTER'" class="mx-1 my-auto h-4 w-px shrink-0 bg-hairline-strong" aria-hidden="true" />
                </template>
                <button v-if="state === 'error'" type="button" class="shrink-0 px-2 py-2.5 text-xs text-muted-color underline focus-visible:outline-2 focus-visible:outline-primary" @click="reload">
                    {{ t('menu.tabsRetry') }}
                </button>
            </template>
        </AppScrollRow>

        <!-- 둘째 줄(즐겨찾기 줄)은 모바일에서 뺐다(사용자 2026-12-10 「즐겨찾기 영역 빼자 — 모바일에서」) — 즐겨찾기 게시판은 아래 게시판 영역이 접혔을 때 보인다 -->
    </nav>

    <!-- 게시판 영역 — 붙지 않는 형제(본문과 함께 지나간다).
         접혔을 때는 즐겨찾기 게시판만(없으면 기본 즐겨찾기 그룹), 펼치면 고른 그룹의 게시판 전부(사용자 2026-12-10). 고른 그룹이 없는 화면(홈·뉴스 …)에서는 영역이 없다 -->
    <div v-if="showGridArea" v-bind="$attrs" class="relative bg-surface-0 text-sm dark:bg-surface-900" :class="gridOpen || favCells.length ? 'border-b border-surface' : ''" data-testid="mobile-board-grid">
        <section v-if="hasGrid && !gridOpen && favCells.length" :aria-label="t('menu.favRowLabel')" class="px-1.5 pb-2.5 pt-1.5" data-testid="mobile-menu-favorites" :data-default="fav.showingDefault.value ? 'true' : undefined">
            <ul class="m-0 grid list-none grid-cols-4 p-0">
                <li v-for="row in favCells" :key="row.key" class="my-0.5 flex min-w-0 items-center border-r border-hairline pl-1.5 [&:nth-child(4n)]:border-r-0">
                    <AppMenuLink
                        :node="row.node"
                        :data-active="row.active ? 'true' : undefined"
                        :aria-current="row.active ? 'page' : undefined"
                        class="flex min-w-0 flex-1 items-center gap-[3px] overflow-hidden rounded py-2 text-[0.8125rem] [mask-image:linear-gradient(to_right,#000_calc(100%_-_0.625rem),transparent)] focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                        :class="row.active ? 'font-semibold text-color' : 'text-muted-color'"
                    >
                        <TablerIcon v-if="row.icon" :name="row.icon" class="inline-block size-3 shrink-0" :style="UtilBoard.textStyle(row.color)" data-testid="menu-icon" />
                        <i v-else-if="row.color" class="inline-block size-1.5 shrink-0 rounded-full" :style="UtilBoard.dotStyle(row.color)" aria-hidden="true" />
                        <span class="min-w-0 overflow-hidden whitespace-nowrap">{{ localizedName(row.node.label, row.node.nameEn) }}</span>
                    </AppMenuLink>
                    <BoardFavoriteStar
                        v-if="row.node.board"
                        size="sm"
                        class="w-6!"
                        :on="fav.isFavorite(row.node.board.slug)"
                        :name="localizedName(row.node.label, row.node.nameEn)"
                        @toggle="fav.toggle(row.node.board.slug)"
                    />
                </li>
            </ul>
        </section>
        <section v-if="hasGrid" v-show="gridOpen" :id="gridId" :aria-label="t('menu.gridLabel')" class="px-1.5 pb-2.5 pt-1">
            <!-- 즐겨찾기 안내(「☆ 를 누르면 …」)는 모바일에서 뺐다(사용자 2026-12-10) -->
            <div v-for="group in gridGroups" :key="group.key" class="mb-2">
                <h2 class="m-0 px-1 pb-1 pt-1.5 text-xs font-semibold text-muted-color">
                    <AppMenuGroupLabel v-if="group.group" :group="group.group" />
                    <template v-else>{{ localizedName(group.title, group.titleEn) }}</template>
                </h2>
                <!-- 칸 사이 세로 구분선 — ☆ 가 다음 칸 이름에 붙어 한 칸처럼 보이지 않게(사용자 2026-12-01). 줄 끝 칸(3n)은 선 없음.
                     4칸(사용자 2026-12-10 「메뉴 4단」) — 칸이 좁아 가로 여백을 줄였다(영역 좌우 6px · 칸 왼쪽 6px · ☆ 단추 폭 24px, 사용자 2026-12-10). 긴 이름은 「…」 대신 끝을 흐리게(한 글자라도 더 보이게 — 사용자 2026-12-10), 흐림은 링크 칸 오른쪽 끝 10px 만이라 짧은 이름은 그대로 -->
                <ul class="m-0 grid list-none grid-cols-4 p-0">
                    <li v-for="row in group.items" :key="row.key" class="my-0.5 flex min-w-0 items-center border-r border-hairline pl-1.5 [&:nth-child(4n)]:border-r-0">
                        <AppMenuLink
                            :node="row.node"
                            :data-active="row.active ? 'true' : undefined"
                            :aria-current="row.active ? 'page' : undefined"
                            class="flex min-w-0 flex-1 items-center gap-[3px] overflow-hidden rounded py-2 text-[0.8125rem] [mask-image:linear-gradient(to_right,#000_calc(100%_-_0.625rem),transparent)] focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                            :class="row.active ? 'font-semibold text-color' : 'text-muted-color'"
                        >
                            <TablerIcon v-if="row.icon" :name="row.icon" class="inline-block size-3 shrink-0" :style="UtilBoard.textStyle(row.color)" data-testid="menu-icon" />
                            <i v-else-if="row.color" class="inline-block size-1.5 shrink-0 rounded-full" :style="UtilBoard.dotStyle(row.color)" aria-hidden="true" />
                            <span class="min-w-0 overflow-hidden whitespace-nowrap">{{ localizedName(row.node.label, row.node.nameEn) }}</span>
                        </AppMenuLink>
                        <BoardFavoriteStar
                            v-if="row.node.board"
                            size="sm"
                            class="w-6!"
                            :on="fav.isFavorite(row.node.board.slug)"
                            :name="localizedName(row.node.label, row.node.nameEn)"
                            @toggle="fav.toggle(row.node.board.slug)"
                        />
                    </li>
                </ul>
            </div>
        </section>
        <!-- 접기·펼치기 — 영역 아래 선 가운데에 걸친 작은 화살표 단추(줄을 따로 먹지 않는다 — 사용자 2026-12-10 「메뉴 하단 선 중앙에 화살표 버튼」) -->
        <button
            type="button"
            class="absolute bottom-0 left-1/2 z-10 inline-flex h-5 w-11 -translate-x-1/2 translate-y-1/2 cursor-pointer items-center justify-center rounded-full border border-surface bg-surface-0 text-muted-color shadow-sm hover:text-color focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary dark:bg-surface-900"
            :aria-expanded="gridOpen"
            :aria-controls="gridId"
            :aria-label="gridOpen ? t('menu.gridCollapse') : t('menu.gridExpand')"
            data-testid="mobile-board-grid-toggle"
            @click="setGridOpen(!gridOpen)"
        >
            <!-- 접힘 + 즐겨찾기 없음이면 영역이 0 높이라 단추 위 절반이 그룹 메뉴에 가린다 — 단추는 그대로 두고 화살표만 보이는 아래 절반으로 내린다(사용자 2026-12-11 「화살표 위치만 조정」) -->
            <i :class="[gridOpen ? 'pi pi-chevron-up' : 'pi pi-chevron-down', !gridOpen && !favCells.length ? 'translate-y-[5px]' : '']" class="text-[0.625rem]" aria-hidden="true" />
        </button>
    </div>
</template>

<script setup lang="ts">
import type { MenuDivider, MenuGroupNode } from '~/composables/menu/api/useMenuApi.types';
import type { MenuItemRow } from '~/utils/util-menu';
import UtilBoard from '~/utils/util-board';

/** 첫 줄 칸 — 최상위 항목(링크) 또는 사이드 몫 그룹(링크·격자 펼치기) */
type FirstTab =
    | { kind: 'item'; key: string; row: MenuItemRow; divider: MenuDivider | null }
    | { kind: 'group'; key: string; group: MenuGroupNode | null; title: string; titleEn: string | null; divider: MenuDivider | null };

/** 격자의 그룹 하나 — 소제목과 평평하게 편 칸 */
interface GridGroup {
    key: string;
    group: MenuGroupNode | null;
    title: string;
    titleEn: string | null;
    items: MenuItemRow[];
}

/** 격자 접힘을 이 브라우저에 기억하는 저장 키 — 값 `'0'` 이면 접힘(없으면 펼침) */

// 뿌리가 둘(붙는 두 줄 · 지나가는 격자)이라 받은 속성(`AppTopTabs` 의 `md:hidden` 등)을 둘 다에 붙인다
defineOptions({ inheritAttrs: false });

const { t } = useI18n();
// 전체 트리 — 최상위 항목(홈·인기글 …)과 로딩·오류 상태
const { bar: allBar, state, activeId, reload } = useMenuItems();
// 사이드 몫 그룹(커뮤니티·소모임 …)과 고른 그룹(기본값 = 지금 있는 곳이 든 그룹, 주소가 바뀌면 다시 기본값) — 데스크톱 사이드와 같은 상태. 격자는 고른 그룹 하나만 그린다
const sidePick = useSideGroupPick();
/** 연결이 있는 그룹 칸 — 이동한 뒤 그 그룹을 연다 */
const { afterNavigate } = useAfterMenuNavigate();
/** 게시판 즐겨찾기 — 둘째 줄·격자·편집(데스크톱 줄·제목 옆 ☆ 와 같은 상태) */
const fav = useBoardFavorites();
const { nodes } = useMenu();
/** 하단 탭(숏컷)에 이미 있는 메뉴 노드인가 — 모바일 상단 두 줄·격자에서 뺀다 */
const { covers: inBottomTabs, isCommunity } = useBottomTabs();
// 메뉴 이름은 운영자가 만든 동적 이름이다 — `label`(한국어)과 선택 영문명 `nameEn` 을 지금 언어로 고른다
const { localizedName } = useLocalizedName();
const gridId = useId();
/** 첫 줄(`AppScrollRow`)과 그 안의 스크롤 상자 — 활성 칸 가운데로 끌어오기가 쓴다 */
const { row: firstRow, scroller: firstScroller } = useScrollRowRef();

/** 그룹의 구분선 — 메뉴 트리에서 같은 ID 의 최상위 그룹을 찾는다 */
function groupDivider(key: string): MenuDivider | null {
    return nodes.value.find((node) => node.id === key)?.divider ?? null;
}


/** 홈 항목(`/`) — 하단 탭에 있어도 첫 줄 맨 왼쪽에 남긴다 */
function isHome(node: { path?: string | null }): boolean {
    return node.path === '/';
}

/** 하단 탭에 있는 그룹(소모임 …)은 첫 줄·격자에서 뺀다 — 커뮤니티 묶음은 남긴다(사용자 결정 2026-11-12) */
function keepGroup(group: MenuGroupNode | null): boolean {
    return !(group && inBottomTabs(group) && !isCommunity(group));
}

/**
 * 첫 줄 — 최상위 항목(그룹 밖 항목)과 사이드 몫 그룹 이름을 메뉴 트리 차례대로(2026-11-12 — 예전엔 항목 먼저). 상단 띠 몫 그룹은 첫 줄에 두지 않는다(데스크톱과 같게).
 * 하단 탭(숏컷)에 있는 항목·그룹(홈·최신글·소모임 …)은 이 줄에서 뺀다 — 커뮤니티 묶음만 남긴다 — 기준은 하단 탭 목록 하나(`useBottomTabs().covers`, 사용자 결정 2026-11-06 — 데스크톱 메뉴는 그대로).
 * 홈은 하단 탭에 있어도 남긴다 — 트리 차례대로 맨 왼쪽(뉴스 왼쪽, 사용자 2026-12-11 「그룹 메뉴 뉴스 좌측에 홈 노출」. 2026-12-02 에 없앴던 예외를 되살림).
 * 로고 옆 항목(`logoOrder` 있음)도 뺀다 — 상단 바 로고 옆 줄에 이미 있다. 전체 트리(`useMenuItems()`)를 쓰므로 여기서 직접 거른다.
 * 공지는 띠가 켜져 있어도 이 줄(아추! 왼쪽, 트리 차례)에 늘 둔다 — 예전 「띠가 켜지면 첫 줄에서 공지를 뺀다」(2026-11-12)는 모바일 첫 줄에서 없앴다(사용자 2026-12-02 「공지를 아추 좌측에」). 다음식 데스크톱 GNB 는 그대로.
 */
const tabs = computed<FirstTab[]>(() => {
    const items = allBar.value
        .filter((section) => section.title === null)
        .flatMap<FirstTab>((section) =>
            section.entries.flatMap<FirstTab>((entry) =>
                entry.kind === 'item' && entry.row.node.logoOrder === null && (isHome(entry.row.node) || !inBottomTabs(entry.row.node))
                    ? [{ kind: 'item', key: entry.key, row: entry.row, divider: entry.row.node.divider ?? null }]
                    : [],
            ),
        );
    const groups = sidePick.groups.value
        .filter((section) => keepGroup(section.group))
        .map<FirstTab>((section) => ({ kind: 'group', key: section.key, group: section.group, title: section.title ?? '', titleEn: section.titleEn, divider: groupDivider(section.key) }));
    // 메뉴 관리의 트리 차례 그대로 섞어 놓는다 — 항목을 앞에 모으지 않는다(사용자 결정 2026-11-12 「홈 옆에 팁·강좌·사용기」 — 데스크톱 막대와 같은 규칙)
    const order = new Map(nodes.value.map((node, index) => [node.id, index]));
    const at = (tab: FirstTab) => order.get(tab.kind === 'item' ? tab.row.node.id : tab.key) ?? Number.MAX_SAFE_INTEGER;
    return [...items, ...groups].sort((a, b) => at(a) - at(b));
});

/**
 * 첫 줄에서 밑줄을 그을 칸 하나(같은 줄에서 밑줄은 하나만 — 데스크톱과 같다) — 고른 그룹 → 지금 있는 곳이 든 사이드 그룹 → 지금 있는 최상위 항목.
 * 예: 인기글에서 「커뮤니티」를 누르면 밑줄이 인기글에서 커뮤니티로 옮겨 간다.
 */
const underlineKey = computed<string | null>(
    () => sidePick.picked.value ?? sidePick.activeKey.value ?? tabs.value.find((tab) => tab.kind === 'item' && tab.row.here)?.key ?? null,
);

/**
 * 격자 — **고른 그룹 하나**의 소제목 + 모든 칸(하위 그룹은 평평하게 편다, 접힘 무시, 사용자 2026-12-01 「커뮤니티를 누르면 커뮤니티 게시판만」).
 * 고른 그룹은 `useSideGroupPick`(누른 그룹, 아니면 지금 화면이 든 그룹·그룹 화면 — 하단 탭 「커뮤니티」로 커뮤니티 화면에 가도 그 그룹). 기본 즐겨찾기 그룹·하단 탭 그룹은 격자에 없다.
 * 고른 그룹이 없으면(홈·뉴스·인기글·공지 …) 빈 목록 — 게시판 영역(즐겨찾기 칸 · 격자)을 통째로 그리지 않는다. 그룹 화면(라운지·불장연구소·알뜰구매)에서만 보인다(사용자 2026-12-10).
 */
const gridGroups = computed<GridGroup[]>(() => {
    const picked = sidePick.picked.value;
    if (!picked) return [];
    return fav.gridGroups.value
        .filter((section) => section.key === picked && keepGroup(section.group))
        .map((section) => ({ key: section.key, group: section.group, title: section.title ?? '', titleEn: section.titleEn, items: section.blocks.flatMap((block) => block.items) }))
        .filter((group) => group.items.length > 0);
});
const hasGrid = computed(() => state.value === 'ready' && gridGroups.value.length > 0);
/** 게시판 영역(즐겨찾기 칸 · 격자)을 그리는가 — 고른 그룹이 있을 때만 */
const showGridArea = computed(() => visible.value && hasGrid.value);
/** 고른 그룹(격자에 펼칠 그룹)에 든 게시판 — 접힌 즐겨찾기 칸을 이 그룹 것만으로 거른다 */
const pickedSlugs = computed(() => new Set(gridGroups.value.flatMap((group) => group.items.flatMap((row) => (row.node.board ? [row.node.board.slug] : [])))));
/**
 * 접혔을 때 보일 즐겨찾기 칸 — 회원이 담은 게시판 가운데 **고른 그룹 안의 것만**(사용자 2026-12-11 「그룹 메뉴별로 있는 것만」 — 커뮤니티 화면에 불장연구소 게시판이 섞이지 않게).
 * 그 그룹에 담은 게 없거나 담은 게 아예 없으면(비회원·모두 뺀 회원) 기본 즐겨찾기 그룹을 깔지 않고 비워 화살표 단추만 남긴다(사용자 2026-12-10 「즐겨찾기 안 되어 있으면 이 버튼만 남기고 다 숨겨」)
 */
const favCells = computed(() => (fav.hasFavorites.value ? fav.rowItems.value.filter((row) => row.node.board && pickedSlugs.value.has(row.node.board.slug)) : []));

const visible = computed(() => state.value === 'loading' || state.value === 'error' || tabs.value.length > 0);

/**
 * 격자 펼침 — 늘 접힌 채로 시작한다(즐겨찾기 칸만, 없으면 화살표 단추만 — 사용자 2026-12-10 「즐겨찾기 등록된 게 없으면 기본 접은 상태로」).
 * 브라우저에 기억하지 않는다 — 이번 방문(화면 이동) 동안만 펼친 상태가 이어지고, 새로 들어오면 다시 접힘
 */
const gridOpen = useState<boolean>('mobile-board-grid-open', () => false);
function setGridOpen(open: boolean): void {
    gridOpen.value = open;
}

/** 연결 없는 그룹 칸 — 그 그룹을 고르거나(격자를 펼친다) 다시 누르면 닫는다(데스크톱 사이드 탭과 같은 `pick`) */
function pickGroup(key: string): void {
    sidePick.pick(key);
    if (sidePick.picked.value === key && !gridOpen.value) setGridOpen(true);
}

/** 연결이 있는 그룹 칸 — 이동한 뒤 그 그룹을 닫지 않고 연다. 격자는 펼치지 않는다(접힘 그대로 — 사용자 2026-12-10 「기본 접은 상태」) */
function openGroup(key: string): void {
    sidePick.open(key);
}

/** 첫 줄 칸 — 활성 칸은 진한 글자 + 밑줄(테마 CSS 가 색을 정한다). 단추는 손가락 포인터. 눌리는 면 가로 최소 32px */
function tabClass(active: boolean): string {
    return [
        'min-w-8 shrink-0 cursor-pointer border-b-2 px-2 py-2.5 text-center focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary',
        active ? 'border-primary font-semibold text-color' : 'border-transparent text-muted-color',
    ].join(' ');
}

// 활성 칸이 화면 밖이면 가운데로 끌어온다(줄만 민다 — `useCenterActive`)
useCenterActive(firstScroller, [activeId, () => tabs.value.length, state]);
</script>
