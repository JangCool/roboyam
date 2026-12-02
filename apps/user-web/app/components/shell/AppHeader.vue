<template>
    <!-- 상단 바 — 모바일: 로고 · 로고 옆 메뉴 · 야간 모드 · 알림 종 · 내 정보 아이콘(오른쪽 끝, 로그인 전엔 「로그인」 단추만), 데스크톱: 로고 · 로고 옆 메뉴 · 야간 모드 · 알림 종 · 쪽지 아이콘 · 로그인·가입 또는 계정 메뉴.
         로고: 모바일도 로고 전체(아이콘 포함) — 관리자 「모바일 상단에서 로고 캐릭터 숨기기」가 켜져 있으면 모바일에서만 글자 부분(`SiteBrand` 의 `mobileHeader`, menu-logo-side-contract).
         로고 옆 메뉴: 운영자가 메뉴 항목마다 「로고 옆에 두기」를 켠 항목(`AppLogoLinks` — 없으면 안 그린다). 모바일은 테마와 무관하게 이 바 하나라 여기서 늘 그리고,
           데스크톱은 이 바를 쓰는 기본 테마 셸에서만 보인다(다음식·네이버식은 데스크톱에서 이 바를 숨기고 자기 윗줄에 같은 부품을 둔다). 넘치면 가로로 민다 — 오른쪽 아이콘이 먼저 자리를 잡고 링크 줄이 줄어든다.
         헤더 검색 돋보기는 없앴다(2026-12-02 — `AppHeaderActions`).
         모바일 오른쪽 끝(mobile-nav-prefix-style-contract 3절, 2026-11-11): 햄버거(☰)·서랍을 없애고 그 자리에 내 정보(`/me`) 아이콘 — 동그라미 안 사람 아이콘. 메뉴는 하단 탭 「메뉴」의 전체 화면(`/menu`)이 맡는다.
         알림 종은 모바일에도 있다(사용자 요청 2026-11-06). 쪽지 아이콘은 데스크톱에만 — 모바일은 내 정보의 "쪽지함" 줄로 들어간다 (design 01-shell 6). 데스크톱은 바뀌지 않았다.
         오른쪽 계정 부분은 테마 셸들이 같이 쓰는 `AppHeaderActions` 다. 모바일 상단 바는 테마와 무관하게 이것 하나다(`themes.md`) -->
    <header class="app-nav sticky top-0 z-30 border-b">
        <div class="mx-auto flex h-12 w-full max-w-[var(--content-max)] items-center gap-1 px-2 max-md:h-[54px] md:px-4">
            <NuxtLink to="/" class="site-brand flex min-w-0 items-center rounded px-1 text-base font-bold tracking-wider focus-visible:outline-2 focus-visible:outline-primary max-md:min-h-10 max-md:min-w-8 md:px-0" :aria-label="t('shell.homeLink', { site: siteLabel })"><SiteBrand mobile-header /></NuxtLink>

            <!-- 로고 옆 메뉴 — 줄이 모자라면 이것이 가장 먼저 줄어든다(`shrink-[1000]` — 로고 그림·오른쪽 아이콘보다 먼저, 안에서는 가로 밀기) -->
            <AppLogoLinks :overflow="linksOverflow" on-bar class="shrink-[1000] md:ml-3" />

            <span class="flex-1" />

            <AppHeaderActions />

            <!-- 내 정보(모바일, 로그인한 사람만) — 다른 상단 아이콘(검색·야간 모드·알림 종)과 같은 맨 아이콘. 옅은 동그라미 바탕은 내 정보 화면에 있을 때만(선택 표시 — 사용자 결정 2026-11-12).
                 로그인 전에는 `AppHeaderActions` 의 「로그인」 단추만 -->
            <NuxtLink
                v-if="loaded && user"
                to="/me"
                class="flex size-10 shrink-0 items-center justify-center rounded-full hover:bg-surface-100 focus-visible:outline-2 focus-visible:outline-primary md:hidden dark:hover:bg-surface-800"
                :aria-label="t('shell.myInfo')"
                :aria-current="onMe ? 'page' : undefined"
                data-testid="header-me"
            >
                <span class="grid size-[1.625rem] place-items-center rounded-full" :class="onMe ? 'header-me-on' : ''" aria-hidden="true"><i class="pi pi-user text-lg" /></span>
            </NuxtLink>
        </div>
    </header>
</template>

<script setup lang="ts">
import type { MenuOverflow } from '~/utils/util-menu-position';

interface Props {
    /** 로고 옆 메뉴 줄이 넘칠 때의 표시(데스크톱 — 기본 테마 셸이 운영자 설정 > 테마 기본 값을 넘긴다). 모바일은 손가락 밀기만이라 쓰지 않는다 */
    linksOverflow?: MenuOverflow;
}
withDefaults(defineProps<Props>(), { linksOverflow: 'SCROLLBAR' });

const { t } = useI18n();
const route = useRoute();
const { siteLabel } = useSiteName();
const { user, loaded } = useAuth();
/** 내 정보 묶음 화면에 있는가 */
const onMe = computed(() => route.path === '/me' || route.path.startsWith('/me/'));
</script>

<style scoped>
/*
 * 모바일: 오른쪽 단추(야간 모드·알림 종 또는 로그인·내 정보)가 먼저 자리를 잡고, 로고 옆 메뉴가 먼저 줄어든 뒤 로고 그림은 남는 폭까지만 줄어든다(높이는 그대로, 비율은 `object-contain`).
 * 로고 부품(`SiteBrand`)이 정한 최대 폭이 남는 폭보다 커도 단추와 겹치지 않는다
 */
@media (max-width: 767.98px) {
    .site-brand :deep(img) {
        flex-shrink: 1;
        min-width: 0;
    }
}

/* 내 정보 선택 표시 — 내 정보 화면에서만 옅은 동그라미 바탕. 상단 바(`.app-nav`)가 주 색 바탕이라 바의 글자색(`--nav-fg` = 지금 글자색)으로 칠한다(주 색으로 칠하면 바탕에 묻힌다) */
.header-me-on {
    background: color-mix(in srgb, currentColor 18%, transparent);
}
</style>
