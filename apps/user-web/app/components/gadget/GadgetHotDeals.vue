<template>
    <!--
        핫딜 가젯(`HOT_DEALS` — `hotdeal-contract.md` 「가젯 `HOT_DEALS` 설정」) — 진행 중인 핫딜을 가격 줄 작은 목록으로(썸네일 · 배지 · 제목 · 몰 이름 · 할인율 · 딜가 · 정상가 · 배송비). 설정 `thumbnails` 를 끄면 사진 없이 두 줄, `newBadge` 를 끄면 새 글 N 없음(기준 시간은 사이트 「새 글」 설정).
        줄은 서버가 가젯 설정(`boards`·`sort`·`count`)대로 골라 `data.items` 에 싣는다(컴포넌트는 서버를 부르지 않는다). 줄 모양은 핫딜 목록 줄(`HotdealRowItem compact`)과 같다.
        「광고 핫딜 위에 보이기」(`adTop`, 알뜰구매 페이지 — 사용자 2026-12-04): 핫딜 게시판 상단 광고(`HOTDEAL_TOP` — 후보는 `useAdGadgets` 가 `data.topAds` 에 싣는다)를 게시판 첫 쪽과 같은 수(`UtilAd.HOTDEAL_TOP_COUNT`)·
          같은 고르기(`UtilAd.pickMany` 비중 돌림)로 맨 위에. **광고 줄을 포함해 `count` 줄** — 광고와 같은 글은 일반 줄에서 빼고 남는 줄 수만큼 자른다. 광고 줄은 compact 줄과 같은 두 줄 크기 + 「핫딜」·「광고」 표시,
          노출은 광고 줄이 절반 이상 보였을 때 한 번(`useAdImpressions`), 클릭은 `usePublicAds().click`(sendBeacon), 집계 자리는 광고 가젯과 같다(홈 HOME · 가젯 페이지 PAGE · 게시판 레이아웃 BOARD).
          후보를 받는 동안은 줄을 보이지 않게 두고(같은 높이 — 광고가 와서 줄이 바뀌어 보이지 않게) 받으면 한 번에 그린다. 광고가 없거나 못 받으면 일반 줄 `count` 개.
        「더보기」는 다른 가젯처럼 머리 오른쪽(사용자 2026-11-15 — 목록 아래 「핫딜 더 보기 →」 줄을 없애 가젯 높이를 줄였다). 갈 곳은 서버 `data.more.to` 가 있으면 그것,
          그다음 가젯 `more.to`(운영자 꾸미기), 둘 다 없으면 설정 게시판 첫 번째 → 비었으면(모든 핫딜 게시판) 첫 줄의 게시판. 이름은 운영자 `more.label`, 없으면 틀의 기본(「더보기」).
        비면 `GadgetFrame` 의 빈 상태(기본 꾸미기는 영역을 그리지 않는다 — 일반 줄이 없으면 광고 줄도 그리지 않는다). 격자 모양에서는 줄이 모자라도 `count` 줄(광고 줄 포함)이 다 찼을 때의 높이를 지킨다(보이지 않는 자리 줄, 빈 문구는 그 위에 겹침 — 사용자 2026-12-02). 마우스 올림 효과(설정 `hover`)는 줄에 옅은 바탕(`gadget-hover` — 줄 부품 뿌리 링크에 클래스로 넘긴다, `main.css`). 홈·가젯 페이지·게시판 레이아웃이 같이 쓴다.
    -->
    <GadgetFrame :gadget="frameGadget" :empty="gadget.empty || items.length === 0" empty-icon="pi pi-tag" :ghost="fillOn">
        <!-- 광고 줄(「광고 핫딜 위에 보이기」) — 일반 줄과 같은 구분선, 아래 일반 목록과 선 하나로 이어진다 -->
        <ul
            v-if="picked.length"
            ref="adRoot"
            class="m-0 list-none divide-y divide-surface border-b border-surface p-0"
            :aria-label="t('ad.hotdealTopLabel')"
            :data-ad-slot="top?.placement"
            data-testid="home-hot-deals-ads"
        >
            <li v-for="ad in picked" :key="ad.id">
                <NuxtLink
                    :to="ad.linkUrl"
                    :rel="UtilAd.REL"
                    class="gadget-hover focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                    :class="cards ? 'block py-2.5' : 'flex items-start gap-3 py-2'"
                    data-testid="home-hot-deals-ad"
                    @click="onAdClick(ad)"
                >
                    <!-- 모바일 뉴스형 카드(`cards`) — 표시(핫딜·광고)는 사진 위 윗줄(일반 줄과 같게, 사용자 2026-12-10) -->
                    <p v-if="cards" class="mb-1.5 flex items-center gap-1">
                        <PointShopTag tone="danger">{{ t('ad.hotdealMark') }}</PointShopTag>
                        <PointShopTag tone="neutral">{{ t('ad.mark') }}</PointShopTag>
                    </p>
                    <div :class="cards ? 'flex items-start gap-3' : 'contents'">
                    <HotdealThumb v-if="thumbnails" :url="ad.deal?.thumbnailUrl ?? null" class="size-12" />
                    <div class="min-w-0 flex-1">
                        <p class="flex min-w-0 items-center gap-1 text-[0.9375rem] leading-snug">
                            <PointShopTag v-if="!cards" tone="danger">{{ t('ad.hotdealMark') }}</PointShopTag>
                            <PointShopTag v-if="!cards" tone="neutral">{{ t('ad.mark') }}</PointShopTag>
                            <span class="min-w-0 flex-1 truncate font-bold">{{ ad.deal?.title }}</span>
                        </p>
                        <p v-if="ad.deal" class="mt-1 flex min-w-0 flex-wrap items-baseline gap-x-2">
                            <span class="max-w-[10rem] truncate text-xs text-muted-color" :title="shopShort(ad.deal.shopName) !== ad.deal.shopName ? ad.deal.shopName : undefined">{{ shopShort(ad.deal.shopName) }}</span>
                            <span class="inline-flex min-w-0 flex-wrap items-baseline gap-x-1.5 text-sm">
                                <span v-if="UtilAd.discount(ad.deal)" class="font-bold tabular-nums text-red-600 dark:text-red-400">{{ UtilAd.discount(ad.deal) }}%</span>
                                <span class="font-bold tabular-nums">{{ t('ad.price', { amount: ad.deal.dealPrice.toLocaleString('ko-KR') }) }}</span>
                                <s v-if="ad.deal.listPrice" class="text-xs tabular-nums text-muted-color">{{ t('ad.price', { amount: ad.deal.listPrice.toLocaleString('ko-KR') }) }}</s>
                            </span>
                        </p>
                    </div>
                    </div>
                </NuxtLink>
            </li>
        </ul>
        <!-- 광고 후보를 받는 동안은 보이지 않게(같은 높이) -->
        <ul class="m-0 list-none divide-y divide-surface p-0" v-bind="UtilGadgetGhost.attrs(holding)" data-testid="home-hot-deals">
            <li v-for="row in fill.rows" :key="row.id" v-bind="UtilGadgetGhost.attrs(fill.ghosts.has(row))">
                <HotdealRowItem :row="row" :new-post-hours="newBadge ? display.newPostHours : 0" compact :thumb="thumbnails" :date="dates" :date-display="display.dateDisplay" :top-line="cards" class="gadget-hover" />
            </li>
            <!-- 줄이 하나도 없을 때의 자리 줄 — 좁은 핫딜 줄(`HotdealRowItem compact`)과 같은 상자(위아래 8px · 사진 48px · 제목 한 줄 · 몰 이름·가격 줄) -->
            <li v-for="n in blank" :key="`ghost-${n}`" v-bind="UtilGadgetGhost.attrs(true)">
                <div class="flex items-start gap-3 py-2">
                    <span v-if="thumbnails" class="block size-12 shrink-0 rounded-md bg-surface-100 dark:bg-surface-800" />
                    <div class="min-w-0 flex-1">
                        <p class="line-clamp-1 text-sm leading-snug">{{ UtilGadgetGhost.TEXT }}</p>
                        <p class="mt-1 flex min-w-0 flex-wrap items-baseline gap-x-2">
                            <span class="max-w-[10rem] truncate text-xs">{{ UtilGadgetGhost.SHORT }}</span>
                            <span class="inline-flex min-w-0 flex-wrap items-baseline gap-x-1.5 text-sm"><span class="font-bold">{{ UtilGadgetGhost.SHORT }}</span></span>
                        </p>
                    </div>
                </div>
            </li>
        </ul>
    </GadgetFrame>
