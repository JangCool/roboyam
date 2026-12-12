<template>
    <!--
        모바일 메뉴 + 즐겨찾기 두 줄(운영자 설정 「모바일 상단 메뉴」 `MENU` > 테마 기본 — 아이로빗 기본) — 운영자가 고른 「모바일 탭」 대신 데스크톱 메뉴와 같은 구조로 그린다.
          첫 줄: 최상위 항목(인기글 … — 하단 탭에 있는 홈·아추!·커뮤니티 등은 뺀다, `useBottomTabs`)은 링크, 사이드 몫 그룹(커뮤니티·소모임 …)은 이름 칸 — 데스크톱 첫 줄과 같다. 구분선(`divider`)도 데스크톱처럼 긋는다.
            로고 옆 항목(운영자 「로고 옆에 두기」 — 아이로빗은 「공지」)은 상단 바의 로고 옆 줄(`AppHeader` › `AppLogoLinks`)에 있으므로 첫 줄에서 뺀다(menu-logo-side-contract).
            그룹 칸은 「누르면 가는 곳」(`group.path`)이 있으면 그곳으로 가는 링크(간 뒤 그 그룹을 연다), 없으면 그 그룹을 고르는 단추(다시 누르면 닫는다) — 고른 그룹이 아래 게시판 영역에 나온다(접힌 채).
          둘째 줄(즐겨찾기 줄)은 모바일에서 뺐다(사용자 2026-12-10) — 아래는 예전 설명. 둘째 줄 = 즐겨찾기 줄(`docs/features/board-favorites-contract.md`): 회원이 담은 게시판(☆, 회원이 정한 차례) — 없으면(비회원·모두 뺀 회원) 기본 즐겨찾기 그룹(사이트 테마 메뉴 설정 `barGroupIds` — 메뉴 위치와 무관, 서버 기본 목록과 같은 규칙)의 게시판. 방금 담은 칸은 맨 앞에서 약 1초 노랗게.
            예전의 「그룹을 누르면 둘째 줄이 그 그룹 칸으로 바뀌기」와 메뉴 설명 줄은 없앴다(게시판 즐겨찾기 계약 「세션 정리 결정」).
          그 아래 게시판 영역(모바일만): **지금 고른 그룹 하나**(데스크톱 사이드와 같은 `useSideGroupPick` — 누른 그룹, 아니면 지금 화면이 든 그룹·그룹 화면)의 게시판. 소제목은 두지 않는다(첫 줄 밑줄이 그 그룹).
            고른 그룹도 없고 지금 화면이 어느 그룹에도 들지 않으면(홈·인기글·공지 …) 영역을 그리지 않는다. 즐겨찾기 안내 「☆ 를 누르면 …」는 모바일에서 뺐다(사용자 2026-12-10).
          게시판 영역(그룹 화면에서만 — 사용자 시안 확정 2026-12-12, 예전 「즐겨찾기 4열 칸 + 아래 선 가운데 화살표」(2026-12-10)를 바꿈): **하나의 영역**이 접힘·펼침을 오간다(두 목록이 한꺼번에 보이지 않는다 — 「하나처럼 보여야지」).
            접힘 = 한 줄 가로 바 — 글자 단추(색 점·아이콘 + 이름, 알약 아님)를 줄바꿈 없이 옆으로 민다(`AppScrollRow` — 밀면 왼쪽 끝 그라데이션 ‹, 오른쪽은 › 없이 펼치기 단추 앞에 흐림만 — 사용자 2026-12-12). 지금 보는 게시판은 진하게 + 처음에 줄 가운데로 끌어온다.
              내용 = 그 그룹 게시판 전부 — 그 그룹 안 즐겨찾기 먼저(회원이 정한 차례), 나머지는 메뉴 차례(사용자 2026-12-12 「즐겨찾기 우선이지 즐겨찾기만이 아니야」, 12-10 「단추만 남기기」를 바꿈).
            펼침 = 같은 영역이 제자리에서 아래로 늘어나 그 그룹 게시판 전부를 3열 격자로(칸마다 ☆ — 아이콘만 한 단계 작게, 이름은 말줄임). 첫 줄이 맨 위 그대로다.
              ☆ 는 게시판 칸과 메뉴 링크 항목(사이트 안 주소 `PATH` — 예: 불장연구소 「공시 소식」) 칸에 단다(즐겨찾기 열쇠 `useBoardFavorites().keyOf`, 2026-12-12). 담은 링크 항목도 접힘 바에서 즐겨찾기 차례로 앞에 온다.
            펼치기 단추 = 첫 줄 오른쪽 끝 같은 자리에 고정된 24px 동그라미(얇은 테두리·카드 바탕·⌄/⌃). 늘 접힘으로 시작(기억하지 않는다), 그룹 칸을 눌러도 펼치지 않는다.
            즐겨찾기 편집은 떠 있는 「+」 단추(`WriteFloatButton` — 펼치면 글쓰기 · 즐겨찾기 편집)로 옮겼다(사용자 2026-12-01).
        두 줄(`nav.app-top-tabs`)만 메뉴 붙이기(`data-sticky-menu`)로 창 위에 붙는다 — 게시판 영역은 그 옆 형제라 본문과 함께 위로 지나간다.
        상단 띠·사이드 나누기는 데스크톱과 같은 `useMenuItems('bar' | 'side')`(`UtilMenu.split`), 즐겨찾기·격자는 `useBoardFavorites`.
        그룹 이름의 글자 색·굵게·배지는 항목과 같은 `AppMenuItemLabel` — 좁은 탭이라 배지는 작게(`compact`, `AppTopTabs` 와 같다).
        첫 줄은 옆으로 밀고 활성 칸을 가운데로 끌어온다. 넘치면 양끝에 그라데이션 화살표(`AppScrollRow` `ARROWS` + `touch` — 게시판 말머리 줄과 같다, 사용자 결정 2026-11-05). 겉모양은 테마 CSS(`app-top-tabs` 고리 클래스)가 정한다.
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
                        <AppMenuItemLabel :node="tab.row.node" compact name-class="app-tab-name" />
                    </AppMenuLink>
                    <!-- 그룹에 「누르면 가는 곳」이 있으면 링크 — 간 뒤에도 그 그룹을 격자에 연다 -->
                    <AppMenuLink
                        v-else-if="tab.group?.path"
                        :node="{ path: tab.group.path, newTab: tab.group.newTab === true, extra: tab.group.extra ?? null }"
                        :data-active="tab.key === underlineKey ? 'true' : undefined"
                        :class="tabClass(tab.key === underlineKey)"
                        @click="afterNavigate(tab.group, () => openGroup(tab.key))"
                    >
                        <AppMenuItemLabel :node="tab.group" compact name-class="app-tab-name" />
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
                        <AppMenuItemLabel v-if="tab.group" :node="tab.group" compact name-class="app-tab-name" />
                        <span v-else class="app-tab-name">{{ localizedName(tab.title, tab.titleEn) }}</span>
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

    <!-- 게시판 영역 — 붙지 않는 형제(본문과 함께 지나간다). 고른 그룹이 없는 화면(홈·뉴스 …)에서는 영역이 없다.
         하나의 영역(사용자 시안 확정 2026-12-12): 접힘 = 한 줄 바(즐겨찾기 — 그 그룹에 없으면 그룹 전부), 펼침 = 같은 자리에서 그룹 전부 3열. 펼치기 단추는 첫 줄 오른쪽 끝 고정.
         밀었을 때 왼쪽 그라데이션 바탕(`--scroll-fade-bg`) = 이 영역 바탕(기본 surface-0 · 다크 surface-900) -->
    <div
        v-if="showGridArea"
        v-bind="$attrs"
        class="flex items-start border-b border-surface bg-surface-0 pl-1.5 pr-1.5 text-sm [--scroll-fade-bg:var(--p-surface-0)] dark:bg-surface-900 dark:[--scroll-fade-bg:var(--p-surface-900)]"
        data-testid="mobile-board-grid"
    >
        <section :id="gridId" :aria-label="gridOpen ? t('menu.gridLabel') : barLabel" class="min-w-0 flex-1 py-0.5">
            <!-- 접힘 — 한 줄 바. 글자 단추는 줄어들지 않는다(shrink-0 — 좁은 줄에서 폭 0 으로 찌그러지지 않게). 오른쪽 › 는 빼고(펼치기 단추가 대신) 단추 앞에는 흐림만(`scroll-row-fade`) -->
            <AppScrollRow
                v-if="!gridOpen"
                ref="boardRow"
                mode="ARROWS"
                touch
                :end-arrow="false"
                scroller-class="flex whitespace-nowrap"
                data-testid="mobile-board-bar"
                :data-source="favCells.length ? 'favorites-first' : 'all'"
            >
                <AppMenuLink
                    v-for="row in barCells"
                    :key="row.key"
                    :node="row.node"
                    :data-active="row.active ? 'true' : undefined"
                    :aria-current="row.active ? 'page' : undefined"
                    class="flex shrink-0 items-center gap-[3px] rounded px-2 py-1.5 text-[0.8125rem] focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                    :class="row.active ? 'font-semibold text-color' : 'text-muted-color'"
                >
                    <TablerIcon v-if="row.icon" :name="row.icon" class="inline-block size-3 shrink-0" :style="UtilBoard.textStyle(row.color)" data-testid="menu-icon" />
                    <i v-else-if="row.color" class="inline-block size-1.5 shrink-0 rounded-full" :style="UtilBoard.dotStyle(row.color)" aria-hidden="true" />
                    <span class="whitespace-nowrap">{{ localizedName(row.node.label, row.node.nameEn) }}</span>
                </AppMenuLink>
            </AppScrollRow>
            <!-- 펼침 — 그 그룹 게시판 전부 3열(메뉴 차례). 칸 사이 세로 구분선 — ☆ 가 다음 칸 이름에 붙어 한 칸처럼 보이지 않게(사용자 2026-12-01), 줄 끝 칸(3n)은 선 없음.
                 긴 이름은 말줄임(시안 2026-12-12). ☆ 는 누르는 칸(폭 24px)은 그대로, 아이콘만 이 자리에서 작게(아이콘 `.pi` 에 직접 0.6875rem — 단추 글자 크기로는 안 먹는다, 사용자 2026-12-12 「크기 좀 줄이라고」 · 다른 화면의 ☆ 는 그대로) -->
            <ul v-else class="m-0 grid list-none grid-cols-3 p-0" data-testid="mobile-board-grid-all">
                <li v-for="row in gridCells" :key="row.key" class="flex min-w-0 items-center border-r border-hairline pl-1.5 [&:nth-child(3n)]:border-r-0">
                    <AppMenuLink
                        :node="row.node"
                        :data-active="row.active ? 'true' : undefined"
                        :aria-current="row.active ? 'page' : undefined"
                        class="flex min-w-0 flex-1 items-center gap-[3px] overflow-hidden rounded py-1.5 text-[0.8125rem] focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                        :class="row.active ? 'font-semibold text-color' : 'text-muted-color'"
                    >
                        <TablerIcon v-if="row.icon" :name="row.icon" class="inline-block size-3 shrink-0" :style="UtilBoard.textStyle(row.color)" data-testid="menu-icon" />
                        <i v-else-if="row.color" class="inline-block size-1.5 shrink-0 rounded-full" :style="UtilBoard.dotStyle(row.color)" aria-hidden="true" />
                        <span class="min-w-0 truncate">{{ localizedName(row.node.label, row.node.nameEn) }}</span>
                    </AppMenuLink>
                    <!-- ☆ — 게시판 항목과 메뉴 링크 항목(`PATH` — 예: 불장연구소 「공시 소식」)만. 그룹·외부 링크·앱 화면은 없다(서버 즐겨찾기 규칙과 같다) -->
                    <BoardFavoriteStar
                        v-if="fav.keyOf(row)"
                        size="sm"
                        class="w-6! [&_.pi]:text-[0.6875rem]!"
                        :on="starOn(row)"
                        :name="localizedName(row.node.label, row.node.nameEn)"
                        @toggle="toggleStar(row)"
                    />
                </li>
            </ul>
        </section>
        <!-- 펼치기 단추(A안) — 첫 줄 오른쪽 끝 같은 자리에 고정(접힘·펼침 모두). 칸 높이(위 여백 4 + 칸 2 + 글자 칸 약 35 + 2 + 4)에 맞춘 상자 안 세로 가운데, 왼쪽 구분선 없음 -->
        <!-- 펼치기 단추 상자 — 높이는 바 첫 줄(위 여백 2 + 칸 약 31.5 + 2)에 맞춘 2.25rem, 세로 가운데. 펼쳤을 때는 왼쪽 여백 없음(4px 당겼더니 너무 붙어 0 으로 — 사용자 2026-12-12 「살짝 벌려」), 접힘은 흐림 자리 때문에 4px. 바 높이는 위 메뉴 줄보다 낮게(「그룹 메뉴 바보단 좁아도」 — 칸 위아래 6px) -->
        <div class="flex h-[2.25rem] shrink-0 items-center" :class="gridOpen ? '' : 'pl-1'">
            <button
                type="button"
                class="inline-flex size-6 cursor-pointer items-center justify-center rounded-full border border-hairline bg-card text-muted-color hover:text-color focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
                :aria-expanded="gridOpen"
                :aria-controls="gridId"
                :aria-label="gridOpen ? t('menu.gridCollapse') : t('menu.gridExpand')"
                data-testid="mobile-board-grid-toggle"
                @click="setGridOpen(!gridOpen)"
            >
                <i :class="gridOpen ? 'pi pi-chevron-up' : 'pi pi-chevron-down'" class="text-[0.8125rem]" aria-hidden="true" />
            </button>
        </div>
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

