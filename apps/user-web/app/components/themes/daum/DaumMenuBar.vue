<template>
    <!--
        다음식 메뉴 카드(데스크톱 전용) — 흰 카드 안에 두 줄.
          GNB(높이 70): 최상위 항목(홈·공동구매 …)은 링크 탭. 사이드 그룹 탭(`sideTabs`, 운영자 설정 「사이드 그룹」 `PICK`)을 누르면 그 그룹만 오른쪽 사이드에 보인다(`useSideGroupPick` — 사이드 칸과 같은 상태).
            운영자가 그 폴더에 「누르면 가는 곳」을 골랐으면(`group.path`) 탭은 링크다 — 그곳으로 가고, 간 뒤에도 그 그룹을 연다(`useAfterMenuNavigate`).
            상단 띠 몫 그룹은 첫 줄에 탭을 두지 않는다(지금 배치 규칙 `UtilMenu.split`).
          즐겨찾기 줄(높이 55, `docs/features/board-favorites-contract.md`): 회원이 담은 게시판·메뉴 링크 항목(☆, 회원이 정한 차례 — 링크 항목은 메뉴 항목의 이름·아이콘/점 그대로) — 없으면(비회원·모두 뺀 회원) 기본 즐겨찾기 그룹(사이트 테마 메뉴 설정 `barGroupIds` — 메뉴 위치와 무관, 서버 기본 목록과 같은 규칙)의 게시판.
            지금 줄과 같은 글자 칸(알약·「즐겨찾기」 글자 없음), 주제 게시판 색 점, 지금 보는 게시판 강조, 넘치면 옆으로 민다. 방금 담은 칸은 맨 앞에서 약 1초 노랗게 반짝인다.
            내 즐겨찾기를 보일 때만 줄 맨 앞에 작은 채운 별(14px, amber — 기본 즐겨찾기 그룹일 때는 없다. 모바일은 표시 없음).
            줄 오른쪽: 즐겨찾기 없는 회원에게만 안내 「☆ 를 누르면 …」 · 즐겨찾기가 있으면 작은 「≡ 편집」 단추(누르면 줄 아래 작은 창 — PrimeVue `Popover`, `BoardFavoriteEditList`).
          예전의 「그룹 이름 + 칸」(INLINE)·그룹 탭으로 둘째 줄 바꾸기(TABS)·메뉴 설명 줄은 없앴다(게시판 즐겨찾기 계약 「세션 정리 결정」). 데스크톱에는 게시판 격자가 없다.
          모양 값(`sideTabs`·`compact`·`bold`)은 셸이 `useMenuStyle` 로 해석해 넘긴다 — 이 부품은 테마 선언을 읽지 않는다.
        항목·그룹 이름의 글자 색·굵게·배지는 다른 메뉴와 같은 `AppMenuItemLabel`(GNB 밑줄은 이름 글자에만, 배지 밑에는 긋지 않는다). 메뉴 글자 굵기는 테마 메뉴 설정 「메뉴 글자 기본 굵게」(`bold` — 셸이 `useMenuStyle().menuBold` 로 넘긴다, V187 · 다음 테마만 기본 켬)가 정한다:
          켜면 칸이 모두 굵게(700)이고 이름은 `keep-weight` 로 그 굵기를 그대로 받는다. 끄면 얇게(400)이고, 메뉴에 「굵게」를 고른 항목만 굵게(600) 보인다(사용자 2026-11-11).
        활성 탭(검정 + 글자 폭 2px 밑줄)은 지금 있는 곳 기준 — 최상위 항목이면 그 탭, 사이드 그룹 안이면 그 그룹 탭.
        메뉴 구성·활성 판정·로딩/오류는 다른 메뉴와 같은 `useMenuItems('bar')` 다(섞인 배치면 상단 띠 그룹만, 로고 옆 항목(`logoOrder`)은 GNB 에 없다 — `UtilMenu.split`). 로딩·오류 안내는 사이드가 없을 때만 여기서 그린다. 넘치면 옆으로 밀고 활성 칸을 가운데로 끌어온다. 모바일은 테마 공통 셸이 맡는다(md 미만에서 숨는다).
        넘칠 때의 표시(`overflow`)는 줄마다 공통 `AppScrollRow` 가 그린다. 칸(높이 40)이 줄 가운데에 놓여 줄 안 아래 여백(GNB 15px — 활성 밑줄 아래로도 13px, 둘째 줄 7.5px)이 남으므로
        얇은 스크롤은 그 여백 안 바닥 7px(`--scroll-reserve`)에 그려 줄 높이(70·55)가 그대로다. 화살표 단추는 카드 바탕(`--card-bg`)에서 사라진다.
        `full`(상단 메뉴 폭 「화면 전체」): 카드가 창 폭 흰 띠가 되고(반경 0 — `main.css` 의 `.shell-card[data-menu-width='FULL']`) 두 줄 사이 선도 창 폭이다. 칸은 줄마다 본문 폭 상자 안에 두어 본문 폭일 때와 같은 자리에서 시작한다.
    -->
    <nav :aria-label="t('menu.navLabel')" class="daum-menu shell-card max-md:hidden" :data-menu-width="full ? 'FULL' : undefined" data-testid="daum-menu" data-cache-area="menu.public">
        <div v-if="showGnb" :class="rowClass">
            <AppScrollRow ref="gnbRow" :mode="overflow" :scroller-class="`flex ${compact ? 'h-[56px]' : 'h-[70px]'} items-center whitespace-nowrap px-1.5`">
                <AppMenuBarState v-if="ownsState" :state="state" :loading="loading" class="px-3" @reload="reload" />

                <ul v-if="showEntries" class="m-0 flex list-none items-center p-0">
                    <!-- 사이드 그룹 탭(`sideTabs`, 아이로빗) — 최상위 항목과 메뉴 관리 차례대로 섞어 놓고(`orderStyle`), 누르면 그 그룹만 사이드 칸에 보인다(다시 누르면 닫는다) -->
                    <li
                        v-for="group in sideTabs ? sidePick.groups.value : []"
                        :key="`side-${group.key}`"
                        :class="UtilMenu.dividerClass(group.group?.divider)"
                        :style="orderStyle(group.key)"
                    >
                        <!-- 그룹에 「누르면 가는 곳」이 있으면 탭은 링크 — 그곳으로 가고, 간 뒤에도 이 그룹을 사이드 칸에 연다 -->
                        <AppMenuLink
                            v-if="group.group?.path"
                            :node="{ path: group.group.path, newTab: group.group.newTab === true, extra: group.group.extra ?? null }"
                            :class="gnbClass(group.key === underlineKey)"
                            :data-active="group.key === underlineKey ? 'true' : undefined"
                            :data-testid="`daum-menu-side-${group.key}`"
                            @click="afterNavigate(group.group, () => sidePick.open(group.key))"
                        >
                            <AppMenuItemLabel v-if="group.group" :keep-weight="bold" :node="group.group" :name-class="gnbLabelClass(group.key === underlineKey)" />
                            <span v-else :class="gnbLabelClass(group.key === underlineKey)">{{ localizedName(group.title ?? '', group.titleEn) }}</span>
                        </AppMenuLink>
                        <button
                            v-else
                            type="button"
                            class="cursor-pointer"
                            :class="gnbClass(group.key === underlineKey)"
                            :data-active="group.key === underlineKey ? 'true' : undefined"
                            :aria-expanded="group.key === sidePick.picked.value"
                            :data-testid="`daum-menu-side-${group.key}`"
                            @click="sidePick.pick(group.key)"
                        >
                            <AppMenuItemLabel v-if="group.group" :keep-weight="bold" :node="group.group" :name-class="gnbLabelClass(group.key === underlineKey)" />
                            <span v-else :class="gnbLabelClass(group.key === underlineKey)">{{ localizedName(group.title ?? '', group.titleEn) }}</span>
                        </button>
                    </li>
                    <!-- 최상위 항목 — 칸 옆 구분선(운영자가 메뉴 구성에서 정한다 — 예: 공동구매 왼쪽) -->
                    <li v-for="tab in tabs" :key="tab.key" :class="UtilMenu.dividerClass(tab.row.node.divider)" :style="orderStyle(tab.key)">
                        <AppMenuLink :node="tab.row.node" :class="gnbClass(tab.key === underlineKey)" :data-active="tab.key === underlineKey ? 'true' : undefined" :aria-current="tab.row.active ? 'page' : undefined">
                            <TablerIcon v-if="tab.row.icon" :name="tab.row.icon" class="inline-block size-3.5 shrink-0" :style="UtilBoard.textStyle(tab.row.color)" data-testid="menu-icon" />
                            <i v-else-if="tab.row.color" class="inline-block size-2 shrink-0 rounded-full" :style="UtilBoard.dotStyle(tab.row.color)" aria-hidden="true" data-testid="menu-dot-color" />
                            <AppMenuItemLabel :keep-weight="bold" :node="tab.row.node" :name-class="gnbLabelClass(tab.key === underlineKey)" />
                        </AppMenuLink>
                    </li>
                </ul>
            </AppScrollRow>
        </div>

        <!-- 즐겨찾기 줄 — 첫 줄이 있으면 사이에 머리카락 선 -->
        <div v-if="showFavRow" :class="showGnb ? 'border-t border-hairline' : ''">
            <div class="flex items-center" :class="rowClass">
                <AppScrollRow ref="favRow" :mode="overflow" class="min-w-0 flex-1" :scroller-class="`flex ${compact ? 'h-[46px]' : 'h-[55px]'} items-center whitespace-nowrap px-1.5`">
                    <!-- 내 즐겨찾기를 보일 때만 맨 앞에 작은 채운 별(기본 즐겨찾기 그룹일 때는 없다, 사용자 결정 2026-12-01) -->
                    <i
                        v-if="!fav.showingDefault.value"
                        class="pi pi-star-fill shrink-0 pl-3 pr-0.5 text-[14px] text-amber-500"
                        role="img"
                        :aria-label="t('menu.favMark')"
                        data-testid="daum-menu-favorites-mark"
                    />
                    <ul class="m-0 flex list-none items-center p-0" :aria-label="t('menu.favRowLabel')" data-testid="daum-menu-favorites" :data-default="fav.showingDefault.value ? 'true' : undefined">
                        <li v-for="row in fav.rowItems.value" :key="row.key">
                            <AppMenuLink
                                :node="row.node"
                                :class="[lnbClass(row.active), flashing(row) ? 'bg-amber-100 dark:bg-amber-400/25' : 'bg-transparent']"
                                :data-active="row.active ? 'true' : undefined"
                                :aria-current="row.active ? 'page' : undefined"
                            >
                                <TablerIcon v-if="row.icon" :name="row.icon" class="inline-block size-3.5 shrink-0" :style="UtilBoard.textStyle(row.color)" data-testid="menu-icon" />
                                <i v-else-if="row.color" class="inline-block size-2 shrink-0 rounded-full" :style="UtilBoard.dotStyle(row.color)" aria-hidden="true" data-testid="menu-dot-color" />
                                <AppMenuItemLabel :keep-weight="bold" :node="row.node" />
                            </AppMenuLink>
                        </li>
                    </ul>
                </AppScrollRow>
                <!-- 즐겨찾기 없는 회원에게만 — ☆ 로 이 줄이 내 즐겨찾기로 바뀐다 -->
                <p v-if="fav.showGuide.value" class="m-0 shrink-0 truncate pl-3 pr-4 text-xs text-muted-color" data-testid="daum-menu-favorites-guide">{{ t('menu.favGuide') }}</p>
                <!-- 즐겨찾기가 있을 때만 — 줄 오른쪽 끝 작은 「≡ 편집」(누르면 줄 아래 작은 창) -->
                <button
                    v-else-if="fav.hasFavorites.value"
                    type="button"
                    class="mr-2 inline-flex h-7 shrink-0 cursor-pointer items-center gap-1 rounded px-2 text-xs text-muted-color hover:text-color focus-visible:outline-2 focus-visible:outline-primary"
                    :aria-label="t('menu.favEdit')"
                    aria-haspopup="dialog"
                    :aria-expanded="editOpen"
                    data-testid="daum-menu-favorites-edit"
                    @click="toggleEdit"
                >
                    <i class="pi pi-bars text-[0.6875rem]" aria-hidden="true" />
                    <span>{{ t('menu.favEditShort') }}</span>
                </button>
            </div>
        </div>

        <!-- 즐겨찾기 편집 작은 창 — 바깥 누름·Esc 로 닫는 것은 Popover 가 맡는다 -->
        <Popover ref="editPopover" :pt="{ content: { class: 'p-0!' } }" @show="editOpen = true" @hide="editOpen = false">
            <div class="w-80 max-w-[calc(100vw-2rem)]">
                <BoardFavoriteEditList heading @done="editPopover?.hide()" />
            </div>
        </Popover>
    </nav>
