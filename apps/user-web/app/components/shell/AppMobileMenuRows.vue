<template>
    <!--
        모바일 메뉴 + 즐겨찾기 두 줄(운영자 설정 「모바일 상단 메뉴」 `MENU` > 테마 기본 — 아이로빗 기본) — 운영자가 고른 「모바일 탭」 대신 데스크톱 메뉴와 같은 구조로 그린다.
          첫 줄: 최상위 항목(인기글·공지 … — 하단 탭에 있는 홈·최신글·커뮤니티·소모임 등은 뺀다, `useBottomTabs`)은 링크, 사이드 몫 그룹(커뮤니티·소모임 …)은 이름 칸 — 데스크톱 첫 줄과 같다. 구분선(`divider`)도 데스크톱처럼 긋는다.
            그룹 칸은 「누르면 가는 곳」(`group.path`)이 있으면 그곳으로 가는 링크(간 뒤 그 그룹을 연다), 없으면 그 그룹을 고르는 단추(다시 누르면 닫는다) — 고른 그룹이 아래 격자에 펼쳐진다.
          둘째 줄 = 즐겨찾기 줄(`docs/features/board-favorites-contract.md`): 회원이 담은 게시판(☆, 회원이 정한 차례) — 없으면(비회원·모두 뺀 회원) 기본 즐겨찾기 그룹(사이트 테마 메뉴 설정 `barGroupIds` — 메뉴 위치와 무관, 서버 기본 목록과 같은 규칙)의 게시판. 방금 담은 칸은 맨 앞에서 약 1초 노랗게.
            예전의 「그룹을 누르면 둘째 줄이 그 그룹 칸으로 바뀌기」와 메뉴 설명 줄은 없앴다(게시판 즐겨찾기 계약 「세션 정리 결정」).
          그 아래 게시판 격자(모바일만): **지금 고른 그룹 하나**(데스크톱 사이드와 같은 `useSideGroupPick` — 누른 그룹, 아니면 지금 화면이 든 그룹·그룹 화면)의 소제목 + 3열 칸(이름·색 점·☆, 사용자 2026-12-01).
            고른 그룹도 없고 지금 화면이 어느 그룹에도 들지 않으면(홈·인기글·공지 …) 격자와 손잡이 줄을 그리지 않는다 — 즐겨찾기 줄만. 즐겨찾기 없는 회원에게만 격자 위에 안내 「☆ 를 누르면 …」.
          손잡이 줄(격자가 있을 때만): 가운데 「게시판 접기 ▲ / 게시판 펼치기 ▼」(이 브라우저에 기억 — 처음은 펼침, 그룹 칸을 누르면 펼친다), 오른쪽 「즐겨찾기 편집」(즐겨찾기가 있을 때만 — 아래 시트 `AppSheet` + `BoardFavoriteEditList`).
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

        <!-- 둘째 줄 — 즐겨찾기(없으면 기본 즐겨찾기 그룹). 첫 줄과의 사이에 머리카락 선 -->
        <AppScrollRow v-if="fav.rowItems.value.length" ref="secondRow" mode="ARROWS" touch class="app-top-tabs-sub border-t border-hairline" scroller-class="flex items-center whitespace-nowrap px-2">
            <ul class="m-0 flex list-none items-center p-0" :aria-label="t('menu.favRowLabel')" data-testid="mobile-menu-favorites" :data-default="fav.showingDefault.value ? 'true' : undefined">
                <li v-for="row in fav.rowItems.value" :key="row.key">
                    <AppMenuLink
                        :node="row.node"
                        :data-active="row.active ? 'true' : undefined"
                        :class="[subClass(row.active), flashing(row) ? 'bg-amber-100 dark:bg-amber-400/25' : 'bg-transparent']"
                        :aria-current="row.active ? 'page' : undefined"
                    >
                        <i v-if="row.color" class="inline-block size-1.5 shrink-0 rounded-full" :style="UtilBoard.dotStyle(row.color)" aria-hidden="true" />
                        <AppMenuItemLabel :node="row.node" compact />
                    </AppMenuLink>
                </li>
            </ul>
        </AppScrollRow>
    </nav>

    <!-- 게시판 격자 + 손잡이 줄 — 붙지 않는 형제(본문과 함께 지나간다) -->
    <div v-if="showGridArea" v-bind="$attrs" class="border-b border-surface bg-surface-0 text-sm dark:bg-surface-900" data-testid="mobile-board-grid">
        <section v-if="hasGrid" v-show="gridOpen" :id="gridId" :aria-label="t('menu.gridLabel')" class="px-3 pb-1 pt-2">
            <p v-if="fav.showGuide.value" class="m-0 mb-2 rounded-md bg-surface-100 px-3 py-2 text-xs text-muted-color dark:bg-surface-800" data-testid="mobile-favorites-guide">{{ t('menu.favGuide') }}</p>
            <div v-for="group in gridGroups" :key="group.key" class="mb-2">
                <h2 class="m-0 px-1 pb-1 pt-1.5 text-xs font-semibold text-muted-color">
                    <AppMenuGroupLabel v-if="group.group" :group="group.group" />
                    <template v-else>{{ localizedName(group.title, group.titleEn) }}</template>
                </h2>
                <!-- 칸 사이 세로 구분선 — ☆ 가 다음 칸 이름에 붙어 한 칸처럼 보이지 않게(사용자 2026-12-01). 줄 끝 칸(3n)은 선 없음.
                     선 양옆 보이는 여백을 같게(약 12px): ☆ 단추(28px)의 아이콘 둘레 여백 ~8px + 칸 오른쪽 4px = 칸 왼쪽 12px -->
                <ul class="m-0 grid list-none grid-cols-3 p-0">
                    <li v-for="row in group.items" :key="row.key" class="my-0.5 flex min-w-0 items-center border-r border-hairline pl-3 pr-1 [&:nth-child(3n)]:border-r-0">
                        <AppMenuLink
                            :node="row.node"
                            :data-active="row.active ? 'true' : undefined"
                            :aria-current="row.active ? 'page' : undefined"
                            class="flex min-w-0 flex-1 items-center gap-1 rounded py-2 text-[0.8125rem] focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                            :class="row.active ? 'font-semibold text-color' : 'text-muted-color'"
                        >
                            <i v-if="row.color" class="inline-block size-1.5 shrink-0 rounded-full" :style="UtilBoard.dotStyle(row.color)" aria-hidden="true" />
                            <span class="truncate">{{ localizedName(row.node.label, row.node.nameEn) }}</span>
                        </AppMenuLink>
                        <BoardFavoriteStar
                            v-if="row.node.board"
                            size="sm"
                            :on="fav.isFavorite(row.node.board.slug)"
                            :name="localizedName(row.node.label, row.node.nameEn)"
                            @toggle="fav.toggle(row.node.board.slug)"
                        />
                    </li>
                </ul>
            </div>
        </section>

        <!-- 손잡이 줄 — 가운데 접기/펼치기, 오른쪽 즐겨찾기 편집 -->
        <div class="relative flex h-9 items-center justify-center" :class="hasGrid && gridOpen ? 'border-t border-hairline' : ''">
            <button
                v-if="hasGrid"
                type="button"
                class="inline-flex h-full cursor-pointer items-center gap-1 px-3 text-xs text-muted-color focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                :aria-expanded="gridOpen"
                :aria-controls="gridId"
                data-testid="mobile-board-grid-toggle"
                @click="setGridOpen(!gridOpen)"
            >
                {{ gridOpen ? t('menu.gridCollapse') : t('menu.gridExpand') }}
                <i :class="gridOpen ? 'pi pi-chevron-up' : 'pi pi-chevron-down'" class="text-[0.625rem]" aria-hidden="true" />
            </button>
            <button
                v-if="fav.hasFavorites.value"
                type="button"
                class="absolute right-1 top-0 inline-flex h-full cursor-pointer items-center px-2 text-xs text-muted-color focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                data-testid="mobile-favorites-edit"
                @click="editOpen = true"
            >
                {{ t('menu.favEdit') }}
            </button>
        </div>
    </div>

    <AppSheet v-model:visible="editOpen" :title="t('menu.favEdit')" :description="t('menu.favEditHint')">
        <BoardFavoriteEditList @done="editOpen = false" />
    </AppSheet>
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
const GRID_OPEN_KEY = 'irobit:mobile-board-grid-open';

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
/** 공지 띠가 켜져 있으면 첫 줄에서 공지 칸을 뺀다(띠의 「공지」로 들어간다, 사용자 결정 2026-11-12) */
const noticeInBar = useNoticeInBar();
/** 두 줄(`AppScrollRow`)과 그 안의 스크롤 상자 — 활성 칸 가운데로 끌어오기가 쓴다 */
const { row: firstRow, scroller: firstScroller } = useScrollRowRef();
const { row: secondRow, scroller: secondScroller } = useScrollRowRef();

