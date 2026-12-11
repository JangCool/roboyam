<template>
    <!--
        주식 띠 가젯(`STOCK_STRIP` — 사용자 2026-12-10 「홈 뉴스 위에 불장연구소 주식 정보 + 공포지수」).
        가젯 `data` 는 늘 null — 값은 불장연구소 화면과 같은 공개 API(`GET /api/stock/day`·`/night`·`/sentiment`·`/vote`)를 브라우저에서 받는다(시세는 1분마다 다시).
        주간·야간은 불장연구소 카드와 같은 규칙으로 고른다(`UtilStock.autoSession` — 진행 중인 쪽, 둘 다 쉬면 막 끝난 쪽). 값은 키 없는 실값만 — 못 받았거나 기준이 없으면 「—」(가짜 숫자 금지).
          · 격자(PC, 사용자 2026-12-11 시안 「안 1 가로 한 장」): 값(머리 + 크게) · 오늘 흐름 그림 | 공포·탐욕 값·단계·직전 마감 + 색 막대 › | 오늘의 투표 — 휴대폰 카드의 네 덩어리를 한 줄로(🔥 이름은 뺐다).
          · 한 열(모바일, 사용자 2026-12-11 시안 안 2): 글 카드와 같은 면(`gadget-news-card`) 한 장에 두 줄 —
              ① 값 영역(사용자 2026-12-11 시안 안 A — 메뉴 줄 「🔥 불장연구소」와 겹치던 이름은 뺐다): 머리 [LIVE 또는 ☀/🌙] 코스피200 야선 추정·주간 추정 › / 값(크게) · ▼ 차이 (등락률) | 오늘 흐름 그림(점선 = 기준 종가) / 공포·탐욕 값 · 단계 · 0~100 색 막대 · 직전 마감. 전체가 `/stock` 링크(화면 읽기 이름에는 「불장연구소」를 남긴다).
              ② 오늘의 투표 줄(불장연구소 「오늘의 투표」와 같은 투표): 질문 + [▲ 오른다] [▼ 내린다]. 고르기 전엔 비율을 숨기고(따라 고르지 않게), 고른 뒤엔 단추 안에 비율. 비회원이 누르면 로그인 안내 시트(`useLoginPrompt('vote')`).
                 질문 글자를 누르면 불장연구소로 간다. 투표를 못 받으면 이 줄은 없다.
    -->
    <GadgetFrame :gadget="gadget" :empty="false" :plain="cards">
        <div v-if="cards" class="gadget-news-card @container mt-1 overflow-hidden" data-testid="home-stock-strip-card">
            <NuxtLink
                to="/stock"
                class="block min-w-0 pb-3 hover:brightness-[1.04] focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                :aria-label="ariaLabel"
                data-testid="home-stock-strip"
            >
                <!-- 머리: [LIVE 또는 ☀/🌙] 코스피200 야선 추정 · 주간 추정 › (실제 지수로 보이지 않게 이름을 밝힌다) -->
                <span class="flex min-w-0 items-center gap-1.5 whitespace-nowrap pl-3.5 pr-2.5 pt-2.5 text-xs text-muted-color" aria-hidden="true">
                    <span v-if="live" class="inline-flex shrink-0 items-center gap-[3px] rounded-[3px] bg-red-600 px-1 py-0.5 text-[0.5625rem] font-extrabold leading-none tracking-wide text-white" data-testid="home-stock-strip-live">
                        <span class="live-dot size-1 rounded-full bg-white" />LIVE
                    </span>
                    <i v-else class="pi shrink-0 text-[0.6875rem]" :class="session === 'DAY' ? 'pi-sun' : 'pi-moon'" />
                    <span class="min-w-0 truncate" data-testid="home-stock-strip-label">{{ sessionLabel }}</span>
                    <i class="pi pi-angle-right ml-auto shrink-0 text-xs" />
                </span>
                <!-- 값(크게) · 등락 | 오늘 흐름(점선 = 기준 종가) — 사용자 2026-12-11 시안 안 A, 「높이·글자 살짝 줄여」 -->
                <span class="mt-1 flex min-w-0 items-end gap-3 px-3.5" aria-hidden="true">
                    <span class="shrink-0">
                        <span v-if="loading" class="block h-5 w-20 animate-pulse rounded bg-surface-200 dark:bg-surface-800" />
                        <template v-else>
                            <span class="block text-xl font-extrabold leading-tight tabular-nums text-color" data-testid="home-stock-strip-value">{{ valueText }}</span>
                            <span class="mt-0.5 block text-xs font-semibold tabular-nums" :class="UtilStock.toneClass(cur?.changePct ?? null)" data-testid="home-stock-strip-change">{{ changeText }}</span>
                        </template>
                    </span>
                    <svg v-if="chart" class="ml-auto h-[30px] w-full min-w-0 max-w-32" :class="UtilStock.toneClass(cur?.changePct ?? null)" viewBox="0 0 128 30" preserveAspectRatio="none" data-testid="home-stock-strip-spark">
                        <defs>
                            <linearGradient :id="fillId" x1="0" y1="0" x2="0" y2="1">
                                <stop offset="0" stop-color="currentColor" stop-opacity="0.25" />
                                <stop offset="1" stop-color="currentColor" stop-opacity="0" />
                            </linearGradient>
                        </defs>
                        <line x1="0" x2="128" :y1="chart.base" :y2="chart.base" stroke="currentColor" stroke-opacity="0.35" stroke-dasharray="2 3" vector-effect="non-scaling-stroke" />
                        <polygon :points="`0,30 ${chart.points} 128,30`" :fill="`url(#${fillId})`" />
                        <polyline :points="chart.points" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linejoin="round" vector-effect="non-scaling-stroke" />
                    </svg>
                </span>
                <!-- 공포·탐욕: 값 · 단계 · 0~100 색 막대 위 점 · 직전 마감 -->
                <span class="mx-3.5 mt-2.5 flex min-w-0 items-center gap-2 whitespace-nowrap rounded-lg bg-surface-100 px-2.5 py-2 text-xs text-muted-color dark:bg-surface-800/70" aria-hidden="true">
                    <span class="shrink-0">{{ t('home.stockStripFearGreed') }}</span>
                    <span class="shrink-0 text-sm font-bold tabular-nums" :class="fear === null ? '' : UtilStock.fearGreedTone(fear)" data-testid="home-stock-strip-fear">{{ fearText }}</span>
                    <span v-if="fear !== null" class="shrink-0 font-semibold" :class="UtilStock.fearGreedTone(fear)">{{ t(`stock.fearGreedLevel.${UtilStock.fearGreedLevel(fear)}`) }}</span>
                    <span class="relative h-1.5 min-w-10 flex-1 rounded-full" style="background: linear-gradient(90deg, var(--price-down) 0%, var(--p-surface-400) 50%, var(--price-up) 100%)">
                        <span v-if="fear !== null" class="absolute top-1/2 size-3 -translate-x-1/2 -translate-y-1/2 rounded-full border-[3px] border-surface-800 bg-surface-0 dark:border-surface-0 dark:bg-surface-900" :style="{ left: `${Math.min(100, Math.max(0, fear))}%` }" />
                    </span>
                    <span v-if="fearPrev !== null" class="shrink-0 text-[0.6875rem] @max-[19rem]:hidden" data-testid="home-stock-strip-fear-prev">
                        {{ t('stock.fearGreedPastLabel.prevClose') }} <span class="tabular-nums">{{ Math.round(fearPrev) }}</span>
                    </span>
                </span>
            </NuxtLink>
            <div v-if="vote" class="mx-3.5 flex min-w-0 items-center gap-2 border-t border-surface py-2.5" data-testid="home-stock-vote">
                <NuxtLink to="/stock" class="min-w-0 flex-1 focus-visible:outline-2 focus-visible:outline-primary" data-testid="home-stock-vote-question">
                    <span class="block truncate text-[0.8125rem] font-semibold">{{ vote.question }}</span>
                    <span class="mt-0.5 block truncate text-[0.6875rem] text-muted-color" aria-live="polite">{{ voted ? t('stock.voteRatio', { up: `${share.up}%`, down: `${share.down}%` }) : t('home.stockStripVoteHint') }}</span>
                </NuxtLink>
                <button
                    v-for="c in CHOICES"
                    :key="c"
                    type="button"
                    class="inline-flex h-8 shrink-0 cursor-pointer items-center justify-center gap-1 rounded-lg border px-2.5 text-xs font-bold focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary disabled:cursor-default"
                    :class="[c === 'UP' ? 'price-up' : 'price-down', vote.mine === c ? '' : 'border-hairline-strong']"
                    :style="vote.mine === c ? { borderColor: `var(--price-${c === 'UP' ? 'up' : 'down'})`, background: `var(--price-${c === 'UP' ? 'up' : 'down'}-soft-bg)` } : undefined"
                    :aria-pressed="vote.mine === c"
                    :disabled="voteBusy || voted"
                    :data-testid="`home-stock-vote-${c}`"
                    @click="choose(c)"
                >
                    <span aria-hidden="true">{{ c === 'UP' ? '▲' : '▼' }}</span>
                    <span>{{ c === 'UP' ? t('stock.voteUp') : t('stock.voteDown') }}</span>
                    <span v-if="voted" class="tabular-nums">{{ c === 'UP' ? share.up : share.down }}%</span>
                    <span v-if="vote.mine === c" class="sr-only">({{ t('stock.voteMine') }})</span>
                </button>
            </div>
        </div>
        <!-- PC 가로 한 장(사용자 2026-12-11 시안 「안 1」 — 휴대폰 카드의 네 덩어리를 한 줄로):
             [값 — 머리(LIVE 또는 ☀/🌙 + 코스피200 야선·주간 추정) / 값(크게) · ▼ 차이 (등락률)] · 오늘 흐름 그림(점선 = 기준 종가) | 공포·탐욕 값 · 단계 · 직전 마감 / 0~100 색 막대 › | 오늘의 투표.
             투표 앞까지가 `/stock` 링크(화면 읽기 이름에는 「불장연구소」를 남긴다). 폭이 모자라면 흐름 그림(52rem 미만) → 투표(40rem 미만) 차례로 뺀다 -->
        <div v-else class="@container flex min-w-0 items-center gap-4" data-testid="home-stock-strip-wide">
            <NuxtLink
                to="/stock"
                class="flex min-w-0 flex-1 items-center gap-4 rounded-md hover:brightness-[1.04] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
                :aria-label="ariaLabel"
                data-testid="home-stock-strip"
            >
                <span class="shrink-0" aria-hidden="true">
                    <span class="flex items-center gap-1.5 whitespace-nowrap text-xs text-muted-color">
                        <span v-if="live" class="inline-flex shrink-0 items-center gap-[3px] rounded-[3px] bg-red-600 px-1 py-0.5 text-[0.5625rem] font-extrabold leading-none tracking-wide text-white" data-testid="home-stock-strip-live">
                            <span class="live-dot size-1 rounded-full bg-white" />LIVE
                        </span>
                        <i v-else class="pi shrink-0 text-[0.6875rem]" :class="session === 'DAY' ? 'pi-sun' : 'pi-moon'" />
                        <span data-testid="home-stock-strip-label">{{ sessionLabel }}</span>
                    </span>
                    <span v-if="loading" class="mt-1.5 block h-6 w-36 animate-pulse rounded bg-surface-200 dark:bg-surface-800" />
                    <span v-else class="mt-1 flex items-baseline gap-2.5 whitespace-nowrap">
                        <span class="text-2xl font-extrabold leading-tight tabular-nums text-color" data-testid="home-stock-strip-value">{{ valueText }}</span>
                        <span class="text-[0.8125rem] font-semibold tabular-nums" :class="UtilStock.toneClass(cur?.changePct ?? null)" data-testid="home-stock-strip-change">{{ changeText }}</span>
                    </span>
                </span>
                <svg v-if="chart" class="h-11 min-w-0 flex-1 @max-[52rem]:hidden" :class="UtilStock.toneClass(cur?.changePct ?? null)" viewBox="0 0 128 30" preserveAspectRatio="none" aria-hidden="true" data-testid="home-stock-strip-spark">
                    <defs>
                        <linearGradient :id="fillId" x1="0" y1="0" x2="0" y2="1">
                            <stop offset="0" stop-color="currentColor" stop-opacity="0.25" />
                            <stop offset="1" stop-color="currentColor" stop-opacity="0" />
                        </linearGradient>
                    </defs>
                    <line x1="0" x2="128" :y1="chart.base" :y2="chart.base" stroke="currentColor" stroke-opacity="0.35" stroke-dasharray="3 3" vector-effect="non-scaling-stroke" />
                    <polygon :points="`0,30 ${chart.points} 128,30`" :fill="`url(#${fillId})`" />
                    <polyline :points="chart.points" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" vector-effect="non-scaling-stroke" />
                </svg>
                <span v-else class="flex-1" aria-hidden="true" />
                <span class="w-px self-stretch bg-hairline" aria-hidden="true" />
                <span class="flex w-64 shrink-0 flex-col gap-2.5 text-xs text-muted-color" aria-hidden="true">
                    <span class="flex items-baseline gap-1.5 whitespace-nowrap">
                        <span>{{ t('home.stockStripFearGreed') }}</span>
                        <span class="text-base font-bold tabular-nums" :class="fear === null ? 'text-color' : UtilStock.fearGreedTone(fear)" data-testid="home-stock-strip-fear">{{ fearText }}</span>
                        <span v-if="fear !== null" class="font-semibold" :class="UtilStock.fearGreedTone(fear)">{{ t(`stock.fearGreedLevel.${UtilStock.fearGreedLevel(fear)}`) }}</span>
                        <span v-if="fearPrev !== null" class="ml-auto text-[0.6875rem]" data-testid="home-stock-strip-fear-prev">
                            {{ t('stock.fearGreedPastLabel.prevClose') }} <span class="tabular-nums">{{ Math.round(fearPrev) }}</span>
                        </span>
                    </span>
                    <span class="relative h-1.5 rounded-full" style="background: linear-gradient(90deg, var(--price-down) 0%, var(--p-surface-400) 50%, var(--price-up) 100%)">
                        <span v-if="fear !== null" class="absolute top-1/2 size-3 -translate-x-1/2 -translate-y-1/2 rounded-full border-[3px] border-surface-800 bg-surface-0 dark:border-surface-0 dark:bg-surface-900" :style="{ left: `${Math.min(100, Math.max(0, fear))}%` }" />
                    </span>
                </span>
                <i class="pi pi-angle-right shrink-0 text-xs text-muted-color" aria-hidden="true" />
            </NuxtLink>
            <template v-if="vote">
                <span class="w-px self-stretch bg-hairline @max-[40rem]:hidden" aria-hidden="true" />
                <div class="flex shrink-0 items-center gap-2 @max-[40rem]:hidden" data-testid="home-stock-vote">
                    <NuxtLink to="/stock" class="mr-1 min-w-0 focus-visible:outline-2 focus-visible:outline-primary" data-testid="home-stock-vote-question">
                        <span class="block max-w-52 truncate text-sm font-bold">{{ vote.question }}</span>
                        <span class="mt-0.5 block text-[0.6875rem] text-muted-color" aria-live="polite">{{ voted ? t('stock.voteRatio', { up: `${share.up}%`, down: `${share.down}%` }) : t('home.stockStripVoteHint') }}</span>
                    </NuxtLink>
                    <button
                        v-for="c in CHOICES"
                        :key="c"
                        type="button"
                        class="inline-flex h-8 shrink-0 cursor-pointer items-center justify-center gap-1 rounded-lg border px-2.5 text-xs font-bold focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary disabled:cursor-default"
                        :class="[c === 'UP' ? 'price-up' : 'price-down', vote.mine === c ? '' : 'border-hairline-strong']"
                        :style="vote.mine === c ? { borderColor: `var(--price-${c === 'UP' ? 'up' : 'down'})`, background: `var(--price-${c === 'UP' ? 'up' : 'down'}-soft-bg)` } : undefined"
                        :aria-pressed="vote.mine === c"
                        :disabled="voteBusy || voted"
                        :data-testid="`home-stock-vote-${c}`"
                        @click="choose(c)"
                    >
                        <span aria-hidden="true">{{ c === 'UP' ? '▲' : '▼' }}</span>
                        <span>{{ c === 'UP' ? t('stock.voteUp') : t('stock.voteDown') }}</span>
                        <span v-if="voted" class="tabular-nums">{{ c === 'UP' ? share.up : share.down }}%</span>
                        <span v-if="vote.mine === c" class="sr-only">({{ t('stock.voteMine') }})</span>
                    </button>
                </div>
            </template>
        </div>
    </GadgetFrame>
