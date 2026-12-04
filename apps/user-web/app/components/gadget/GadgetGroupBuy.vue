<template>
    <!--
        진행 중 공동구매 가젯(`GROUP_BUY`) — 모집 중인 공구를 한 장씩 넘겨 보는 카드(사진 + 마감·품절 표시 · 이름 · 할인율·공구가·정상가 · 리뷰 · 진행 막대 · 남은 수량).
        가젯 `data` 는 `{ items, salesOpen }` — 줄은 회원 공구 목록(`GET /api/group-buys`)과 같고, 서버가 가젯 설정 `sort`(마감 이른 순 기본 · 새로 시작한 순 · 참여 많은 순) 차례로 `count` 개를 준다.
        판매 스위치가 꺼지면(`salesOpen: false`) 공구는 그대로 보이고 위에 「지금은 주문을 받지 않아요」 한 줄을 덧붙인다(목록·상세처럼 막지 않는다 — 주문 단추가 막는다). 운영 주체가 팔 수 없는 단계(개인)면 서버가 빈 목록을 준다.
        공구가 없으면 `GadgetFrame` 의 빈 상태(가젯 꾸미기 `empty` 그대로 — 기본 배치는 가젯을 숨긴다).
        넘기기는 이전·다음 단추와 점(지금 장은 `aria-current`)이고, 자동으로 넘어가지 않는다. 공구가 하나면 넘기기가 없다. 카드 한 장은 `GadgetGroupBuyCard`.
        한 열(모바일) + 템플릿이 `mobile.groupBuyScroll` 을 고르면 넘기기 대신 가로로 미는 카드 줄(`gadget-scroll-row` — 한 칸 84%, 하나면 한 장).
        격자 모양(한 열 아님)에서는 공구가 없거나 하나여도 꽉 찬 높이(카드 한 장 + 넘기기 줄)를 지킨다 — 보이지 않는 자리(`UtilGadgetGhost`), 빈 문구는 그 위에 겹침(사용자 2026-12-02).
        설정 `shape: SPREAD`(「여러 장 나란히」 — 알뜰구매 페이지, 사용자 2026-12-04): 격자에서 공구 수에 맞춰 칸을 나눈다 — 1개 가로 카드 폭 전체 + 「공구 보러 가기 →」 · 2개 가로 카드 반씩 · 3개 세로 카드 3등분 · 4개 이상 세로 카드 4장(나머지는 머리 「더보기」).
          자리 줄로 높이를 지키지 않는다(공구가 없으면 빈 상태 — 기본 배치는 숨겨 격자가 자리를 당긴다). 한 열(모바일)이면 템플릿 설정과 상관없이 가로로 미는 카드 줄.
    -->
    <GadgetFrame :gadget="gadget" :empty="gadget.empty || items.length === 0" empty-icon="pi pi-shopping-cart" :ghost="fillOn && !spread">
        <p v-if="!salesOpen" class="flex items-center gap-1 pt-1 text-xs text-muted-color" data-testid="home-group-buy-sales-closed">
            <i class="pi pi-info-circle text-[11px]" aria-hidden="true" />{{ t('home.groupBuySalesClosed') }}
        </p>
        <!-- 한 열 — 가로로 미는 카드 줄(다음 장이 조금 보인다, 하나면 한 장 폭) -->
        <ul v-if="scroll" class="gadget-scroll-row" :style="{ '--row-item': items.length > 1 ? '84%' : '100%' }" :aria-label="t('home.scrollRowLabel', { name: gadget.title })" data-testid="home-group-buy">
            <li v-for="item in items" :key="item.id">
                <GadgetGroupBuyCard :item="item" />
            </li>
        </ul>
        <!-- 여러 장 나란히 — 공구 수(최대 4)에 맞춰 칸을 나눈다(1~2개는 가로 카드, 1개면 「공구 보러 가기 →」) -->
        <ul v-else-if="spread && spreadItems.length" class="m-0 grid list-none gap-4 p-0 pt-1" :class="SPREAD_COLS[spreadItems.length]" data-testid="home-group-buy">
            <li v-for="item in spreadItems" :key="item.id" class="min-w-0">
                <GadgetGroupBuyCard :item="item" :wide="spreadItems.length <= 2" :cta="spreadItems.length === 1" class="h-full" />
            </li>
        </ul>
        <!-- 칸이 크면 남는 높이는 상품과 넘기기 줄 사이로(사진은 비율 그대로) -->
        <div v-else-if="!spread && (current || fillOn)" class="flex flex-1 flex-col pt-1" data-grid-fill data-testid="home-group-buy">
            <GadgetGroupBuyCard v-if="current" :item="current" />
            <!-- 공구가 없을 때(격자 모양) — 같은 카드를 가짜 공구로 그린 보이지 않는 자리 장(사진은 받지 않는다 — 꽉 찬 높이, 사용자 2026-12-02) -->
            <GadgetGhost v-else on>
                <GadgetGroupBuyCard v-bind="UtilGadgetGhost.attrs(true)" :item="sample" />
            </GadgetGhost>
            <!-- 설정 개수가 둘 이상인데 공구가 하나 이하 — 넘기기 줄 자리(같은 높이 28px + 위 10px, 보이지 않음) -->
            <div v-if="fillOn && want > 1 && items.length <= 1" v-bind="UtilGadgetGhost.attrs(true)" class="mt-auto flex items-center justify-center pt-2.5" data-grid-push>
                <span class="block size-7 rounded-full bg-surface-100" />
            </div>

            <!-- 넘기기 — 공구가 둘 이상일 때 -->
            <div v-if="items.length > 1" class="mt-auto flex items-center justify-center gap-1 pt-2.5" data-grid-push>
                <button type="button" :class="NAV_BUTTON" :aria-label="t('home.groupBuyPrev')" data-testid="home-group-buy-prev" @click="go(index - 1)">
                    <i class="pi pi-angle-left text-xs" aria-hidden="true" />
                </button>
                <span class="flex items-center">
                    <button
                        v-for="(item, i) in items"
                        :key="item.id"
                        type="button"
                        class="grid size-6 place-items-center rounded-full focus-visible:outline-2 focus-visible:outline-primary"
                        :aria-label="t('home.groupBuyPick', { n: i + 1 })"
                        :aria-current="i === index ? 'true' : undefined"
                        @click="go(i)"
                    >
                        <span class="block size-1.5 rounded-full" :class="i === index ? 'bg-primary' : 'bg-surface-300 dark:bg-surface-600'" aria-hidden="true" />
                    </button>
                </span>
                <button type="button" :class="NAV_BUTTON" :aria-label="t('home.groupBuyNext')" data-testid="home-group-buy-next" @click="go(index + 1)">
                    <i class="pi pi-angle-right text-xs" aria-hidden="true" />
                </button>
                <span class="sr-only" aria-live="polite">{{ t('home.groupBuyPosition', { n: index + 1, total: items.length }) }}</span>
            </div>
        </div>
    </GadgetFrame>