</template>

<script setup lang="ts">
import type { PublicAd } from '~/composables/ad/api/usePublicAdApi.types';
import type { Gadget } from '~/composables/gadget/api/useGadgetApi.types';
import UtilAd from '~/utils/util-ad';
import UtilGadget from '~/utils/util-gadget';
import UtilGadgetGhost from '~/utils/util-gadget-ghost';
import UtilGadgetNewsCard from '~/utils/util-gadget-news-card';

interface Props {
    gadget: Gadget;
}

const props = withDefaults(defineProps<Props>(), {});
/** 모바일 뉴스형 카드(유형 `cardStyle` + 한 열) — 줄 모양을 윗줄 [배지 …… 날짜] → 사진 + 제목 · 가격으로(목록 자체는 그대로, 카드 상자는 `GadgetFrame`) */
const cardsStacked = useGadgetStacked();
const cards = computed(() => cardsStacked.value && UtilGadgetNewsCard.on(props.gadget.config));

/** 몰 이름 줄임 — 핫딜 줄(`HotdealRowItem`)과 같은 6자 */
const SHOP_SHORT_MAX = 6;

const { t } = useI18n();
const { display } = useBoardDisplay();
const tracking = usePublicAds();
const items = computed(() => UtilGadget.hotDealItems(props.gadget.data));
const config = computed(() => UtilGadget.hotDealsConfig(props.gadget.config));
/** 줄 사진 — 설정 `thumbnails`(기본 켬) */
const thumbnails = computed(() => config.value.thumbnails);
/** 새 글 N — 설정 `newBadge`(기본 켬) */
const newBadge = computed(() => config.value.newBadge);
/** 줄 날짜 — 설정 `dates`(기본 켬, 가격 줄 오른쪽 끝) */
const dates = computed(() => config.value.dates);
/** 보여 줄 줄 수(광고 줄 포함) — 설정 `count` */
const want = computed(() => config.value.count);