</template>

<script setup lang="ts">
import type { Gadget } from '~/composables/gadget/api/useGadgetApi.types';
import type { StockDay, StockNight, StockSentiment, StockVote, StockVoteChoice } from '~/composables/stock/api/useStockApi.types';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilStock from '~/utils/util-stock';

interface Props {
    gadget: Gadget;
}

const props = withDefaults(defineProps<Props>(), {});

const { t } = useI18n();
const api = useStockApi();
const { user } = useAuth();
const { prompt } = useLoginPrompt();
const toast = useAppToast();

/** 한 열(모바일) — 글 카드와 같은 면 + 투표 줄 */
const cards = useGadgetStacked();

const title = computed(() => props.gadget.title || t('home.stockStripTitle'));

const night = ref<StockNight | null>(null);
const day = ref<StockDay | null>(null);
const sentiment = ref<StockSentiment | null>(null);
const loading = ref(true);

/** 주간·야간 — 불장연구소 카드와 같은 규칙 */
const session = computed(() => UtilStock.autoSession(day.value, night.value));
const cur = computed<StockNight | null>(() => (session.value === 'DAY' ? day.value : night.value) ?? day.value ?? night.value);
/** 고른 장이 진행 중인가 — 빨간 「LIVE」 배지 */
const live = computed(() => cur.value?.state === 'LIVE');
/** 모바일 값 줄 이름 — 야간이면 「코스피200 야선 추정」, 주간이면 「코스피200 주간 추정」(실제 지수로 보이지 않게) */
const sessionLabel = computed(() => (session.value === 'DAY' ? t('home.stockStripDay') : t('home.stockStripNight')));
const valueText = computed(() => (cur.value ? UtilStock.value(cur.value.value, 2) : UtilStock.NO_CHANGE));
/** 코스피 공포·탐욕(자체 지수) — 없거나 묵었으면 null */
const fear = computed(() => sentiment.value?.kospi?.value ?? null);
/** 직전 마감 공포·탐욕 — 없으면 null(칸을 그리지 않는다) */
const fearPrev = computed(() => sentiment.value?.kospi?.previous ?? null);
/** 「▼ 16.70 (−2.02%)」 — 기준 종가가 없으면 「—」 */
const changeText = computed(() => {
    const c = cur.value?.change ?? null;
    const pct = UtilStock.pct(cur.value?.changePct ?? null);
    if (c === null) return pct;
    return `${c > 0 ? '▲' : c < 0 ? '▼' : ''} ${UtilStock.value(Math.abs(c), 2)} (${pct})`.trim();
});
const fearText = computed(() => (fear.value === null ? UtilStock.NO_CHANGE : String(Math.round(fear.value))));