</template>

<script setup lang="ts">
import type { MenuBarSection, MenuItemRow } from '~/utils/util-menu';
import type { MenuOverflow } from '~/utils/util-menu-position';
import UtilBoard from '~/utils/util-board';
import UtilMenu from '~/utils/util-menu';

/** GNB 탭 하나 — 최상위 항목(링크) */
interface GnbTab {
    key: string;
    row: MenuItemRow;
}

/** PrimeVue `Popover` 의 여닫기 */
interface PopoverHandle {
    toggle: (event: Event, target?: HTMLElement) => void;
    hide: () => void;
}

interface Props {
    /** 창 좌우 끝까지 닿는 흰 띠로 그리는가(상단 메뉴 폭 「화면 전체」) — 아니면 본문 폭 카드 */
    full?: boolean;
    /** 줄이 넘칠 때의 표시(운영자 설정 > 테마 기본, 셸이 넘긴다) — 얇은 스크롤 · 양끝 화살표 단추 */
    overflow?: MenuOverflow;
    /** 사이드 몫 그룹을 첫 줄 탭으로 올리고 누른 그룹만 사이드 칸에 보이는가(운영자 설정 「사이드 그룹」 `PICK` > 테마 기본, 섞인 배치일 때만 셸이 켠다) */
    sideTabs?: boolean;
    /**
     * 한 단계 작게(운영자 설정 「상단 메뉴 크기」 `COMPACT` > 테마 기본): GNB 줄 56·탭 36·15px·좌우 14 / 둘째 줄 46·칸 32·14px·좌우 12.
     * 칸이 줄 가운데라 아래 여백(GNB 10 — 활성 밑줄 아래로도 8, 둘째 줄 7)이 남아 얇은 스크롤 예약 자리(7px)와 겹치지 않는다.
     */
    compact?: boolean;
    /** 메뉴 글자 기본 굵게(테마 메뉴 설정 `menuBold`, 셸이 넘긴다) — 켜면 GNB·둘째 줄 칸이 굵게(700), 끄면 얇게(400)이고 「굵게」를 고른 항목만 굵다 */
    bold?: boolean;
}
const props = withDefaults(defineProps<Props>(), { full: false, overflow: 'SCROLLBAR', sideTabs: false, compact: false, bold: false });

