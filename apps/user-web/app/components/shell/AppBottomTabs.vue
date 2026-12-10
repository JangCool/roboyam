<template>
    <!-- 하단 탭(모바일) — 홈·아추!·커뮤니티(라운지)·소모임·메뉴 5개 고정(2026-11-12 인기글 뺌 — 모바일 상단 첫 줄에 나온다, 2026-12-11 최신글 → 아추!)(mobile-nav-prefix-style-contract 3절 — 알림은 상단 바의 알림 종, 내 정보는 상단 바 오른쪽 끝 아이콘. 하단 탭에 있는 항목은 모바일 상단 메뉴 줄에서 뺀다 — 목록의 원천은 `useBottomTabs`).
         소모임 탭은 `/groups` 로 시작하는 모든 주소(목록·내 소모임·상세·관리)에서 밝다. 커뮤니티 탭은 메뉴의 「커뮤니티」 묶음(그 폴더의 「누르면 가는 곳」 = 가젯 페이지 `/p/community`)으로 가고, 그 페이지와 묶음 안 게시판에서 밝다.
         메뉴 탭은 주소를 옮기지 않고 오른쪽 서랍(`AppMenuDrawer`)을 연다(사용자 2026-11-12 — 전엔 `/menu` 화면). 서랍이 열려 있으면 밝다.
         글자는 조금 작게(11px), 길면 말줄임 — 360px 폭에서 칸마다 72px -->
    <nav :aria-label="t('shell.bottomTabs')" class="sticky bottom-0 z-30 border-t border-surface bg-surface-0 pb-[env(safe-area-inset-bottom)] dark:bg-surface-900">
        <ul class="m-0 flex list-none justify-around p-0">
            <li v-for="tab in tabs" :key="tab.key" class="min-w-0 flex-1">
                <button
                    v-if="tab.key === 'menu'"
                    type="button"
                    :class="[TAB, drawer.open.value || tab.active ? 'font-semibold text-color' : 'text-muted-color']"
                    :aria-expanded="drawer.open.value"
                    aria-haspopup="dialog"
                    :data-testid="`tab-${tab.key}`"
                    @click="drawer.toggle()"
                >
                    <i :class="[tab.icon, 'text-lg']" aria-hidden="true" />
                    <span class="w-full truncate text-center">{{ tab.label }}</span>
                </button>
                <NuxtLink
                    v-else
                    :to="tab.to"
                    :class="[TAB, tab.active ? 'font-semibold text-color' : 'text-muted-color']"
                    :aria-current="tab.active ? 'page' : undefined"
                    :data-testid="`tab-${tab.key}`"
                >
                    <!-- 인기글 불꽃(Tabler — 가젯 제목 아이콘과 같은 세트). 크기는 PrimeIcons 글자(`text-lg`)와 같은 1.125rem -->
                    <TablerIcon v-if="tab.icon === 'flame'" name="flame" class="block size-[1.125rem]" />
                    <i v-else :class="[tab.icon, 'text-lg']" aria-hidden="true" />
                    <span class="w-full truncate text-center">{{ tab.label }}</span>
                </NuxtLink>
            </li>
        </ul>
        <!-- 서랍(PrimeVue Drawer + 메뉴 본문)은 처음 열 때 받는다 — 한 번 열린 뒤에는 닫는 애니메이션을 위해 그대로 둔다 -->
        <LazyAppMenuDrawer v-if="drawerMounted" />
    </nav>
</template>

<script setup lang="ts">
const { t } = useI18n();
/** 탭 목록·밝기는 `useBottomTabs` 하나가 정한다 — 모바일 상단 메뉴 줄도 같은 목록을 보고 겹치는 항목을 뺀다 */
const { tabs } = useBottomTabs();
/** 메뉴 탭의 서랍 */
const drawer = useMenuDrawer();
const drawerMounted = ref(drawer.open.value);
watch(drawer.open, (open) => {
    if (open) drawerMounted.value = true;
});

const TAB = 'flex w-full flex-col items-center gap-0.5 px-0.5 py-2 text-[0.6875rem] focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary';
</script>
