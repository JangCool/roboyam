<template>
    <!--
        차분한 자리 채움 배너 — 광고 배너 가젯의 「대신 보일 내용」 `QUIET`(ad-gadget-fallback-contract · 사용자 2026-12-04 「광고 하기 전까지 자리 채움용, 너무 휑해 보여서 — 튀지 않게, 바탕은 하얀색」).
        가젯 카드와 같은 흰 바탕·테두리 + 옅은 점 무늬 + 선으로 그린 작은 로봇 + 흐린 사이트 이름·한 줄 소개. 누를 곳도 「광고」 표시도 없는 장식이라 읽기 도구에는 감춘다.
        모양은 부모 `GadgetAdFallback` 의 크기 컨테이너로 고른다 — 띠(기본, 한 줄: 로봇 · 이름 · 소개) · 상자(높이 9rem 이상 · 3:1 이하, 가운데 세로).
    -->
    <div class="quiet-banner relative flex size-full items-center justify-center overflow-hidden rounded-(--gadget-card-radius)" aria-hidden="true" data-testid="gadget-quiet-banner">
        <span class="quiet-banner-body relative">
            <svg class="quiet-banner-robot" viewBox="0 0 64 64" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" focusable="false">
                <path d="M32 6v8" />
                <circle cx="32" cy="5" r="2.5" />
                <rect x="12" y="14" width="40" height="30" rx="9" />
                <circle cx="24" cy="28" r="3.3" fill="currentColor" stroke="none" />
                <circle cx="40" cy="28" r="3.3" fill="currentColor" stroke="none" />
                <path d="M26 36.5c3.5 2.5 8.5 2.5 12 0" />
                <path d="M12 26H7v8h5M52 26h5v8h-5" />
                <path d="M22 44v6h20v-6M18 58l4-8M46 58l-4-8" />
            </svg>
            <span class="quiet-banner-text">
                <span class="quiet-banner-name">{{ siteLabel }}</span>
                <span class="quiet-banner-tagline">{{ tagline }}</span>
            </span>
        </span>
    </div>
</template>

<script setup lang="ts">
const { t } = useI18n();
const { siteLabel } = useSiteName();
const { tagline: siteTagline } = useSiteTagline();
/** 한 줄 소개 — 사이트 설정의 슬로건, 비었으면 사이트 소개 배너와 같은 기본 문구 */
const tagline = computed(() => siteTagline.value?.trim() || t('ad.fallbackAboutTagline'));
</script>

<style scoped>
/*
 * 가젯 카드와 같은 바탕·테두리(`--gadget-card-bg`·`--gadget-card-border`) — 페이지 바탕과 구분되고 주변 카드와 나란하다.
 * 그림·글자는 주 색상을 회색 면에 조금만 섞은 옅은 회청색 — 다크도 같은 섞기라 눈에 띄지 않는다.
 */
.quiet-banner {
    --quiet-ink: color-mix(in srgb, var(--p-primary-color) 22%, var(--p-surface-300));
    background: var(--gadget-card-bg, var(--p-content-background));
    border: 1px solid var(--gadget-card-border, var(--p-content-border-color));
    color: var(--quiet-ink);
}
html[data-color-scheme='dark'] .quiet-banner {
    --quiet-ink: color-mix(in srgb, var(--p-primary-color) 22%, var(--p-surface-600));
}
.quiet-banner::before {
    content: '';
    position: absolute;
    inset: 0;
    background-image: radial-gradient(color-mix(in srgb, var(--quiet-ink) 45%, transparent) 1px, transparent 1.2px);
    background-size: 16px 16px;
    pointer-events: none;
}

/* 띠(기본) — 로봇 · 이름 · 소개 한 줄 */
.quiet-banner-body {
    display: flex;
    min-width: 0;
    max-width: 100%;
    align-items: center;
    gap: 0.75rem;
    padding: 0 1.25rem;
}
.quiet-banner-robot {
    width: auto;
    height: min(2.5rem, 60cqh);
    flex-shrink: 0;
}
.quiet-banner-text {
    display: flex;
    min-width: 0;
    align-items: baseline;
    gap: 0.75rem;
}
.quiet-banner-name {
    flex-shrink: 0;
    font-size: 0.9375rem;
    font-weight: 700;
    letter-spacing: 0.32em;
    text-transform: uppercase;
    line-height: 1.2;
    color: color-mix(in srgb, var(--quiet-ink) 82%, var(--p-surface-500));
}
.quiet-banner-tagline {
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
    font-size: 0.75rem;
}

/* 상자 칸(높이 9rem 이상 · 가로:세로 3:1 이하) — 가운데 세로 */
@container (min-height: 9rem) and (max-aspect-ratio: 3 / 1) {
    .quiet-banner-body {
        flex-direction: column;
        gap: 0.75rem;
        text-align: center;
    }
    .quiet-banner-robot {
        height: min(4rem, 30cqh);
    }
    .quiet-banner-text {
        flex-direction: column;
        align-items: center;
        gap: 0.375rem;
    }
    .quiet-banner-name {
        /* 글자 사이 간격이 오른쪽에 남아 가운데에서 비켜나지 않게 */
        padding-left: 0.32em;
    }
    .quiet-banner-tagline {
        white-space: normal;
        text-overflow: clip;
    }
}
</style>
