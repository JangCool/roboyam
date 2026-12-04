<template>
    <!--
        진행 중 공동구매 한 장(`GadgetGroupBuy` 가 쓴다 — 넘기기 카드 · 한 열의 가로로 미는 줄 · 「여러 장 나란히」 같은 모양) — 회원 공구 목록 줄(`GroupBuyListItem`)을 그린다.
        사진 + 마감(연장 중이면 연장 끝) 또는 품절 표시 · 이름 · 할인율·공구가(「부터」)·정상가 · 리뷰 평균·수 · 진행 막대(성사형 = 확정/최소, 선착순 = 확정/최대) · 남은 수량.
        `wide`(「여러 장 나란히」에서 공구가 1~2개 — 알뜰구매 페이지, 사용자 2026-12-04)면 가로 카드: 왼쪽 사진(16:9) · 오른쪽 글. `cta`(1개일 때)면 이름을 크게 + 아래 「공구 보러 가기 →」 단추 모양.
        카드 전체가 공구 상세(`UtilGroupBuy.detailPath`) 링크다(단추 모양도 같은 링크 안의 글자). 마우스 올림 효과(설정 `hover`)는 사진 카드라 이름 밑줄(`gadget-hover-photo`, `main.css`). 품절·남은 수량은 서버 값이다.
    -->
    <NuxtLink
        :to="UtilGroupBuy.detailPath(item.id)"
        class="gadget-hover-photo rounded-lg focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
        :class="wide ? 'flex items-start gap-4' : 'block'"
        data-testid="home-group-buy-card"
    >
        <GadgetThumb :src="item.thumbnailUrl" ratio="16 / 9" variant="groupBuy" :class="wide ? 'w-[46%] shrink-0' : 'w-full'">
            <span v-if="badge" class="pointer-events-none absolute left-2 top-2 inline-flex items-center rounded bg-surface-950/75 px-1.5 py-1 text-[0.6875rem] font-bold leading-none text-surface-0">
                <span class="chip-label">{{ badge }}</span>
            </span>
        </GadgetThumb>
        <div :class="wide ? 'flex min-w-0 flex-1 flex-col self-stretch' : undefined">
            <p class="gadget-hover-title line-clamp-2 break-words leading-snug" :class="cta ? 'text-lg font-bold' : wide ? 'text-base font-semibold' : 'mt-2 text-[0.9375rem] font-semibold'">{{ item.title }}</p>
            <p class="mt-1 flex flex-wrap items-baseline gap-x-1.5">
                <span v-if="discount !== null" class="font-extrabold text-red-600 dark:text-red-400" :class="cta ? 'text-xl' : 'text-base'">
                    <span aria-hidden="true">{{ t('home.discount', { n: discount }) }}</span><span class="sr-only">{{ t('home.discountLabel', { n: discount }) }}</span>
                </span>
                <span class="font-extrabold" :class="cta ? 'text-xl' : 'text-base'">{{ price }}</span>
                <template v-if="discount !== null && item.normalPrice !== null">
                    <s class="text-xs text-muted-color" aria-hidden="true">{{ UtilGadgetMessages.price(t, item.normalPrice) }}</s>
                    <span class="sr-only">{{ t('home.listPriceLabel', { amount: UtilGadgetMessages.price(t, item.normalPrice) }) }}</span>
                </template>
            </p>
            <!-- 리뷰 평균 별점·수(2b-6 — 같은 상품의 모든 차수, 목록 카드와 같다) -->
            <p v-if="item.reviews && item.reviews.count > 0" class="mt-1 flex items-center gap-1 text-xs text-muted-color" data-testid="home-group-buy-reviews">
                <i class="pi pi-star-fill text-[11px] text-amber-500" aria-hidden="true" />
                <span class="font-semibold tabular-nums text-color">{{ item.reviews.average?.toFixed(1) }}</span>
                <span class="tabular-nums">{{ t('groupBuyReview.countShort', { count: item.reviews.count }) }}</span>
            </p>
            <!-- 남은 시간(1초마다, 하루 안이면 빨강) -->
            <GroupBuyCountdown :gb="item" class="mt-1.5" />
            <div v-if="sold !== null" class="mt-2 h-1.5 overflow-hidden rounded-full bg-surface-200 dark:bg-surface-700" aria-hidden="true">
                <div class="h-full rounded-full bg-primary" :style="{ width: `${sold}%` }" />
            </div>
            <p class="mt-1.5 text-xs text-muted-color">
                <template v-if="item.minQty > 0">{{ t('groupBuy.progress', { current: item.currentQty, min: item.minQty }) }}</template>
                <template v-else-if="sold !== null">{{ t('home.groupBuySold', { n: sold }) }}</template>
                <template v-if="item.stockState === 'AVAILABLE'"> · {{ t('home.groupBuyLeft', { n: item.remainingQty }) }}</template>
            </p>
            <!-- 「공구 보러 가기 →」 — 공구가 하나뿐인 「여러 장 나란히」에서만(카드 링크 안의 단추 모양 글자) -->
            <span v-if="cta" class="mt-auto block pt-3">
                <span class="inline-flex items-center gap-1.5 rounded-lg bg-primary px-3.5 py-2 text-sm font-semibold text-primary-contrast" data-testid="home-group-buy-go">
                    {{ t('home.groupBuyGo') }}<i class="pi pi-arrow-right text-xs" aria-hidden="true" />
                </span>
            </span>
        </div>
    </NuxtLink>
</template>

<script setup lang="ts">
import type { GroupBuyListItem } from '~/composables/groupbuy/api/useGroupBuyApi.types';
import UtilGroupBuy from '~/utils/util-group-buy';
import UtilGadget from '~/utils/util-gadget';
import UtilGadgetMessages from '~/utils/util-gadget-messages';

interface Props {
    item: GroupBuyListItem;
    /** 가로 카드(왼쪽 사진 · 오른쪽 글) — 「여러 장 나란히」에서 공구가 1~2개일 때 */
    wide?: boolean;
    /** 이름을 크게 + 「공구 보러 가기 →」 단추 모양 — 「여러 장 나란히」에서 공구가 하나일 때(`wide` 와 함께) */
    cta?: boolean;
}

const props = withDefaults(defineProps<Props>(), { wide: false, cta: false });

const { t } = useI18n();
const { now } = useGadgetShared();

const discount = computed(() => UtilGadget.discountPercent(props.item));
const sold = computed(() => UtilGadget.soldPercent(props.item));
const price = computed(() => {
    const won = UtilGadgetMessages.price(t, props.item.groupPrice);
    return props.item.priceFrom ? t('groupBuy.priceFrom', { price: won }) : won;
});
/** 사진 위 표시 — 품절·잠시 구매 불가가 마감보다 앞선다 */
const badge = computed(() => {
    if (props.item.stockState !== 'AVAILABLE') return t(`groupBuy.stock.${props.item.stockState}`);
    return UtilGadgetMessages.deadline(t, UtilGadget.daysLeft(props.item.extendedUntil ?? props.item.endAt, now.value));
});
</script>
