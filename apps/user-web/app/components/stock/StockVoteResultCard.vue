<template>
    <!--
        어제 결과 · 적중왕(stock-page-contract, 시안 — 오늘의 투표 옆 칸).
        위 = 직전 거래일 투표: 「12.04 투표 · 1,187명」 + 오른다/내린다 비율 막대(빨강 · 파랑, 늘 글자와 함께) + 「실제 코스피 −5.01%」 · 「다수 예측 적중/빗나감」.
        아래 = 이번 주 적중왕 다섯(순위 · 닉네임(누르면 회원 메뉴 — `AuthorMenuName`) · 맞힌 수/투표 수). 맨 아래 한 줄은 회원이면 「내 적중 3/5 · 연속 2일」, 비회원이면 로그인 안내.
        빈 상태: 어제 결과 · 적중왕이 둘 다 비면 두 자리를 합쳐 가운데에 아이콘 + 「오늘 투표에 참여하면 내일 여기서 결과를 볼 수 있어요」 하나, 하나만 비면 그 자리에 한 줄 안내.
        맨 아래 줄은 회원 — 기록이 있으면 「내 적중 3/5 · 연속 2일」, 없으면 「투표하면 내 적중 기록이 쌓여요」, 비회원 — 로그인 안내(빈 상태에서도 그대로).
        높이는 부르는 쪽이 고정할 수 있다(PC lg 이상) — 적중왕 목록이 남는 높이를 쓰고 넘치면 그 목록만 안에서 스크롤한다(높이를 주지 않으면 내용 높이).
        불러오는 중 · 오류(다시 시도)를 다룬다.
    -->
    <section class="gadget-card flex flex-col" :aria-labelledby="headingId" data-testid="stock-vote-result">
        <div class="gadget-head flex h-11 min-w-0 items-center gap-1.5 md:h-12">
            <i class="pi pi-trophy text-sm text-primary" aria-hidden="true" />
            <h2 :id="headingId" class="m-0 truncate text-base font-bold">{{ t('stock.voteResultTitle') }}</h2>
        </div>

        <div v-if="status === 'loading'" role="status" :aria-label="t('stock.voteResultLoading')">
            <div class="h-3.5 w-2/3 animate-pulse rounded bg-surface-100 dark:bg-surface-800" aria-hidden="true" />
            <div class="mt-2.5 h-2 animate-pulse rounded-full bg-surface-100 dark:bg-surface-800" aria-hidden="true" />
            <div v-for="n in 4" :key="n" class="mt-2.5 h-3.5 animate-pulse rounded bg-surface-100 dark:bg-surface-800" aria-hidden="true" />
        </div>
        <ErrorState v-else-if="status === 'error' || !result" :title="t('stock.voteResultLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
        <template v-else>
            <!-- 둘 다 비었을 때 — 안내 하나를 가운데에 -->
            <div v-if="!result.yesterday && result.leaders.length === 0" class="flex min-h-0 flex-1 flex-col items-center justify-center gap-2 py-4 text-center" data-testid="stock-vote-result-empty">
                <i class="pi pi-calendar-clock text-xl text-muted-color" aria-hidden="true" />
                <p class="m-0 text-xs leading-relaxed text-muted-color">{{ t('stock.voteResultAllEmpty') }}</p>
            </div>
            <template v-else>
            <!-- 어제 결과 -->
            <div v-if="result.yesterday" class="shrink-0" data-testid="stock-vote-yesterday">
                <p class="m-0 text-xs tabular-nums text-muted-color">{{ t('stock.voteResultDate', { date: UtilStock.monthDay(result.yesterday.date), n: result.yesterday.total.toLocaleString('en-US') }) }}</p>
                <div class="mt-1 flex justify-between text-xs font-bold tabular-nums">
                    <span class="price-up">{{ t('stock.voteUp') }} {{ result.yesterday.upPct }}%</span>
                    <span class="price-down">{{ t('stock.voteDown') }} {{ result.yesterday.downPct }}%</span>
                </div>
                <div class="mt-1 flex h-2 overflow-hidden rounded-full" role="img" :aria-label="t('stock.voteRatio', { up: `${result.yesterday.upPct}%`, down: `${result.yesterday.downPct}%` })">
                    <span class="h-full" :style="{ width: `${result.yesterday.upPct}%`, background: 'var(--price-up)' }" />
                    <span class="h-full flex-1" :style="{ background: 'var(--price-down)' }" />
                </div>
                <div class="mt-1.5 flex flex-wrap items-center gap-x-2 gap-y-1 text-xs">
                    <span class="font-semibold tabular-nums" :class="UtilStock.toneClass(result.yesterday.actualChangePct)">{{ t('stock.voteResultActual', { pct: UtilStock.pct(result.yesterday.actualChangePct) }) }}</span>
                    <span
                        class="inline-flex items-center rounded px-1.5 py-0.5 text-[0.6875rem] font-semibold leading-none"
                        :class="result.yesterday.hit ? 'bg-primary/10 text-primary' : 'bg-surface-100 text-muted-color dark:bg-surface-800'"
                        data-testid="stock-vote-hit"
                    >
                        {{ result.yesterday.hit ? t('stock.voteResultHit') : t('stock.voteResultMiss') }}
                    </span>
                </div>
            </div>
            <p v-else class="m-0 shrink-0 text-xs text-muted-color">{{ t('stock.voteResultNone') }}</p>

            <!-- 이번 주 적중왕 -->
            <h3 class="m-0 mt-3 shrink-0 border-t border-hairline pt-2.5 text-[0.8125rem] font-bold">{{ t('stock.voteLeadersTitle') }}</h3>
            <p v-if="result.leaders.length === 0" class="m-0 mt-1.5 shrink-0 text-xs text-muted-color">{{ t('stock.voteLeadersEmpty') }}</p>
            <ol v-else class="m-0 mt-1 min-h-0 flex-1 list-none overflow-y-auto md:overscroll-contain p-0 [scrollbar-width:thin]" data-testid="stock-vote-leaders">
                <li v-for="(leader, i) in result.leaders" :key="leader.memberId" class="flex min-w-0 items-center gap-2 py-1 text-[0.8125rem]">
                    <span class="w-4 shrink-0 font-extrabold tabular-nums text-primary">{{ i + 1 }}</span>
                    <span class="min-w-0 flex-1 truncate"><AuthorMenuName :member-id="leader.memberId" :name="leader.nickname" class="font-semibold" /></span>
                    <span class="shrink-0 text-xs tabular-nums text-muted-color">
                        <span aria-hidden="true">{{ t('stock.voteLeaderScore', { hits: leader.hits, total: leader.total }) }}</span>
                        <span class="sr-only">{{ t('stock.voteLeaderScoreLabel', { hits: leader.hits, total: leader.total }) }}</span>
                    </span>
                </li>
            </ol>
            </template>

            <!-- 내 기록 · 로그인 안내 — 카드 맨 아래에 붙는다(카드 높이가 남으면 남는 높이는 위에 둔다) -->
            <div class="mt-auto shrink-0 pt-2">
                <p v-if="member && result.me" class="m-0 rounded-lg bg-surface-50 px-2.5 py-1.5 text-xs font-semibold tabular-nums dark:bg-surface-800" data-testid="stock-vote-mine">
                    {{ t('stock.voteMyRecord', { hits: result.me.hits, total: result.me.total, streak: result.me.streak }) }}
                </p>
                <p v-else-if="member" class="m-0 rounded-lg bg-surface-50 px-2.5 py-1.5 text-xs text-muted-color dark:bg-surface-800" data-testid="stock-vote-mine-none">
                    {{ t('stock.voteMyNone') }}
                </p>
                <p v-else class="m-0 flex items-center gap-2 rounded-lg bg-surface-50 px-2.5 py-1.5 text-xs text-muted-color dark:bg-surface-800" data-testid="stock-vote-login">
                    <span class="min-w-0 flex-1">{{ t('stock.voteMyLogin') }}</span>
                    <NuxtLink :to="loginTo" class="shrink-0 font-semibold text-primary hover:underline focus-visible:outline-2 focus-visible:outline-primary">{{ t('stock.voteMyLoginButton') }}</NuxtLink>
                </p>
            </div>
        </template>
    </section>
</template>

<script setup lang="ts">
import type { RouteLocationRaw } from 'vue-router';
import type { StockVoteResult } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';

interface Props {
    result: StockVoteResult | null;
    status: 'loading' | 'ready' | 'error';
    errorMessage?: string;
    /** 로그인 회원 — 아니면 내 기록 대신 로그인 안내 */
    member?: boolean;
    /** 로그인 안내의 [로그인] 주소(돌아올 곳 포함) */
    loginTo: RouteLocationRaw;
}

withDefaults(defineProps<Props>(), { errorMessage: '', member: false });

const emit = defineEmits<{ retry: [] }>();

const { t } = useI18n();
const headingId = useId();
</script>
