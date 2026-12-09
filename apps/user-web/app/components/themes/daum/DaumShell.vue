<template>
    <!--
        다음식 데스크톱 셸 — 윗줄(페이지 바탕 위 로고 + 계정 부분, 높이 60) + 메뉴 + 본문 + 푸터. 윗줄은 창 위에 붙지 않는다.
        메뉴 위치(`menuPosition`, 레이아웃이 정한다): TOP(테마 기본값) = 윗줄 아래 흰 메뉴 카드(GNB · 즐겨찾기 줄, `DaumMenuBar`) ·
          LEFT·RIGHT = 메뉴 카드를 빼고 본문 옆에 흰 카드 모양 세로 메뉴(`AppSideMenu` + `shell-card`, 폭 176, 창 위 16px 에 붙고 안에서 스크롤) ·
          TOP_LEFT·TOP_RIGHT = 메뉴 카드(운영자가 고른 상단 띠 그룹) + 세로 메뉴(나머지 그룹) — 나누기는 `UtilMenu.split`.
        로고 옆 메뉴: 운영자가 메뉴 항목마다 「로고 옆에 두기」를 켠 항목 — 로고 옆 서비스 링크 자리의 링크 줄(`AppLogoLinks`, 다음식은 16px — `main.css`). 없으면 줄 없음.
        모바일(md 미만)은 테마 공통 — 기본 상단 바(`AppHeader`, 안쪽 화면이면 숨김)를 그대로 쓰고 이 윗줄·카드는 숨는다. 하단 탭·드로어·상단 탭은 레이아웃이 그린다.
        props·slots 계약은 `ThemeShell.types.ts`. `sideMenu=false`(글쓰기)는 사이드 메뉴만 숨기고 상단 메뉴는 그대로 둔다.
        값(바탕·카드·선·탭 글자색·폭 1264 — PC 실제 1200)은 역할 변수로 읽고 `main.css` 의 다음식 값(`html:is([data-theme='daum'], [data-theme='irobit'])`)이 채운다.
        아이로빗 테마(`irobit`)도 이 셸을 그대로 쓴다(`util-theme.ts` 의 같은 슬롯 로더) — 다른 것은 기본 배치(상단 + 사이드 왼쪽)뿐이다.
        상단 메뉴 폭(`menuWidth`): CONTENT(테마 기본값) = 메뉴 카드가 본문 폭 · FULL = 메뉴 카드가 창 좌우 끝까지 닿는 흰 띠(반경 0), 칸의 시작은 본문 열 왼쪽 끝 그대로.
        메뉴 넘침 표시(`menuOverflow`)는 메뉴 카드·로고 옆 링크 줄에 그대로 전한다(GNB·LNB 는 줄 안 아래 여백에 스크롤 표시를 두어 높이가 그대로다 — 메뉴 카드는 창 위에 붙지 않는다).
    -->
    <AppHeader :class="inner ? 'hidden' : 'md:hidden'" />

    <!-- `site-topbar`: 보기 설정 색상 테마의 로고 줄 바탕·글자(`palettes.css`) — 기본은 페이지 바탕 그대로 -->
    <header class="site-topbar max-md:hidden">
        <div class="mx-auto w-full max-w-[var(--content-max)] px-4">
            <div class="flex h-[60px] items-center gap-1">
                <NuxtLink to="/" class="site-brand flex min-w-0 items-center rounded text-xl font-bold focus-visible:outline-2 focus-visible:outline-primary" :aria-label="t('shell.homeLink', { site: siteLabel })">
                    <SiteBrand />
                </NuxtLink>
                <!-- 서비스 링크 자리(다음 뉴스의 로고 옆 링크) — 로고 옆 메뉴가 있을 때 그 링크 줄(없으면 부품이 그리지 않는다) -->
                <AppLogoLinks :overflow="menuOverflow" class="ml-3" />
                <span class="flex-1" />
                <AppHeaderActions />
            </div>
        </div>
    </header>
    <!--
        메뉴 카드 — 윗줄과 나눠 셸 바로 아래에 둔다(그래야 창 위에 붙을 수 있다). 메뉴 붙이기(`stickyMenu` — 운영자 설정 > 테마 기본, 아이로빗 기본 켜짐)면
        본문을 내릴 때 윗줄(로고·알림)은 위로 사라지고 이 카드가 창 맨 위에 붙는다(바탕은 페이지 바탕 — 본문 폭 카드 양옆으로 글이 비치지 않게).
        화면 전체 폭이면 본문 폭 상자 밖에 두고, 칸 정렬은 메뉴 카드 안에서 본문 폭으로 맞춘다.
    -->
    <div v-if="hasBar" ref="menuWrap" class="max-md:hidden" :class="stickyMenu ? 'sticky top-0 z-20 bg-page' : ''" data-testid="daum-menu-wrap">
        <div v-if="!fullBar" class="mx-auto w-full max-w-[var(--content-max)] px-4">
            <DaumMenuBar :overflow="menuOverflow" :side-tabs="sideTabs" :compact="compact" :bold="menuBold" />
        </div>
        <DaumMenuBar v-else full :overflow="menuOverflow" :side-tabs="sideTabs" :compact="compact" :bold="menuBold" />
    </div>
    <!-- 헤더 아래 띠(공지 띠 등) + 본문 — 한 상자로 묶는다: 넓은 본문 화면의 바깥 사이드 메뉴가 공지 띠 윗선부터 선다 -->
    <div class="group/shellbody relative flex flex-1 flex-col" :style="bodyStyle">
        <slot name="after-header" />

        <div class="mx-auto flex w-full max-w-[var(--content-max)] flex-1 items-start" :class="side ? 'md:gap-4 md:px-4' : ''" :style="bodyStyle">
            <!-- 사이드 메뉴(데스크톱, 사이드 위치일 때만) — 흰 카드. 본문 첫 줄과 높이를 맞추고, 아래도 본문처럼 24px 띄운다(메뉴가 길어도 푸터에 붙지 않게, 사용자 2026-12-01).
                 넓은 본문 화면(`wide` — 주식 시세판)은 창이 넉넉하면(1880px 이상) 본문 상자 밖 빈 영역에 띄워 시세판 폭·자리를 그대로 둔다(사용자 2026-12-08), 그보다 좁으면 본문 옆(보통 자리) -->
            <AppSideMenu v-if="side" :side="side" :picked-only="sideTabs" card-class="shell-card py-2" class="my-6" :class="wide ? 'min-[1880px]:hidden!' : ''" />
            <main id="main-content" class="min-w-0 flex-1 px-4 py-4 md:py-6" :class="side ? 'md:px-0' : ''">
                <slot />
            </main>
        </div>

        <!-- 넓은 본문 화면의 바깥 사이드 메뉴(창 1880px 이상) — 본문 상자 바로 바깥(시세판과 16px), 윗선은 공지 띠(있으면 `pt-2` — 띠의 위 여백) 또는 본문 첫 카드(`pt-6`) -->
        <div
            v-if="side && wide"
            class="absolute inset-y-0 hidden w-44 pt-6 min-[1880px]:block group-has-[.site-notice-bar]/shellbody:pt-2"
            :class="side === 'RIGHT' ? 'left-1/2' : 'right-1/2'"
            :style="side === 'RIGHT' ? { marginLeft: 'calc(var(--content-max) / 2)' } : { marginRight: 'calc(var(--content-max) / 2)' }"
            data-testid="side-menu-outside"
        >
            <AppSideMenu :side="side" :picked-only="sideTabs" card-class="shell-card py-2" class="mb-6" />
        </div>
    </div>

    <!-- 푸터 — 모바일에도 보인다(사용자 요청 2026-11-06, 통신판매업자 정보 포함). 모바일 안쪽 화면(글 보기·글쓰기)은 셸 막대처럼 숨긴다 -->
    <AppFooter :class="inner ? 'max-md:hidden' : ''" />