// 뿌리가 둘(붙는 첫 줄 · 지나가는 게시판 영역)이라 받은 속성(`AppTopTabs` 의 `md:hidden` 등)을 둘 다에 붙인다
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
/** 게시판 영역의 접힌 한 줄 바와 그 스크롤 상자 — 지금 보는 게시판 가운데로 끌어오기 */
const { row: boardRow, scroller: boardScroller } = useScrollRowRef();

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
 * 하단 탭(숏컷)에 있는 항목·그룹(홈·아추! …)은 이 줄에서 뺀다 — 커뮤니티 묶음만 남긴다 — 기준은 하단 탭 목록 하나(`useBottomTabs().covers`, 사용자 결정 2026-11-06 — 데스크톱 메뉴는 그대로).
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
/** 칸의 즐겨찾기 열쇠들 — 게시판 `board:<slug>` · 메뉴 링크 항목 `link:<노드 ID>`(담을 수 없는 칸은 빠진다) */
function favKeys(rows: readonly MenuItemRow[]): Set<string> {
    return new Set(rows.flatMap((row) => fav.keyOf(row) ?? []));
}
/** 고른 그룹(격자에 펼칠 그룹)에 든 게시판·링크 항목 — 접힌 즐겨찾기 칸을 이 그룹 것만으로 거른다 */
const pickedKeys = computed(() => favKeys(gridGroups.value.flatMap((group) => group.items)));
/**
 * 접혔을 때 보일 즐겨찾기 칸 — 회원이 담은 게시판·링크 항목 가운데 **고른 그룹 안의 것만**(사용자 2026-12-11 「그룹 메뉴별로 있는 것만」 — 커뮤니티 화면에 불장연구소 게시판이 섞이지 않게).
 * 그 그룹에 담은 게 없거나 담은 게 아예 없으면(비회원·모두 뺀 회원) 빈 목록 — 바는 그룹 칸 전부로 채운다(`barCells`). 기본 즐겨찾기 그룹은 깔지 않는다.
 */