/** 사이드 그룹 고르기 — 사이드 칸(`AppSideMenu`)과 같은 상태 */
const sidePick = useSideGroupPick();
/** 연결이 있는 그룹 탭 — 이동한 뒤 그 그룹을 연다 */
const { afterNavigate } = useAfterMenuNavigate();
/** 게시판 즐겨찾기 — 둘째 줄의 칸·안내·편집(모바일 줄·제목 옆 ☆ 와 같은 상태) */
const fav = useBoardFavorites();

const { t } = useI18n();

/** 줄(GNB·즐겨찾기 줄) 안쪽 상자 — 화면 전체 폭이면 본문 폭 상자(셸 머리와 같은 `max-w` + 좌우 1rem)로 칸 시작을 본문 열에 맞춘다 */
const rowClass = computed(() => (props.full ? 'mx-auto w-full max-w-[var(--content-max)] px-4' : ''));
const { bar, state, ownsState, activeId, loading, reload } = useMenuItems('bar');
// 메뉴 이름은 운영자가 만든 동적 이름이다 — `label`(한국어)과 선택 영문명 `nameEn` 을 지금 언어로 고른다
const { localizedName } = useLocalizedName();
/** GNB·즐겨찾기 줄(`AppScrollRow`)과 그 안의 스크롤 상자 — 활성 칸 가운데로 끌어오기가 쓴다 */
const { row: gnbRow, scroller: gnbScroller } = useScrollRowRef();
const { row: favRow, scroller: favScroller } = useScrollRowRef();