</template>

<script setup lang="ts">
import type { ThemeShellProps } from '~/components/themes/ThemeShell.types';
import UtilMenuPosition from '~/utils/util-menu-position';

interface Props extends ThemeShellProps {}
const props = withDefaults(defineProps<Props>(), { inner: false, sideMenu: true });

const { t } = useI18n();
const { siteLabel } = useSiteName();

const route = useRoute();
/** 넓은 본문 화면(`definePageMeta({ wide: true })` — 주식 시세판) */
const wide = computed(() => route.meta.wide === true);
/** 사이드 메뉴의 쪽 — 상단 위치이거나 페이지가 메뉴를 껐으면 null */
const side = computed(() => (props.sideMenu ? UtilMenuPosition.sideOf(props.menuPosition) : null));
/** 상단 메뉴 카드가 있는 배치인가 */
const hasBar = computed(() => UtilMenuPosition.hasBar(props.menuPosition));
/** 메뉴 카드를 창 좌우 끝까지 늘리는가 */
const fullBar = computed(() => props.menuWidth === 'FULL');
/**
 * 메뉴 모양(운영자 설정 > 테마 기본, `useMenuStyle`) — 사이드 그룹을 첫 줄 탭으로 골라 보기(`pickSideGroups`) ·
 * 메뉴 카드 한 단계 작게(`compactBar`) · 본문을 내리면 메뉴 카드를 창 위에 붙이기(`stickyMenu`, 윗줄은 사라진다)
 */