const favCells = computed(() =>
    fav.hasFavorites.value
        ? fav.rowItems.value.filter((row) => {
              const key = fav.keyOf(row);
              return key !== null && pickedKeys.value.has(key);
          })
        : [],
);
/** 펼친 격자 칸 — 고른 그룹 칸 전부(메뉴 차례, 하위 그룹은 평평하게) */
const gridCells = computed(() => gridGroups.value.flatMap((group) => group.items));
/**
 * 접힌 한 줄 바의 칸 — 그 그룹 칸 전부를 **즐겨찾기 먼저**(회원이 정한 차례 — 게시판·링크 항목 함께), 나머지는 메뉴 차례로 잇는다
 * (사용자 2026-12-12 「즐겨찾기 우선이라는 거지 즐겨찾기만 보이라는 게 아니야」 — 즐겨찾기가 없으면 메뉴 차례 그대로). 같은 게시판·항목은 한 번만.
 */
const barCells = computed(() => {
    const inFav = favKeys(favCells.value);
    return [
        ...favCells.value,
        ...gridCells.value.filter((row) => {
            const key = fav.keyOf(row);
            return key === null || !inFav.has(key);
        }),
    ];
});

/** 격자 칸 ☆ 가 켜져 있는가 */
function starOn(row: MenuItemRow): boolean {
    const key = fav.keyOf(row);
    return key !== null && fav.isFavoriteKey(key);
}