/** 칸을 그릴 수 있는가 — 받는 중·빈 메뉴는 상태 자리만 */
const showEntries = computed(() => state.value !== 'loading' && state.value !== 'empty');

/** 제목 있는 구역(최상위 그룹)인가 */
function isGroup(section: MenuBarSection): boolean {
    return section.title !== null;
}

/** 공지 띠가 켜져 있으면 첫 줄에서 공지 칸을 뺀다(띠의 「공지」로 들어간다, 사용자 결정 2026-11-12) */
const noticeInBar = useNoticeInBar();
/** GNB 탭 — 제목 없는 구역(최상위 항목)의 항목마다 탭 하나. 상단 띠 몫 그룹은 탭을 두지 않는다 */
const tabs = computed<GnbTab[]>(() =>
    bar.value.flatMap<GnbTab>((section) =>
        isGroup(section) ? [] : section.entries.flatMap<GnbTab>((entry) => (entry.kind === 'item' && !noticeInBar.hidden(entry.row.node) ? [{ key: entry.key, row: entry.row }] : [])),
    ),
);

/** 첫 줄 칸의 차례 — 최상위 항목·사이드 그룹 탭을 메뉴 트리 차례 그대로 섞는다(사용자 결정 2026-10-29: 차례의 주인은 메뉴 관리) */
const { nodes: menuNodes } = useMenu();
const topOrder = computed(() => new Map(menuNodes.value.map((node, index) => [node.id, index])));
function orderStyle(key: string): { order: number } {
    return { order: topOrder.value.get(key) ?? 0 };
}