const { pickSideGroups, compactBar: compact, stickyMenu, menuBold } = useMenuStyle();
/**
 * 사이드 그룹 탭 — 설정이 「골라 보기」이고 상단 막대와 사이드가 함께 있는 배치일 때만.
 * 탭은 상단 메뉴의 일부라 페이지가 사이드 메뉴를 꺼도(`sideMenu=false` — 글쓰기·주식) 그대로 둔다 — 배치(`menuPosition`)로만 판단한다
 */
const sideTabs = computed(() => pickSideGroups.value && hasBar.value && UtilMenuPosition.sideOf(props.menuPosition) !== null);
/**
 * 메뉴 카드가 붙을 때 사이드 메뉴가 그 아래에 붙도록 붙는 머리 높이(`--shell-header-h`, `main.css` 의 `.side-menu`)를 카드 높이로 채운다 —
 * 높이는 실제 카드를 재서 쓴다 — 둘째 줄(하위 메뉴)이 없는 화면(주식 등)은 첫 줄만이라, 정해 둔 값을 쓰면 붙은 카드와 사이드 메뉴·주식 양옆 칸 사이가 벌어졌다(사용자 2026-12-09).
 * 재기 전(서버 그리기)에는 둘째 줄까지 있는 값: 작은 카드 = 첫 줄 56 + 선 1 + 둘째 줄 46 = 103px, 보통 = 70 + 1 + 55 = 126px(`DaumMenuBar` 의 줄 높이). 붙지 않으면 테마 값(0) 그대로.
 */
const menuWrap = ref<HTMLElement | null>(null);
const menuH = ref(0);
let menuObserver: ResizeObserver | null = null;
watch(menuWrap, (el) => {
    menuObserver?.disconnect();
    menuObserver = null;
    menuH.value = 0;
    if (!el || typeof ResizeObserver === 'undefined') return;
    menuObserver = new ResizeObserver(() => {
        menuH.value = el.offsetHeight;
    });
    menuObserver.observe(el);
});
onBeforeUnmount(() => menuObserver?.disconnect());
const bodyStyle = computed(() => (stickyMenu.value && hasBar.value ? { '--shell-header-h': menuH.value > 0 ? `${menuH.value}px` : compact.value ? '103px' : '126px' } : undefined));
</script>
