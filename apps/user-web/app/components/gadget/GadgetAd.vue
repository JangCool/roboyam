<template>
    <!--
        광고 배너 가젯(`AD`). 보일 광고가 없을 때는 설정 「광고가 없을 때」(ad-gadget-fallback-contract — 값은 `useAdGadgets` 가 `UtilAdFallback.read` 로 읽어 `data` 에 싣는다):
          · 숨기기(기본) — 지금처럼 템플릿이 자리째 뺀다(`UtilGadget.hiddenWhenEmpty`). 「비었을 때」 꾸미기로 자리를 남기면 「광고 문의」(`AdSlot` keep-empty).
          · 자리 비워 두기 — 카드 없이 투명한 빈 자리(격자 칸 높이 그대로 — 내용 높이 0 이라 운영자 h 의 px). 한 열(모바일)에서는 격자가 감춘다(`UtilGadget.blankWhenEmpty`).
          · 대신 보일 내용 — 칸 안에 `GadgetAdFallback`(「광고」 표시 없음). 광고가 걸리면 광고가 먼저다.
    -->
    <div v-if="blank" class="flex-1" data-grid-fill aria-hidden="true" data-testid="gadget-ad-keep" />
    <!-- 비었을 때 껍데기의 기본 빈 안내 대신 「광고 문의」를 그린다(`:empty="false"`) -->
    <GadgetFrame v-else :gadget="gadget" :empty="false">
        <GadgetAdFallback v-if="fallback" :fallback="fallback" :band="band" :ratio="UtilAd.frameOf(adType).ratio" />
        <!-- 장부 후보가 0건이면 애드센스 단위(`useAdGadgets` 가 채운다). 광고가 오지 않으면 빈 가젯으로 접힌다(「광고 문의」를 켠 가젯은 그것으로) -->
        <AdSenseUnit v-else-if="data.adsense" :key="data.adsenseKey" :spec="data.adsense" @unfilled="adsense.markUnfilled(data.adsenseKey ?? '')" />
        <AdSlot
            v-else
            :type="adType"
            :ads="data.ads"
            :placement="data.placement"
            :keep-empty="gadget.style.empty.keep"
            :empty-message="gadget.style.empty.message"
            :empty-text="gadget.style.empty.text"
        />
    </GadgetFrame>
</template>

<script setup lang="ts">
import type { Gadget } from '~/composables/gadget/api/useGadgetApi.types';
import UtilAd from '~/utils/util-ad';
import UtilAdFallback from '~/utils/util-ad-fallback';

interface Props {
    gadget: Gadget;
}

const props = withDefaults(defineProps<Props>(), {});

const adsense = useAdSense();
const adType = computed(() => UtilAd.gadgetAdType(props.gadget.config));
const data = computed(() => UtilAd.gadgetData(props.gadget.data));
/** 광고가 없을 때(받기를 마쳤고 장부·애드센스 모두 없음 — `gadget.empty`)만 「광고가 없을 때」를 따른다 */
const noAd = computed(() => props.gadget.empty && !props.gadget.locked);
const blank = computed(() => noAd.value && data.value.whenEmpty === 'KEEP');
const fallback = computed(() => (noAd.value && data.value.whenEmpty === 'FALLBACK' ? (data.value.fallback ?? null) : null));
/** 가로로 긴 배너 자리면 대신 보일 내용을 한 줄로 */
const band = computed(() => UtilAdFallback.isBand(adType.value));
</script>
