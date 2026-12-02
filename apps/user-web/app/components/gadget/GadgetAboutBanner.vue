<template>
    <!--
        사이트 소개 배너 — 광고 배너 가젯의 「대신 보일 내용」 기본(`ABOUT`, ad-gadget-fallback-contract · 사용자 2026-12-02 「사이트 소개로 가게 하는 이미지」).
        그림 파일이 아니라 컴포넌트로 그린다(선명 · 칸에 맞춰 · 다크 모드): 사이트 로고·이름(`SiteBrand` — 상단 바와 같은 로고 규칙) + 한 줄 소개(사이트 설정의 슬로건 `useSiteTagline`, 없으면 기본 문구)
          + 「사이트 소개 보기 ›」 알약. 전체가 `/about` 링크 하나(이름은 `aria-label`). 「광고」 표시 없음.
        바탕은 주 색상(라이트) · 주 색상을 섞은 어두운 면(다크) — 늘 어두운 면이라 로고는 어두운 바탕용 그림(`--brand-logo-*`). 장식은 점 무늬와 작은 로봇 선 그림(읽지 않음)뿐.
        모양은 놓인 칸(부모 `GadgetAdFallback` 의 크기 컨테이너)으로: 기본 한 줄(띠 — 로고·소개 왼쪽, 알약 오른쪽) · 높이 9rem 이상이고 3:1 이하면 세로 가운데(상자) · 폭 24rem 미만 띠는 알약을 「›」 동그라미로.
    -->
    <NuxtLink
        to="/about"
        class="about-banner relative flex size-full overflow-hidden rounded-(--gadget-card-radius) focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
        :aria-label="t('ad.fallbackAboutLink', { site: siteLabel })"
        data-testid="gadget-about-banner"
    >
        <!-- 작은 로봇(장식) -->
        <svg class="about-banner-robot" viewBox="0 0 64 64" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false">
            <path d="M32 6v8" />
            <circle cx="32" cy="5" r="2.5" />
            <rect x="12" y="14" width="40" height="30" rx="9" />
            <circle cx="24" cy="28" r="3.5" fill="currentColor" stroke="none" />
            <circle cx="40" cy="28" r="3.5" fill="currentColor" stroke="none" />
            <path d="M26 36.5c3.5 2.5 8.5 2.5 12 0" />
            <path d="M12 26H7v8h5M52 26h5v8h-5" />
            <path d="M22 44v6h20v-6M18 58l4-8M46 58l-4-8" />
        </svg>
        <span class="about-banner-body relative">
            <span class="about-banner-text">
                <span class="about-banner-brand"><SiteBrand class="max-w-full" /></span>
                <span class="about-banner-tagline">{{ tagline }}</span>
            </span>
            <span class="about-banner-cta">
                <span class="about-banner-cta-label chip-label">{{ t('ad.fallbackAboutCta') }}</span>
                <span class="about-banner-cta-arrow" aria-hidden="true">›</span>
            </span>
        </span>
    </NuxtLink>
</template>

<script setup lang="ts">
const { t } = useI18n();
const { siteLabel } = useSiteName();
const { tagline: siteTagline } = useSiteTagline();
/** 한 줄 소개 — 사이트 설정의 슬로건, 비었으면 기본 문구 */
const tagline = computed(() => siteTagline.value?.trim() || t('ad.fallbackAboutTagline'));
</script>

<style scoped>
/*
 * 색은 PrimeVue 주 색상 토큰(`--p-primary-color`·`--p-primary-contrast-color`)과 surface 토큰을 섞는다 — 다크(`html[data-color-scheme='dark']`)는 주 색상을 어두운 면에 섞어 눈부시지 않게.
 * 놓인 칸의 크기는 부모 `GadgetAdFallback` 의 크기 컨테이너(`container-type: size`)로 읽는다.
 */