/** 격자 칸 ☆ — 담기·빼기(로그인 안내·토스트·반짝임은 `useBoardFavorites`) */
function toggleStar(row: MenuItemRow): void {
    const key = fav.keyOf(row);
    if (key !== null) void fav.toggleKey(key);
}
/** 바의 화면 읽기 이름 — 늘 그 그룹 게시판 전부(즐겨찾기 먼저) */
const barLabel = computed(() => t('menu.gridLabel'));

const visible = computed(() => state.value === 'loading' || state.value === 'error' || tabs.value.length > 0);

/**
 * 게시판 영역 펼침 — 늘 접힌 채(한 줄 바)로 시작한다(사용자 2026-12-10 「기본 접은 상태로」, 시안 2026-12-12 에도 그대로).
 * 브라우저에 기억하지 않는다 — 이번 방문(화면 이동) 동안만 펼친 상태가 이어지고, 새로 들어오면 다시 접힘. 그룹 칸을 눌러도 펼치지 않는다
 */
const gridOpen = useState<boolean>('mobile-board-grid-open', () => false);
function setGridOpen(open: boolean): void {
    gridOpen.value = open;
}

/** 연결 없는 그룹 칸 — 그 그룹을 고르거나 다시 누르면 닫는다(데스크톱 사이드 탭과 같은 `pick`). 게시판 영역은 펼치지 않는다(접힌 바 그대로 — 시안 2026-12-12) */
function pickGroup(key: string): void {
    sidePick.pick(key);
}

