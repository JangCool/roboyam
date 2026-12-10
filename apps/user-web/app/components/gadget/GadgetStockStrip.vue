<template>
    <!--
        주식 띠 가젯(`STOCK_STRIP` — 사용자 2026-12-10 「홈 뉴스 위에 불장연구소 주식 정보 + 공포지수」) — 한 줄: 🔥 제목(불장연구소) | 코스피200 추정 값 · 등락률 | 공포·탐욕(코스피 자체 지수) 값 · 단계 ›.
        띠 전체가 `/stock` 으로 가는 링크. 머리(제목 줄)는 처음부터 숨김(`UtilGadget` 의 머리 없는 종류) — 제목은 띠 안에 그린다.
        가젯 `data` 는 늘 null — 값은 불장연구소 화면과 같은 공개 API(`GET /api/stock/day`·`/night`·`/sentiment`)를 브라우저에서 받는다(1분마다 다시).
        주간·야간은 불장연구소 카드와 같은 규칙으로 고른다(`UtilStock.autoSession` — 진행 중인 쪽, 둘 다 쉬면 막 끝난 쪽). 값은 키 없는 실값만 — 못 받았거나 기준이 없으면 「—」(가짜 숫자 금지).
        한 열(모바일)이면 글 카드와 같은 면(`gadget-news-card`)에 두 줄([🔥 제목 …… ›] / [값 · 등락 | 공포·탐욕] — 좁은 폭에 한 줄이면 공포·탐욕이 잘린다), 격자(PC)는 가젯 카드 안의 한 줄.
    -->
    <GadgetFrame :gadget="gadget" :empty="false" :plain="cards">
        <NuxtLink
            to="/stock"
            class="flex min-w-0 flex-wrap items-center gap-x-2 text-[0.8125rem] leading-none focus-visible:outline-2 focus-visible:outline-primary"
            :class="cards ? 'gadget-news-card mt-1 gap-y-2.5 px-3.5 py-3 hover:brightness-[1.04]' : 'rounded-md py-1.5 hover:bg-surface-50 dark:hover:bg-surface-800'"
            :aria-label="ariaLabel"
            data-testid="home-stock-strip"
        >
            <span class="inline-flex shrink-0 items-center gap-1 font-bold" data-testid="home-stock-strip-title">
                <span aria-hidden="true">🔥</span>{{ title }}
            </span>
            <span v-if="!cards" class="h-3 w-px shrink-0 bg-hairline-strong" aria-hidden="true" />
            <span class="flex min-w-0 items-center gap-x-1.5 overflow-hidden whitespace-nowrap" :class="cards ? 'order-last basis-full' : 'flex-1'" aria-hidden="true">
                <i v-if="!cards" class="pi shrink-0 text-[0.6875rem] text-muted-color" :class="session === 'DAY' ? 'pi-sun' : 'pi-moon'" />
                <span class="shrink-0 text-muted-color" :class="cards ? 'text-xs' : ''">{{ t('stock.sessionTitle') }}</span>
                <template v-if="loading">
                    <span class="h-3 w-24 animate-pulse rounded bg-surface-200 dark:bg-surface-800" />
                </template>
                <template v-else>
                    <span class="shrink-0 font-bold tabular-nums" data-testid="home-stock-strip-value">{{ valueText }}</span>
                    <span class="shrink-0 font-semibold tabular-nums" :class="UtilStock.toneClass(cur?.changePct ?? null)" data-testid="home-stock-strip-change">{{ UtilStock.pct(cur?.changePct ?? null) }}</span>
                    <span class="h-3 w-px shrink-0 bg-hairline" :class="cards ? '' : 'mx-0.5'" />
                    <span class="shrink-0 text-muted-color" :class="cards ? 'text-xs' : ''">{{ t('home.stockStripFearGreed') }}</span>
                    <span class="shrink-0 font-bold tabular-nums" :class="fear === null ? 'text-muted-color' : UtilStock.fearGreedTone(fear)" data-testid="home-stock-strip-fear">{{ fearText }}</span>
                    <span v-if="fear !== null" class="min-w-0 truncate text-xs" :class="UtilStock.fearGreedTone(fear)">{{ t(`stock.fearGreedLevel.${UtilStock.fearGreedLevel(fear)}`) }}</span>
                </template>
            </span>
            <i class="pi pi-angle-right shrink-0 text-xs text-muted-color" :class="cards ? 'ml-auto' : ''" aria-hidden="true" />
        </NuxtLink>
    </GadgetFrame>
</template>

<script setup lang="ts">
import type { Gadget } from '~/composables/gadget/api/useGadgetApi.types';
import type { StockDay, StockNight, StockSentiment } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';

interface Props {
    gadget: Gadget;
}

const props = withDefaults(defineProps<Props>(), {});

const { t } = useI18n();
const api = useStockApi();

/** 한 열(모바일) — 글 카드와 같은 면 */
const stacked = useGadgetStacked();
const cards = stacked;

const title = computed(() => props.gadget.title || t('home.stockStripTitle'));

const night = ref<StockNight | null>(null);
const day = ref<StockDay | null>(null);
const sentiment = ref<StockSentiment | null>(null);
const loading = ref(true);

/** 주간·야간 — 불장연구소 카드와 같은 규칙 */
const session = computed(() => UtilStock.autoSession(day.value, night.value));
const cur = computed<StockNight | null>(() => (session.value === 'DAY' ? day.value : night.value) ?? day.value ?? night.value);
const valueText = computed(() => (cur.value ? UtilStock.value(cur.value.value, 2) : UtilStock.NO_CHANGE));
/** 코스피 공포·탐욕(자체 지수) — 없거나 묵었으면 null */
const fear = computed(() => sentiment.value?.kospi?.value ?? null);
const fearText = computed(() => (fear.value === null ? UtilStock.NO_CHANGE : String(Math.round(fear.value))));

const ariaLabel = computed(() => {
    const parts = [title.value, `${t('stock.sessionTitle')} ${valueText.value} ${UtilStock.pct(cur.value?.changePct ?? null)}`];
    parts.push(`${t('home.stockStripFearGreed')} ${fearText.value}${fear.value === null ? '' : ` ${t(`stock.fearGreedLevel.${UtilStock.fearGreedLevel(fear.value)}`)}`}`);
    return parts.join(' · ');
});

/** 세 값을 따로 받는다 — 하나가 실패해도 나머지는 그린다(실패한 칸은 「—」) */
async function load(): Promise<void> {
    const [n, d, s] = await Promise.allSettled([api.night(), api.day(), api.sentiment()]);
    if (n.status === 'fulfilled') night.value = n.value;
    if (d.status === 'fulfilled') day.value = d.value;
    if (s.status === 'fulfilled') sentiment.value = s.value;
    loading.value = false;
}

/** 1분마다 다시 — 추정 값은 서버가 5분 흐름으로 모은다 */
const REFRESH_MS = 60_000;
let timer: ReturnType<typeof setInterval> | null = null;
onMounted(() => {
    void load();
    timer = setInterval(() => {
        if (document.visibilityState === 'visible') void load();
    }, REFRESH_MS);
});
onBeforeUnmount(() => {
    if (timer) clearInterval(timer);
});
</script>
