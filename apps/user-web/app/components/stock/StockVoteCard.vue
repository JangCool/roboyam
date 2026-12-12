<template>
    <!--
        오늘의 투표(stock-page-contract) — 질문(서버 문구) + 「오른다」·「내린다」 단추. 참여 수는 늘 보이고, 고르면(내 선택이 있으면) 비율 막대 · 단추 안 비율이 보인다.
        고르기 전에는 비율을 보이지 않는다(따라 고르지 않게). 비회원이 고르면 부르는 쪽이 로그인 안내 시트(`useLoginPrompt`)를 띄운다 — 이 부품은 `choose` 만 알린다.
        오름 빨강 · 내림 파랑(`--price-up`·`--price-down`), 늘 글자와 함께.
        `compactLg` 이면 lg 이상(어제 결과와 위아래로 채팅 옆에 놓일 때)에서 낮게 — 질문 · 단추 · 안내 사이를 좁히고 단추를 낮추고 안내를 한 줄로 줄인다(모바일 가로 줄 카드 모양은 그대로).
        투표한 뒤에는 비율 막대가 생기는 만큼 안내 줄을 화면에서 빼고(화면 읽기 프로그램에는 남긴다) 부르는 쪽 고정 높이 안에 들어가게 한다.
        아래 「지난 결과」(사용자 2026-12-07) — 오늘 것을 뺀 최근 일별 결과 줄(날짜 · 다수 예측 쪽과 비율 · 실제 코스피200 등락 · 판정 칩)과 [전체 보기 ›](창 — 일별 · 주별 · 월별, 부르는 쪽이 연다).
        모바일 가로 줄 카드에서는 줄을 빼고 머리 줄과 [전체 보기 ›]만 둔다(옆 카드와 높이를 맞춘다).
        md 이상(사용자 2026-12-13): 지난 결과 줄을 빼고 안내 줄 오른쪽에 「지난 결과 전체 보기 ›」만 둔다 · 카드가 옆 카드(공포·탐욕) 높이로 늘어나면 「오른다」·「내린다」 단추가 남는 높이를 채운다(15px 글자).
    -->
    <section class="gadget-card md:flex md:flex-col" :aria-labelledby="headingId" data-testid="stock-vote">
        <div class="gadget-head flex h-11 min-w-0 items-center gap-1.5 md:h-12">
            <i class="pi pi-check-square text-sm text-primary" aria-hidden="true" />
            <h2 :id="headingId" class="m-0 truncate text-base font-bold">{{ t('stock.voteTitle') }}</h2>
            <span class="flex-1" />
            <span v-if="vote" class="shrink-0 text-xs tabular-nums text-muted-color">{{ t('stock.voteParticipants', { n: share.total.toLocaleString('en-US') }) }}</span>
        </div>

        <div v-if="status === 'loading'" role="status" :aria-label="t('stock.voteLoading')">
            <div class="h-4 w-2/3 animate-pulse rounded bg-surface-100 dark:bg-surface-800" aria-hidden="true" />
            <div class="mt-3 h-9 animate-pulse rounded-lg bg-surface-100 dark:bg-surface-800" aria-hidden="true" />
        </div>
        <ErrorState v-else-if="status === 'error' || !vote" :title="t('stock.voteLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
        <template v-else>
            <p class="m-0 text-sm font-semibold" :class="compactLg ? 'lg:text-[0.8125rem] lg:leading-snug' : ''" data-testid="stock-vote-question">{{ vote.question }}</p>

            <div v-if="voted" class="mt-2.5 flex h-2 overflow-hidden rounded-full" :class="compactLg ? 'lg:mt-2 lg:h-1.5' : ''" role="img" :aria-label="t('stock.voteRatio', { up: `${share.up}%`, down: `${share.down}%` })" data-testid="stock-vote-bar">
                <span class="h-full" :style="{ width: `${share.up}%`, background: 'var(--price-up)' }" />
                <span class="h-full flex-1" :style="{ background: 'var(--price-down)' }" />
            </div>

            <div class="mt-2.5 flex gap-1.5 md:min-h-0 md:flex-1" :class="compactLg ? 'lg:mt-2' : ''">
                <button
                    v-for="c in CHOICES"
                    :key="c"
                    type="button"
                    class="inline-flex h-9 flex-1 cursor-pointer items-center justify-center gap-1.5 rounded-lg border text-[0.8125rem] font-bold md:h-auto md:min-h-9 md:text-[0.9375rem] focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary disabled:cursor-default"
                    :class="[c === 'UP' ? 'price-up' : 'price-down', vote.mine === c ? '' : 'border-hairline-strong', compactLg ? 'lg:h-8' : '']"
                    :style="vote.mine === c ? { borderColor: `var(--price-${c === 'UP' ? 'up' : 'down'})`, background: `var(--price-${c === 'UP' ? 'up' : 'down'}-soft-bg)` } : undefined"
                    :aria-pressed="vote.mine === c"
                    :disabled="busy || voted"
                    :data-testid="`stock-vote-${c}`"
                    @click="emit('choose', c)"
                >
                    <span>{{ c === 'UP' ? t('stock.voteUp') : t('stock.voteDown') }}</span>
                    <span v-if="voted" class="tabular-nums">{{ c === 'UP' ? share.up : share.down }}%</span>
                    <span v-if="vote.mine === c" class="sr-only">({{ t('stock.voteMine') }})</span>
                </button>
            </div>
            <!-- 안내 한 줄 + 오른쪽 끝 「채팅에 인용」(사용자 2026-12-09 「아래로」 — 오늘 투표 묶음의 아래 오른쪽) -->
            <div class="mt-2 flex min-w-0 items-center gap-2" :class="compactLg ? 'lg:mt-1.5' : ''">
                <p class="m-0 min-w-0 flex-1 text-[0.6875rem] text-muted-color" :class="compactLg ? (voted ? 'lg:sr-only' : 'lg:truncate') : ''" aria-live="polite">{{ voted ? t('stock.voteDone') : t('stock.voteHint') }}</p>
                <button
                    type="button"
                    class="shrink-0 cursor-pointer whitespace-nowrap rounded text-xs text-muted-color hover:text-color hover:underline focus-visible:outline-2 focus-visible:outline-primary max-md:hidden"
                    aria-haspopup="dialog"
                    data-testid="stock-vote-history-all-md"
                    @click="emit('history')"
                >
                    {{ t('stock.voteHistoryAllLong') }} ›
                </button>
                <StockChatQuoteButton small :label="vote.question" class="-my-1 max-md:ml-auto" data-testid="stock-vote-quote" @quote="emit('quote', `vote:${vote.id}`)" />
            </div>
        </template>

        <!-- 지난 결과 — 투표를 못 불러와도 보인다 -->
        <div class="mt-2.5 border-t border-hairline pt-2 md:hidden" data-testid="stock-vote-history">
            <div class="flex min-w-0 items-center gap-2">
                <h3 class="m-0 text-[0.8125rem] font-bold">{{ t('stock.voteHistoryTitle') }}</h3>
                <span class="flex-1" />
                <button
                    type="button"
                    class="shrink-0 cursor-pointer whitespace-nowrap rounded text-xs text-muted-color hover:text-color hover:underline focus-visible:outline-2 focus-visible:outline-primary"
                    aria-haspopup="dialog"
                    data-testid="stock-vote-history-all"
                    @click="emit('history')"
                >
                    {{ t('stock.voteHistoryAll') }} ›
                </button>
            </div>
            <div class="max-md:hidden">
                <div v-if="historyStatus === 'loading'" role="status" :aria-label="t('stock.voteHistoryLoading')">
                    <div v-for="n in 3" :key="n" class="mt-1.5 h-3.5 animate-pulse rounded bg-surface-100 dark:bg-surface-800" aria-hidden="true" />
                </div>
                <p v-else-if="historyStatus === 'error'" class="m-0 mt-1 flex items-center gap-2 text-xs text-muted-color">
                    <span class="min-w-0 flex-1 truncate">{{ t('stock.voteHistoryLoadFailed') }}</span>
                    <button type="button" class="shrink-0 cursor-pointer font-semibold text-primary hover:underline focus-visible:outline-2 focus-visible:outline-primary" @click="emit('retryHistory')">
                        {{ t('common.retry') }}
                    </button>
                </p>
                <p v-else-if="history.length === 0" class="m-0 mt-1 text-xs text-muted-color">{{ t('stock.voteHistoryEmpty') }}</p>
                <ol v-else class="m-0 mt-0.5 list-none p-0" data-testid="stock-vote-history-rows">
                    <li v-for="day in history" :key="day.date" class="flex min-w-0 items-center gap-1.5 py-[0.1875rem] text-xs tabular-nums">
                        <span class="w-8 shrink-0 text-muted-color">{{ UtilStock.monthDay(day.date) }}</span>
                        <span class="w-[4.25rem] shrink-0 truncate font-semibold" :class="majorityClass(day)">
                            <span class="sr-only">{{ t('stock.voteHistoryMajority') }} </span>{{ majorityLabel(day) }}
                        </span>
                        <span class="min-w-0 flex-1 truncate text-right" :class="UtilStock.toneClass(day.actualChangePct)">
                            <span class="sr-only">{{ t('stock.voteHistoryActual') }} </span>{{ UtilStock.pct(day.actualChangePct, 1) }}
                        </span>
                        <StockVoteOutcomeBadge :day="day" />
                    </li>
                </ol>
            </div>
        </div>
    </section>