/** 첫 줄(GNB)을 그리는가 — 최상위 항목도 사이드 그룹 탭도 없으면(모두 로고 옆 등) 첫 줄 없이 둘째 줄만. 상태 안내(받는 중·오류)는 첫 줄이 맡는다 */
const showGnb = computed(() => tabs.value.length > 0 || (props.sideTabs && sidePick.groups.value.length > 0) || (ownsState.value && !showEntries.value));

/** 즐겨찾기 줄을 그리는가 — 메뉴를 받았고 놓을 칸이 있거나 안내가 있을 때. 주식 화면(불장연구소)에서는 그리지 않는다(사용자 2026-12-08) */
const { stockArea } = useShellChrome();
const showFavRow = computed(() => !stockArea.value && showEntries.value && (fav.rowItems.value.length > 0 || fav.showGuide.value));

/** 지금 있는 곳 최상위 항목 탭 */
const activeTabKey = computed<string | null>(() => tabs.value.find((tab) => tab.row.here)?.key ?? null);

/**
 * 첫 줄에서 밑줄을 그을 칸 하나(사용자 결정 2026-10-28 — 같은 줄에서 밑줄은 하나만) — 사이드 그룹 탭이 있으면 고른 그룹 → 지금 있는 곳이 든 사이드 그룹, 그다음 활성 탭.
 * 예: 홈에서 「소모임」을 누르면 밑줄이 홈에서 소모임으로 옮겨 간다.
 */
const underlineKey = computed<string | null>(() => (props.sideTabs ? (sidePick.picked.value ?? sidePick.activeKey.value) : null) ?? activeTabKey.value);

/** 방금 담아 반짝이는 칸인가 */
function flashing(row: MenuItemRow): boolean {
    return fav.flashKey.value !== null && fav.keyOf(row) === fav.flashKey.value;
}

/** 즐겨찾기 편집 작은 창 */
const editPopover = ref<PopoverHandle | null>(null);
const editOpen = ref(false);
function toggleEdit(event: Event): void {
    editPopover.value?.toggle(event, event.currentTarget as HTMLElement);
}

/** 칸 글자 굵기 — 메뉴 글자 기본 굵게(`bold`)면 700, 아니면 400 */
const weightClass = computed(() => (props.bold ? 'font-bold' : 'font-normal'));

/** GNB 탭 — 17px · 좌우 18px · 줄 높이 40(굵기는 `weightClass`). 활성·고른 탭은 진한 글자 */
function gnbClass(strong: boolean): string {
    return [
        props.compact
            ? 'flex h-9 shrink-0 items-center gap-1.5 px-3.5 text-[0.9375rem] leading-9 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary'
            : 'flex h-10 shrink-0 items-center gap-1.5 px-[18px] text-[17px] leading-10 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary',
        weightClass.value,
        strong ? 'text-tab-active' : 'text-tab hover:text-tab-active',
    ].join(' ');
}

/** GNB 탭 글자 — 활성이면 글자 폭만큼의 2px 밑줄(글자 아래) */
function gnbLabelClass(active: boolean): string {
    return active ? 'relative after:absolute after:inset-x-0 after:-bottom-0.5 after:h-0.5 after:bg-tab-active' : '';
}

/** 둘째 줄 칸 — 16px · 좌우 16px(굵기는 `weightClass`). 활성은 본문 글자색. 반짝임 바탕이 천천히 사라진다 */
function lnbClass(active: boolean): string {
    return [
        props.compact
            ? 'flex h-8 shrink-0 items-center gap-1.5 rounded px-3 text-sm transition-colors duration-700 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary'
            : 'flex h-10 shrink-0 items-center gap-1.5 rounded px-4 text-base transition-colors duration-700 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary',
        weightClass.value,
        active ? 'text-subtab-active' : 'text-subtab hover:text-subtab-active',
    ].join(' ');
}

// 활성 칸이 화면 밖이면 가운데로 끌어온다(`AppTopMenu` 와 같은 방식) — GNB 는 활성 탭, 둘째 줄은 활성 게시판
useCenterActive(gnbScroller, [activeTabKey, state], { onMount: true });
useCenterActive(favScroller, [activeId, () => fav.rowItems.value.length], { onMount: true });
// 방금 담은 항목은 줄 맨 앞에 들어가므로 줄을 맨 앞으로 민다(반짝임이 보이게)
watch(fav.flashKey, (key) => {
    if (key) favScroller.value?.scrollTo({ left: 0, behavior: 'smooth' });
});
</script>