/** 광고 줄 — 설정 `adTop` 이 켜졌고 `useAdGadgets` 가 실어 준 것만(그 밖에는 null) */
const top = computed(() => (config.value.adTop ? UtilAd.hotdealGadgetAds(props.gadget.data) : null));
/** 광고 후보를 받는 중 — 일반 줄을 보이지 않게 둔다(받은 뒤 줄이 바뀌어 보이지 않게) */
const holding = computed(() => top.value !== null && top.value.ads === null && items.value.length > 0);
/** 고른 광고 — 게시판 첫 쪽(`AdHotdealPlacement`)처럼 사본이 새로 와도 보이던 광고가 아직 있으면 그대로 둔다 */
const picked = ref<PublicAd[]>([]);
watch(
    () => [top.value?.ads ?? null, want.value, items.value.length > 0] as const,
    ([list, count, has]) => {
        if (!list || !has) {
            picked.value = [];
            return;
        }
        const max = Math.min(UtilAd.HOTDEAL_TOP_COUNT, count);
        if (picked.value.length === Math.min(max, list.length) && picked.value.every((ad) => UtilAd.stillIn(ad, list))) return;
        picked.value = UtilAd.pickMany(list, max);
    },
    { immediate: true },
);
/** 일반 줄 — 광고와 같은 글은 빼고, 광고 줄을 뺀 수만큼 */
const rows = computed(() => {
    const adPosts = new Set(picked.value.map((ad) => ad.deal?.postId).filter((id): id is string => Boolean(id)));
    return items.value.filter((row) => !adPosts.has(row.id)).slice(0, Math.max(0, want.value - picked.value.length));
});

/**
 * 꽉 찬 높이(사용자 2026-12-02) — 격자 모양이면 설정 `count`(광고 줄 포함) 만큼 줄이 다 찼을 때의 높이를 지킨다: 모자란 줄은 마지막 줄을 본뜬 보이지 않는 자리 줄(딜 사진·아바타는 비운다),
 * 하나도 없으면 같은 상자의 자리 줄 `count` 개 + 빈 문구는 그 위에 겹친다(`GadgetFrame` `ghost`). 한 열(모바일)은 그대로
 */
const fillOn = useGadgetFillRows();
const fill = computed(() => UtilGadgetGhost.fill(rows.value, Math.max(0, want.value - picked.value.length), fillOn.value && items.value.length > 0, UtilGadgetGhost.hotDeal));
const blank = computed(() => (fillOn.value && items.value.length === 0 ? want.value : 0));
/** 틀의 머리 「더보기」 — 갈 곳은 아래 `moreTo` */
const frameGadget = computed<Gadget>(() => ({ ...props.gadget, more: moreTo.value ? { to: moreTo.value, label: props.gadget.more?.label ?? null } : null }));
const moreTo = computed(() => {
    if (props.gadget.locked || items.value.length === 0) return '';
    const fromData = UtilGadget.hotDealsMoreTo(props.gadget.data);
    if (fromData) return fromData;
    if (props.gadget.more?.to) return props.gadget.more.to;
    const boards = config.value.boards;
    const slug = boards[0] ?? items.value[0]?.board.slug ?? '';
    return slug ? `/boards/${slug}` : '';
});

function shopShort(name: string): string {
    const chars = Array.from(name);
    return chars.length > SHOP_SHORT_MAX ? `${chars.slice(0, SHOP_SHORT_MAX).join('')}…` : name;
}

function onAdClick(ad: PublicAd): void {
    if (top.value) tracking.click(ad, top.value.placement);
}

/** 광고 줄이 절반 이상 보이면 광고마다 한 번 노출 */
const adRoot = ref<HTMLElement | null>(null);
useAdImpressions(
    adRoot,
    () => picked.value,
    () => top.value?.placement ?? 'HOME',
);
</script>