</template>

<script setup lang="ts">
import type { StockVote, StockVoteChoice, StockVoteHistoryDay } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';

interface Props {
    vote: StockVote | null;
    status: 'loading' | 'ready' | 'error';
    errorMessage?: string;
    /** 투표를 보내는 중 */
    busy?: boolean;
    /** lg 이상에서 낮게(채팅 옆 세로 묶음 위 칸) */
    compactLg?: boolean;
    /** 지난 결과(오늘 것 뺀 최근 일별 — 최근 순) */
    history?: StockVoteHistoryDay[];
    historyStatus?: 'loading' | 'ready' | 'error';
}

const props = withDefaults(defineProps<Props>(), { errorMessage: '', busy: false, compactLg: false, history: () => [], historyStatus: 'loading' });

const emit = defineEmits<{ choose: [choice: StockVoteChoice]; retry: []; retryHistory: []; history: []; quote: [ref: string] }>();

const CHOICES: readonly StockVoteChoice[] = ['UP', 'DOWN'];

const { t } = useI18n();
const headingId = useId();

const voted = computed(() => props.vote?.mine != null);
const share = computed(() => (props.vote ? UtilStock.voteShare(props.vote) : { up: 50, down: 50, total: 0 }));

/** 다수 예측 칸 — 표가 많은 쪽과 그 비율(같으면 반반, 투표가 없으면 「—」) */
function majorityLabel(day: StockVoteHistoryDay): string {
    if (day.upPct === null || day.upCount + day.downCount === 0) return UtilStock.NO_CHANGE;
    if (day.upCount === day.downCount) return t('stock.voteHistoryTie');
    return day.upCount > day.downCount ? `${t('stock.voteUp')} ${day.upPct}%` : `${t('stock.voteDown')} ${100 - day.upPct}%`;
}
function majorityClass(day: StockVoteHistoryDay): string {
    if (day.upCount === day.downCount) return 'text-muted-color';
    return day.upCount > day.downCount ? 'price-up' : 'price-down';
}
</script>
