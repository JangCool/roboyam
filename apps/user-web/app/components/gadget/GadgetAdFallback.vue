<template>
    <!--
        광고 배너 가젯(`AD`)에 보일 광고가 없을 때 대신 보일 내용(ad-gadget-fallback-contract) — 「광고」 표시를 붙이지 않는다.
          · `ABOUT` 사이트 소개 배너(`GadgetAboutBanner`) · `QUIET` 차분한 자리 채움 배너(`GadgetQuietBanner` — 흰 바탕, 누를 수 없음) · `IMAGE` 운영자가 올린 그림 · `TEXT` 안내 문구 한 줄 · `POST` 서버가 고른 글 하나(띠 칸 = 제목 한 줄, 상자 칸 = 사진 + 제목)
          · 누르면 갈 곳: 사이트 안 경로는 `NuxtLink`, https 주소는 새 탭(`noopener`), 없으면 누를 수 없다.
        **칸 높이 그대로**: 격자 칸 높이는 배치의 행 수 그대로다(`UtilGadgetGrid.boxHeight`). 그래서 내용은 칸을 꽉 채우는 겹(`absolute inset-0`)에 그리고
          재는 높이는 최소 높이 받침(`sizer` — 띠 4.5rem · 상자 11rem, 한 열은 배너 비율)만 세게 한다 — 칸이 정한 높이보다 줄지도, 내용 때문에 늘지도 않는다.
        **칸 모양**: 겹이 크기 컨테이너(`container-type: size`)라 안쪽이 칸의 실제 높이·비율로 한 줄(띠)·세로(상자)를 고른다(scoped CSS `@container` — 높이 9rem 이상이고 가로:세로 3:1 이하면 상자).
    -->
    <div class="relative flex min-w-0 flex-1 flex-col" data-grid-fill data-testid="gadget-ad-fallback" :data-fallback-kind="fallback.kind">
        <span class="block" :style="sizerStyle" aria-hidden="true" />
        <div class="ad-fallback-box absolute inset-0">
            <GadgetAboutBanner v-if="fallback.kind === 'ABOUT'" />
            <GadgetQuietBanner v-else-if="fallback.kind === 'QUIET'" />

            <template v-else-if="fallback.kind === 'IMAGE'">
                <NuxtLink v-if="fallback.href && !external" :to="fallback.href" :aria-label="t('ad.fallbackImageLink')" :class="linkClass">
                    <img :src="fallback.imageUrl" alt="" class="size-full object-cover" loading="lazy" decoding="async" />
                </NuxtLink>
                <a v-else-if="fallback.href" :href="fallback.href" target="_blank" rel="noopener" :aria-label="`${t('ad.fallbackImageLink')} (${t('ad.newTab')})`" :class="linkClass">
                    <img :src="fallback.imageUrl" alt="" class="size-full object-cover" loading="lazy" decoding="async" />
                </a>
                <div v-else :class="boxClass">
                    <img :src="fallback.imageUrl" alt="" class="size-full object-cover" loading="lazy" decoding="async" />
                </div>
            </template>

            <template v-else-if="fallback.kind === 'TEXT'">
                <NuxtLink v-if="fallback.href && !external" :to="fallback.href" :class="[linkClass, textClass]">
                    <i class="pi pi-megaphone shrink-0 text-sm text-primary" aria-hidden="true" /><span class="min-w-0 line-clamp-2 break-words">{{ fallback.text }}</span>
                </NuxtLink>
                <a v-else-if="fallback.href" :href="fallback.href" target="_blank" rel="noopener" :class="[linkClass, textClass]">
                    <i class="pi pi-megaphone shrink-0 text-sm text-primary" aria-hidden="true" /><span class="min-w-0 line-clamp-2 break-words">{{ fallback.text }}</span>
                    <span class="sr-only">({{ t('ad.newTab') }})</span>
                </a>
                <p v-else :class="[boxClass, textClass, 'm-0']">
                    <i class="pi pi-megaphone shrink-0 text-sm text-primary" aria-hidden="true" /><span class="min-w-0 line-clamp-2 break-words">{{ fallback.text }}</span>
                </p>
            </template>

            <NuxtLink v-else-if="fallback.kind === 'POST'" :to="`/posts/${fallback.post.id}`" :class="[linkClass, 'ad-fallback-post bg-card']">
                <span v-if="fallback.post.imageUrl" class="ad-fallback-post-photo shrink-0 overflow-hidden rounded-md bg-surface-100 dark:bg-surface-800">
                    <img :src="fallback.post.imageUrl" alt="" class="size-full object-cover" loading="lazy" decoding="async" />
                </span>
                <span class="ad-fallback-post-text flex min-w-0 flex-col gap-0.5">
                    <span class="text-xs text-muted-color">{{ t(fallback.source === 'NOTICE' ? 'ad.fallbackPostNotice' : 'ad.fallbackPostHighlight') }}</span>
                    <strong class="ad-fallback-post-title min-w-0 break-words text-sm font-semibold leading-snug">{{ fallback.post.title }}</strong>
                </span>
            </NuxtLink>
        </div>
    </div>
