<template>
    <!--
        오늘의 투표(stock-page-contract) — 질문(서버 문구) + 「오른다」·「내린다」 단추. 참여 수는 늘 보이고, 고르면(내 선택이 있으면) 비율 막대 · 단추 안 비율이 보인다.
        고르기 전에는 비율을 보이지 않는다(따라 고르지 않게). 비회원이 고르면 부르는 쪽이 로그인 안내 시트(`useLoginPrompt`)를 띄운다 — 이 부품은 `choose` 만 알린다.
        오름 빨강 · 내림 파랑(`--price-up`·`--price-down`), 늘 글자와 함께.
        `compactLg` 이면 lg 이상(어제 결과와 위아래로 채팅 옆에 놓일 때)에서 낮게 — 질문 · 단추 · 안내 사이를 좁히고 단추를 낮추고 안내를 한 줄로 줄인다(모바일 가로 줄 카드 모양은 그대로).
        투표한 뒤에는 비율 막대가 생기는 만큼 안내 줄을 화면에서 빼고(화면 읽기 프로그램에는 남긴다) 고정 높이(10rem) 안에 들어가게 한다.
    -->
    <section class="gadget-card" :aria-labelledby="headingId" data-testid="stock-vote">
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

            <div class="mt-2.5 flex gap-1.5" :class="compactLg ? 'lg:mt-2' : ''">
                <button
                    v-for="c in CHOICES"
                    :key="c"
                    type="button"
                    class="inline-flex h-9 flex-1 cursor-pointer items-center justify-center gap-1.5 rounded-lg border text-[0.8125rem] font-bold focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary disabled:cursor-default"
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
            <p class="m-0 mt-2 text-[0.6875rem] text-muted-color" :class="compactLg ? (voted ? 'lg:sr-only' : 'lg:mt-1.5 lg:truncate') : ''" aria-live="polite">{{ voted ? t('stock.voteDone') : t('stock.voteHint') }}</p>
        </template>
    </section>
</template>

<script setup lang="ts">
import type { StockVote, StockVoteChoice } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';

interface Props {
    vote: StockVote | null;
    status: 'loading' | 'ready' | 'error';
    errorMessage?: string;
    /** 투표를 보내는 중 */
    busy?: boolean;
    /** lg 이상에서 낮게(채팅 옆 세로 묶음 위 칸) */
    compactLg?: boolean;
}

const props = withDefaults(defineProps<Props>(), { errorMessage: '', busy: false, compactLg: false });

const emit = defineEmits<{ choose: [choice: StockVoteChoice]; retry: [] }>();

const CHOICES: readonly StockVoteChoice[] = ['UP', 'DOWN'];

const { t } = useI18n();
const headingId = useId();

const voted = computed(() => props.vote?.mine != null);
const share = computed(() => (props.vote ? UtilStock.voteShare(props.vote) : { up: 50, down: 50, total: 0 }));
</script>