/** 그룹의 구분선 — 메뉴 트리에서 같은 ID 의 최상위 그룹을 찾는다 */
function groupDivider(key: string): MenuDivider | null {
    return nodes.value.find((node) => node.id === key)?.divider ?? null;
}

/** 홈 항목 — 하단 탭에 있어도 첫 줄 맨 왼쪽(공지 앞)에 남긴다(사용자 결정 2026-11-12) */
function isHome(node: MenuItemRow['node']): boolean {
    return node.type === 'BUILTIN' && node.key === 'HOME';
}

/** 하단 탭에 있는 그룹(소모임 …)은 첫 줄·격자에서 뺀다 — 커뮤니티 묶음은 남긴다(사용자 결정 2026-11-12) */
function keepGroup(group: MenuGroupNode | null): boolean {
    return !(group && inBottomTabs(group) && !isCommunity(group));
}

/**
 * 첫 줄 — 최상위 항목(그룹 밖 항목)과 사이드 몫 그룹 이름을 메뉴 트리 차례대로(2026-11-12 — 예전엔 항목 먼저). 상단 띠 몫 그룹은 첫 줄에 두지 않는다(데스크톱과 같게).
 * 하단 탭(숏컷)에 있는 항목·그룹(최신글·소모임 …)은 이 줄에서 뺀다 — 홈(맨 왼쪽)과 커뮤니티 묶음(트리 차례대로 홈 오른쪽)은 남긴다(사용자 결정 2026-11-12) — 기준은 하단 탭 목록 하나(`useBottomTabs().covers`, 사용자 결정 2026-11-06 — 데스크톱 메뉴는 그대로)
 */