/** 연결이 있는 그룹 칸 — 이동한 뒤 그 그룹을 닫지 않고 연다. 격자는 펼치지 않는다(접힘 그대로 — 사용자 2026-12-10 「기본 접은 상태」) */
function openGroup(key: string): void {
    sidePick.open(key);
}

/** 첫 줄 칸 — 활성 칸은 진한 글자 + 밑줄(테마 CSS 가 색을 정한다). 단추는 손가락 포인터. 눌리는 면 가로 최소 32px */
function tabClass(active: boolean): string {
    return [
        'min-w-8 shrink-0 cursor-pointer border-b-2 px-2 py-2.5 text-center focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary',
        // 활성 밑줄은 칸 테두리가 아니라 이름 글자 아래(`app-tab-name`, main.css) — 이름 앞 그림 글자(☕·🔥)는 밑줄 밖(사용자 2026-12-12 「PC 처럼 글자까지만」)
        active ? 'border-transparent font-semibold text-color' : 'border-transparent text-muted-color',
    ].join(' ');
}

// 활성 칸이 화면 밖이면 가운데로 끌어온다(줄만 민다 — `useCenterActive`)
useCenterActive(firstScroller, [activeId, () => tabs.value.length, state]);
// 게시판 바도 지금 보는 게시판을 가운데로 — 바가 새로 그려질 때(처음 · 다른 그룹 · 접기로 돌아올 때)마다 다시
useCenterActive(boardScroller, [activeId, () => barCells.value.map((row) => row.key).join(), gridOpen, showGridArea], { onMount: true });
</script>