</template>

<script setup lang="ts">
import type { CSSProperties } from 'vue';
import type { AdFallback } from '~/composables/ad/usePublicAds.types';
import UtilAdFallback from '~/utils/util-ad-fallback';

interface Props {
    fallback: AdFallback;
    /** 가로로 긴 배너 자리인가(`UtilAdFallback.isBand`) — 받침 높이를 고른다(모양은 칸의 실제 크기로 CSS 가 고른다) */
    band?: boolean;
    /** 배너 비율(`UtilAd.frameOf(type).ratio`) — 한 열(모바일)에서 받침 높이를 이 비율로 */
    ratio?: string | null;
}

const props = withDefaults(defineProps<Props>(), { band: true, ratio: null });

const { t } = useI18n();
const stacked = useGadgetStacked();

const external = computed(() => {
    const f = props.fallback;
    return (f.kind === 'IMAGE' || f.kind === 'TEXT') && f.href !== null && UtilAdFallback.isExternal(f.href);
});

/** 재는 높이 — 격자는 최소 높이만(칸 높이는 운영자 h), 한 열은 배너 비율(최소 높이 이상) */
const sizerStyle = computed<CSSProperties>(() => {
    const min = props.band ? '4.5rem' : '11rem';
    return stacked.value && props.ratio ? { aspectRatio: props.ratio, minHeight: min } : { height: min };
});

const boxClass = 'block size-full overflow-hidden rounded-(--gadget-card-radius)';
const linkClass = `${boxClass} focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary`;
const textClass = 'flex items-center justify-center gap-2 border border-dashed border-(--hairline-strong) bg-card px-4 text-center text-sm text-color hover:border-primary';
</script>

<style scoped>
/* 칸을 꽉 채우는 겹 — 안쪽이 칸의 실제 높이·비율로 모양을 고른다 */
.ad-fallback-box {
    container-type: size;
}

/* 글 하나 — 띠(기본): 작은 사진 + 제목 한 줄 */
.ad-fallback-post {
    display: flex;
    align-items: center;
    gap: 0.75rem;
    padding: 0 0.75rem;
}
.ad-fallback-post-photo {
    width: 5.5rem;
    height: min(3.25rem, 70cqh);
}
.ad-fallback-post-title {
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
}

/* 상자 칸(높이 9rem 이상 · 가로:세로 3:1 이하) — 사진 위 · 제목 두 줄 */
@container (min-height: 9rem) and (max-aspect-ratio: 3 / 1) {
    .ad-fallback-post {
        flex-direction: column;
        align-items: stretch;
        gap: 0.5rem;
        padding: 0.75rem;
    }
    .ad-fallback-post-photo {
        width: 100%;
        height: auto;
        flex: 1 1 0;
        min-height: 0;
    }
    .ad-fallback-post-title {
        white-space: normal;
        display: -webkit-box;
        -webkit-box-orient: vertical;
        -webkit-line-clamp: 2;
    }
}
</style>
