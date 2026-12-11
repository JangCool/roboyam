<template>
    <!-- 하단 탭(모바일) — 홈·아추!·커뮤니티(라운지)·채팅·메뉴 5개(2026-11-12 인기글 뺌 — 모바일 상단 첫 줄에 나온다, 2026-12-11 최신글 → 아추!, 2026-12-12 소모임 → 채팅)(mobile-nav-prefix-style-contract 3절 — 알림은 상단 바의 알림 종, 내 정보는 상단 바 오른쪽 끝 아이콘. 하단 탭에 있는 항목은 모바일 상단 메뉴 줄에서 뺀다 — 목록의 원천은 `useBottomTabs`).
         커뮤니티 탭은 메뉴의 「커뮤니티」 묶음(그 폴더의 「누르면 가는 곳」 = 가젯 페이지 `/p/community`)으로 가고, 그 페이지와 묶음 안 게시판에서 밝다.
         채팅 탭은 불장연구소 실시간 채팅 전체 화면(`/stock?tab=chat`)으로 가고 그 화면에서 밝다(메뉴에 불장연구소가 없으면 탭이 없다). 이름 아래 작은 「● N명」(참여자 수 — 모르거나 0명이면 숨김),
         아이콘 오른쪽 위 빨간 알약 「+N」(이 브라우저가 마지막으로 본 메시지 뒤 새 메시지 수, 99 넘으면 +99 — 채팅 화면에서는 없음). 값은 `useStockChatSummary`(45초 주기 조회 · 공유 상태).
         참여자 수 줄은 칸 높이를 늘리지 않게 이름 줄 아래 빈 곳에 겹쳐 놓는다(absolute — 탭 높이는 다른 칸 그대로).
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
                    v-else-if="tab.key === 'chat'"
                    :to="tab.to"
                    :class="[TAB, 'relative', tab.active ? 'font-semibold text-color' : 'text-muted-color']"
                    :aria-current="tab.active ? 'page' : undefined"
                    :data-testid="`tab-${tab.key}`"
                >
                    <span class="relative flex">
                        <i :class="[tab.icon, 'text-lg']" aria-hidden="true" />
                        <!-- 새 메시지 배지 — 아이콘 오른쪽 위 빨간 알약. 둘레는 바 바탕색 고리로 떼어 놓는다(흰 바 · 다크 모두) -->
                        <span
                            v-if="chatBadge > 0 && !tab.active"
                            class="absolute -top-1.5 left-[calc(100%-0.375rem)] min-w-[1.125rem] rounded-full bg-red-500 px-1 text-center text-[0.5625rem] leading-[0.875rem] font-bold tabular-nums text-white ring-2 ring-surface-0 dark:bg-red-600 dark:ring-surface-900"
                            aria-hidden="true"
                            data-testid="tab-chat-badge"
                            >+{{ chatBadge }}</span
                        >
                    </span>
                    <span class="w-full truncate text-center">{{ tab.label }}</span>
                    <!-- 참여자 수 — 이름 줄 아래 빈 곳(칸 높이를 늘리지 않게 겹쳐 놓는다) -->
                    <span
                        v-if="chatOnline"
                        class="pointer-events-none absolute inset-x-0.5 bottom-px flex items-center justify-center gap-0.5 truncate text-[0.5625rem] leading-none font-normal tabular-nums text-muted-color"
                        aria-hidden="true"
                        data-testid="tab-chat-online"
                    >
                        <span class="size-[0.3125rem] shrink-0 rounded-full bg-green-500" />{{ t('shell.tabChatOnline', { n: chatOnline }) }}
                    </span>
                    <span v-if="chatOnline" class="sr-only">{{ t('shell.tabChatOnlineLabel', { n: chatOnline }) }}</span>
                    <span v-if="chatBadge > 0 && !tab.active" class="sr-only">{{ t('shell.tabChatNewLabel', { n: chatBadgeText }) }}</span>
                </NuxtLink>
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
import UtilStock from '~/utils/util-stock';

const { t } = useI18n();
/** 탭 목록·밝기는 `useBottomTabs` 하나가 정한다 — 모바일 상단 메뉴 줄도 같은 목록을 보고 겹치는 항목을 뺀다 */
const { tabs } = useBottomTabs();
/** 메뉴 탭의 서랍 */
const drawer = useMenuDrawer();
const drawerMounted = ref(drawer.open.value);
watch(drawer.open, (open) => {
    if (open) drawerMounted.value = true;
});

/** 채팅 탭의 참여자 수 · 새 메시지 배지 — 채팅 탭이 있을 때만 주기 조회(모바일 폭 · 창이 보일 때만은 컴포저블이 가린다) */
const chatSummary = useStockChatSummary();
chatSummary.start(() => tabs.value.some((tab) => tab.key === 'chat'));
/** 참여자 수 글자(LIVE CHAT 가젯과 같은 표기) — 모르거나 0명이면 빈 글자(줄을 숨긴다) */
const chatOnline = computed(() => (chatSummary.online.value ? chatSummary.online.value.toLocaleString('en-US') : ''));
/** 배지 숫자 — 0 이면 배지 없음, 99 넘으면 99 */
const chatBadge = computed(() => chatSummary.badge.value);
/** 스크린리더용 새 메시지 수 — 99 를 넘으면 「99+」 */
const chatBadgeText = computed(() => (chatSummary.badgeOver.value ? `${UtilStock.CHAT_BADGE_MAX}+` : String(chatSummary.badge.value)));

const TAB = 'flex w-full flex-col items-center gap-0.5 px-0.5 py-2 text-[0.6875rem] focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary';
</script>