.about-banner {
    --brand-logo-light: none;
    --brand-logo-dark: block;
    background: var(--p-primary-color);
    color: var(--p-primary-contrast-color);
}
html[data-color-scheme='dark'] .about-banner {
    background: color-mix(in srgb, var(--p-primary-color) 26%, var(--p-surface-900));
    color: var(--p-surface-0);
}
/* 점 무늬 — 오른쪽에서 왼쪽으로 옅어진다 */
.about-banner::before {
    content: '';
    position: absolute;
    inset: 0;
    background-image: radial-gradient(color-mix(in srgb, currentColor 24%, transparent) 1px, transparent 1.6px);
    background-size: 14px 14px;
    mask-image: linear-gradient(to left, #000, transparent 65%);
    pointer-events: none;
}
.about-banner-robot {
    position: absolute;
    right: 5%;
    bottom: -22%;
    height: min(9rem, 130cqh);
    width: auto;
    opacity: 0.2;
    transform: rotate(-8deg);
    pointer-events: none;
}

/* 띠(기본) — 로고·소개 왼쪽 · 알약 오른쪽 */
.about-banner-body {
    display: flex;
    flex: 1 1 auto;
    min-width: 0;
    align-items: center;
    gap: 1rem;
    padding: 0 1.25rem;
}
.about-banner-text {
    display: flex;
    flex: 1 1 auto;
    min-width: 0;
    flex-direction: column;
    gap: 0.25rem;
}
.about-banner-brand {
    display: flex;
    min-width: 0;
    font-size: 1.0625rem;
    font-weight: 800;
    letter-spacing: 0.04em;
    line-height: 1.2;
}
.about-banner-tagline {
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
    font-size: 0.8125rem;
    opacity: 0.88;
}
.about-banner-cta {
    display: inline-flex;
    flex-shrink: 0;
    /* 글자 + 화살표 — 같은 기준선(components.md 2-4) */
    align-items: baseline;
    justify-content: center;
    gap: 0.25rem;
    border: 1px solid color-mix(in srgb, currentColor 45%, transparent);
    border-radius: 9999px;
    padding: 0.4375rem 0.875rem;
    background: color-mix(in srgb, currentColor 10%, transparent);
    font-size: 0.8125rem;
    font-weight: 600;
    line-height: 1;
    white-space: nowrap;
    transition: background-color 0.15s ease;
}
.about-banner:hover .about-banner-cta,
.about-banner:focus-visible .about-banner-cta {
    background: color-mix(in srgb, currentColor 22%, transparent);
}
.about-banner-cta-arrow {
    font-size: 1rem;
    line-height: 1;
}

/* 좁은 띠 — 알약은 「›」 동그라미만(글자는 링크 이름에 있다) */
@container (max-width: 24rem) {
    .about-banner-body {
        gap: 0.75rem;
        padding: 0 1rem;
    }
    .about-banner-cta {
        width: 2rem;
        height: 2rem;
        padding: 0;
        align-items: center;
    }
    .about-banner-cta-label {
        display: none;
    }
}

/* 상자 칸(높이 9rem 이상 · 가로:세로 3:1 이하) — 세로 가운데 */
@container (min-height: 9rem) and (max-aspect-ratio: 3 / 1) {
    .about-banner-body {
        flex-direction: column;
        justify-content: center;
        gap: 0.875rem;
        padding: 1.25rem;
        text-align: center;
    }
    .about-banner-text {
        flex: 0 1 auto;
        align-items: center;
        gap: 0.5rem;
        max-width: 100%;
    }
    .about-banner-brand {
        justify-content: center;
        font-size: 1.375rem;
    }
    .about-banner-brand :deep(img) {
        height: 2.5rem;
    }
    .about-banner-tagline {
        display: -webkit-box;
        -webkit-box-orient: vertical;
        -webkit-line-clamp: 2;
        white-space: normal;
        font-size: 0.875rem;
        line-height: 1.5;
    }
    .about-banner-cta {
        width: auto;
        height: auto;
        padding: 0.5rem 1rem;
        align-items: baseline;
    }
    .about-banner-cta-label {
        display: inline;
    }
    .about-banner-robot {
        right: -4%;
        bottom: -8%;
        height: min(8rem, 45cqh);
    }
}

@media (prefers-reduced-motion: reduce) {
    .about-banner-cta {
        transition: none;
    }
}
</style>