/** 오늘 흐름 그림(128 × 30) — 고른 장의 5분 값, 점선은 기준 종가(없으면 첫 값). 값이 둘 미만이면 그리지 않는다 */
const chart = computed<{ points: string; base: number } | null>(() => {
    const pts = cur.value?.points ?? [];
    if (pts.length < 2) return null;
    const values = pts.map((p) => p.v);
    const baseValue = cur.value?.dayClose ?? (values[0] as number);
    const min = Math.min(baseValue, ...values);
    const max = Math.max(baseValue, ...values);
    const span = max - min || 1;
    const y = (v: number): number => Math.round((2 + (1 - (v - min) / span) * 26) * 10) / 10;
    return {
        points: values.map((v, i) => `${Math.round((i / (values.length - 1)) * 1280) / 10},${y(v)}`).join(' '),
        base: y(baseValue),
    };
});
/** 그라데이션 id — 한 화면에 띠가 둘(PC·모바일 미리보기 등)이어도 겹치지 않게 */
const fillId = `stock-strip-fill-${useId()}`;

const ariaLabel = computed(() => {
    const parts = [title.value, `${live.value ? 'LIVE ' : ''}${t('stock.sessionTitle')} ${valueText.value} ${UtilStock.pct(cur.value?.changePct ?? null)}`];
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

// ── 오늘의 투표(모바일 줄) — 불장연구소 화면과 같은 API ──
const CHOICES: readonly StockVoteChoice[] = ['UP', 'DOWN'];
const vote = ref<StockVote | null>(null);
const voteBusy = ref(false);
const voted = computed(() => vote.value?.mine != null);
const share = computed(() => (vote.value ? UtilStock.voteShare(vote.value) : { up: 50, down: 50, total: 0 }));
/** 못 받으면 줄을 그리지 않는다(값 줄은 그대로) */
async function loadVote(): Promise<void> {
    try {
        vote.value = await api.vote();
    } catch {
        vote.value = null;
    }
}
async function choose(choice: StockVoteChoice): Promise<void> {
    if (!vote.value || voteBusy.value) return;
    if (!user.value) {
        prompt('vote');
        return;
    }
    voteBusy.value = true;
    try {
        vote.value = await api.castVote({ voteId: vote.value.id, choice });
    } catch (e) {
        toast.error(UtilBoardMessages.of(t, e));
    } finally {
        voteBusy.value = false;
    }
}
// PC·모바일 모두 받는다(PC 가로 한 장에도 투표 — 사용자 2026-12-11 시안 안 1) — 로그인·로그아웃하면 내 선택(`mine`)이 바뀌므로 다시 받는다
watch(
    () => user.value?.id ?? null,
    () => {
        if (import.meta.client) void loadVote();
    },
);

/** 1분마다 다시 — 추정 값은 서버가 5분 흐름으로 모은다 */
const REFRESH_MS = 60_000;
let timer: ReturnType<typeof setInterval> | null = null;
onMounted(() => {
    void load();
    void loadVote();
    timer = setInterval(() => {
        if (document.visibilityState === 'visible') void load();
    }, REFRESH_MS);
});
onBeforeUnmount(() => {
    if (timer) clearInterval(timer);
});
</script>

<style scoped>
/* LIVE 배지 안 흰 점 — 깜빡인다(불장연구소 실시간 표시와 같은 1.6초 박자). 움직임 줄이기 설정이면 멈춘다 */
.live-dot {
    animation: live-dot 1.6s ease-in-out infinite;
}
@keyframes live-dot {
    0%,
    100% {
        opacity: 1;
    }
    50% {
        opacity: 0.25;
    }
}
@media (prefers-reduced-motion: reduce) {
    .live-dot {
        animation: none;
    }
}
</style>