</template>

<script setup lang="ts">
import type { Gadget } from '~/composables/gadget/api/useGadgetApi.types';
import UtilGadget from '~/utils/util-gadget';
import UtilGadgetGhost from '~/utils/util-gadget-ghost';

interface Props {
    gadget: Gadget;
}

const props = withDefaults(defineProps<Props>(), {});

/** 여러 장 나란히 — 한 줄에 보일 최대 장 수와 장 수별 열(정적 클래스 — Tailwind 가 찾게 글자 그대로) */
const SPREAD_MAX = 4;
const SPREAD_COLS: Readonly<Record<number, string>> = { 1: 'grid-cols-1', 2: 'grid-cols-2', 3: 'grid-cols-3', 4: 'grid-cols-4' };

const NAV_BUTTON ='grid size-7 place-items-center rounded-full text-muted-color hover:bg-surface-100 hover:text-color focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800';

const { t } = useI18n();

const items = computed(() => UtilGadget.groupBuyItems(props.gadget.data));
const salesOpen = computed(() => UtilGadget.groupBuySalesOpen(props.gadget.data));
const index = ref(0);
watch(
    () => items.value.length,
    (n) => {
        if (index.value >= n) index.value = 0;
    },
);
const current = computed(() => items.value[index.value] ?? items.value[0] ?? null);

function go(next: number): void {
    const n = items.value.length;
    if (n === 0) return;
    index.value = ((next % n) + n) % n;
}

/** 보이는 모양 — 설정 `shape`(칸이 없으면 한 장씩 넘기기) */
const spread = computed(() => UtilGadget.groupBuyShape(props.gadget.config) === 'SPREAD');
/** 여러 장 나란히 — 앞 4장까지(나머지는 머리 「더보기」) */
const spreadItems = computed(() => items.value.slice(0, SPREAD_MAX));

/** 가로로 미는 카드 줄 — 한 열(모바일)이고 템플릿이 골랐거나 「여러 장 나란히」일 때(넘기기 단추 대신) */
const stacked = useGadgetStacked();
const mobile = useGadgetLookOptions().mobile;
const scroll = computed(() => stacked.value && (spread.value || mobile.groupBuyScroll));

/**
 * 꽉 찬 높이(사용자 2026-12-02) — 격자 모양(한 열 아님)이면 설정 `count`(1~10, 기본 5)만큼 찼을 때의 높이를 지킨다: 넘기기 카드는 한 장씩이라 꽉 찬 모양 = 카드 한 장 + (2장 이상이면) 넘기기 줄.
 * 공구가 없으면 가짜 공구 카드(보이지 않음) + 빈 문구는 그 위에 겹친다(`GadgetFrame` `ghost`), 하나뿐이면 넘기기 줄 자리만 지킨다
 */
const fillOn = useGadgetFillRows();
const want = computed(() => UtilGadgetGhost.count(props.gadget.config, 'count', { initial: 5, min: 1, max: 10 }));
const { now } = useGadgetShared();
const sample = computed(() => UtilGadgetGhost.sampleGroupBuy(now.value));
</script>