const tabs = computed<FirstTab[]>(() => {
    const items = allBar.value
        .filter((section) => section.title === null)
        .flatMap<FirstTab>((section) =>
            section.entries.flatMap<FirstTab>((entry) =>
                entry.kind === 'item' && !noticeInBar.hidden(entry.row.node) && (isHome(entry.row.node) || !inBottomTabs(entry.row.node)) ? [{ kind: 'item', key: entry.key, row: entry.row, divider: entry.row.node.divider ?? null }] : [],
            ),
        );
    const groups = sidePick.groups.value
        .filter((section) => keepGroup(section.group))
        .map<FirstTab>((section) => ({ kind: 'group', key: section.key, group: section.group, title: section.title ?? '', titleEn: section.titleEn, divider: groupDivider(section.key) }));
    // 메뉴 관리의 트리 차례 그대로 섞어 놓는다 — 항목을 앞에 모으지 않는다(사용자 결정 2026-11-12 「홈 옆에 팁·강좌·사용기」 — 데스크톱 막대와 같은 규칙)
    const order = new Map(nodes.value.map((node, index) => [node.id, index]));
    // 홈을 맨 앞에, 그 뒤는 트리 차례 — 홈 · 인기글 · 커뮤니티 · 팁·강좌·사용기 …(사용자 2026-11-12 「커뮤니티 인기글 위치 바꿔」)
    const at = (tab: FirstTab) => {
        if (tab.kind === 'item' && isHome(tab.row.node)) return -1;
        return order.get(tab.kind === 'item' ? tab.row.node.id : tab.key) ?? Number.MAX_SAFE_INTEGER;
    };
    return [...items, ...groups].sort((a, b) => at(a) - at(b));
});

/**
 * 첫 줄에서 밑줄을 그을 칸 하나(같은 줄에서 밑줄은 하나만 — 데스크톱과 같다) — 고른 그룹 → 지금 있는 곳이 든 사이드 그룹 → 지금 있는 최상위 항목.
 * 예: 홈에서 「커뮤니티」를 누르면 밑줄이 홈에서 커뮤니티로 옮겨 간다.
 */
const underlineKey = computed<string | null>(
    () => sidePick.picked.value ?? sidePick.activeKey.value ?? tabs.value.find((tab) => tab.kind === 'item' && tab.row.here)?.key ?? null,
);

/**
 * 격자 — **고른 그룹 하나**의 소제목 + 모든 칸(하위 그룹은 평평하게 편다, 접힘 무시, 사용자 2026-12-01 「커뮤니티를 누르면 커뮤니티 게시판만」).
 * 고른 그룹은 `useSideGroupPick`(누른 그룹, 아니면 지금 화면이 든 그룹·그룹 화면 — 하단 탭 「커뮤니티」로 커뮤니티 화면에 가도 그 그룹). 기본 즐겨찾기 그룹·하단 탭 그룹은 격자에 없다.
 * 고른 그룹이 없으면(홈·인기글·공지 …) 빈 목록 — 격자와 손잡이 줄을 그리지 않는다(사용자 결정 2026-12-01).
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
/** 격자·손잡이 줄(접기·즐겨찾기 편집)을 그리는가 — 고른 그룹의 격자가 있을 때만 */
const showGridArea = computed(() => visible.value && hasGrid.value);

const visible = computed(() => state.value === 'loading' || state.value === 'error' || tabs.value.length > 0 || fav.rowItems.value.length > 0);

/** 격자 펼침 — 이 브라우저에 기억(처음은 펼침). 저장이 막혀 있어도 이번 방문 동안은 메모리에서 쓴다 */
const gridOpen = useState<boolean>('mobile-board-grid-open', () => {
    try {
        return window.localStorage.getItem(GRID_OPEN_KEY) !== '0';
    } catch {
        return true;
    }
});
function setGridOpen(open: boolean): void {
    gridOpen.value = open;
    try {
        window.localStorage.setItem(GRID_OPEN_KEY, open ? '1' : '0');
    } catch {
        /* 사생활 보호 모드 등 — 이번 방문 동안은 메모리에서 쓴다 */
    }
}

/** 연결 없는 그룹 칸 — 그 그룹을 고르거나(격자를 펼친다) 다시 누르면 닫는다(데스크톱 사이드 탭과 같은 `pick`) */
function pickGroup(key: string): void {
    sidePick.pick(key);
    if (sidePick.picked.value === key && !gridOpen.value) setGridOpen(true);
}

/** 연결이 있는 그룹 칸 — 이동한 뒤 그 그룹을 닫지 않고 열고 격자를 펼친다 */
function openGroup(key: string): void {
    sidePick.open(key);
    if (!gridOpen.value) setGridOpen(true);
}

/** 즐겨찾기 편집 시트 */
const editOpen = ref(false);

/** 방금 담아 반짝이는 칸인가 */
function flashing(row: MenuItemRow): boolean {
    return fav.flashSlug.value !== null && row.node.board?.slug === fav.flashSlug.value;
}

/** 첫 줄 칸 — 활성 칸은 진한 글자 + 밑줄(테마 CSS 가 색을 정한다). 단추는 손가락 포인터. 눌리는 면 가로 최소 32px */
function tabClass(active: boolean): string {
    return [
        'min-w-8 shrink-0 cursor-pointer border-b-2 px-2 py-2.5 text-center focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary',
        active ? 'border-primary font-semibold text-color' : 'border-transparent text-muted-color',
    ].join(' ');
}

/** 둘째 줄 칸 — 작은 글자, 활성은 진하게. 반짝임 바탕이 천천히 사라진다 */
function subClass(active: boolean): string {
    return [
        'flex shrink-0 items-center gap-1 rounded px-2 py-2 text-[0.8125rem] transition-colors duration-700 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary',
        active ? 'font-semibold text-color' : 'text-muted-color',
    ].join(' ');
}

// 활성 칸이 화면 밖이면 가운데로 끌어온다(줄만 민다 — `useCenterActive`)
useCenterActive(firstScroller, [activeId, () => tabs.value.length, state]);
useCenterActive(secondScroller, [activeId, () => fav.rowItems.value.length]);
// 방금 담은 게시판은 줄 맨 앞에 들어가므로 줄을 맨 앞으로 민다(반짝임이 보이게)
watch(fav.flashSlug, (slug) => {
    if (slug) secondScroller.value?.scrollTo({ left: 0, behavior: 'smooth' });
});
</script>
