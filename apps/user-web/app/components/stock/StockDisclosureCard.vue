<template>
    <!--
        공시 소식(stock-page-contract) — 머리(아이콘 · 「공시 소식」 · 「더보기 ›」 공시 소식 화면) + 공시 줄(시각 · 종류 칩 · 회사 · 공시 이름) + 출처 한 줄(오른쪽 「DART ›」 새 탭).
        시각은 오늘(표시 시간대)이면 `09:05`, 그 전이면 짧은 날짜(`12.04`). 줄 전체가 DART 원문(새 탭)으로 간다.
        종류 칩은 옅은 회색 하나(색으로 뜻을 나누지 않는다 — 글자로 읽는다). 회사 이름은 굵게, 공시 이름은 한 줄 말줄임.
        부모가 높이를 고정하면(lg 이상) 줄 목록이 남는 높이를 채우고 넘치는 줄은 잘린다 · 출처 줄은 카드 맨 아래에 붙는다.
        `narrowXl` 이면 xl(오른쪽 좁은 열 — 경제 일정 아래)에서 시각 · 종류 · 회사를 윗줄, 공시 이름을 아랫줄로 둔다.
        불러오는 중 · 오류(다시 시도) · 빈 목록을 다룬다.
    -->
    <section class="gadget-card flex flex-col" :aria-labelledby="headingId" data-testid="stock-disclosures">
        <div class="gadget-head flex h-11 min-w-0 shrink-0 items-center gap-1.5 md:h-12">
            <i class="pi pi-megaphone text-sm text-primary" aria-hidden="true" />
            <h2 :id="headingId" class="m-0 truncate text-base font-bold">{{ t('stock.disclosuresTitle') }}</h2>
            <span class="flex-1" />
            <NuxtLink
                :to="UtilStock.DISCLOSURES_PATH"
                class="gadget-more shrink-0 whitespace-nowrap rounded text-[0.8125rem] text-muted-color hover:text-color hover:underline focus-visible:outline-2 focus-visible:outline-primary"
                data-testid="stock-disclosures-more"
            >
                {{ t('stock.disclosuresMore') }} ›
            </NuxtLink>
        </div>

        <div v-if="status === 'loading'" class="min-h-0 flex-1 overflow-hidden" role="status" :aria-label="t('stock.disclosuresLoading')">
            <div v-for="n in rows" :key="n" class="border-t border-hairline py-2.5 first:border-t-0" aria-hidden="true">
                <div class="h-3.5 animate-pulse rounded bg-surface-100 dark:bg-surface-800" :class="n % 2 ? 'w-11/12' : 'w-3/4'" />
            </div>
        </div>
        <ErrorState v-else-if="status === 'error'" class="min-h-0 flex-1" :title="t('stock.disclosuresLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
        <!-- 수집이 꺼져 있으면(DART 인증키 없음) 숨기지 않고 「준비 중」 안내(사용자 2026-12-13 「키 없어도 숨기지 말고 보여」) -->
        <EmptyState v-else-if="!configured" class="min-h-0 flex-1" :title="t('stock.disclosuresPreparing')" :description="t('stock.disclosuresPreparingHint')" icon="pi pi-megaphone" data-testid="stock-disclosures-preparing" />
        <EmptyState v-else-if="items.length === 0" class="min-h-0 flex-1" :title="t('stock.disclosuresEmpty')" icon="pi pi-megaphone" />
        <ul v-else class="m-0 min-h-0 flex-1 list-none overflow-hidden p-0">
            <li v-for="d in items" :key="d.rcpNo" class="flex items-center gap-0.5 border-t border-hairline first:border-t-0">
                <a
                    :href="UtilStock.dartUrl(d.rcpNo)"
                    target="_blank"
                    rel="noopener noreferrer"
                    class="group flex min-w-0 flex-1 items-center gap-2 py-2 text-[0.8125rem] focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                    :class="narrowXl ? 'xl:flex-wrap xl:gap-y-0.5' : ''"
                    data-testid="stock-disclosure"
                >
                    <span class="w-10 shrink-0 tabular-nums text-muted-color">{{ when(d.at) }}</span>
                    <span class="inline-flex shrink-0 items-center rounded bg-surface-100 px-1.5 py-0.5 text-[0.6875rem] font-semibold leading-none text-muted-color dark:bg-surface-800">{{ t(`stock.disclosureKind.${d.kind}`) }}</span>
                    <span class="max-w-[7rem] shrink-0 truncate font-bold">{{ d.corpName }}</span>
                    <span class="min-w-0 flex-1 truncate group-hover:underline" :class="narrowXl ? 'xl:basis-full xl:pl-12' : ''">{{ d.title }}</span>
                    <span class="sr-only">{{ t('stock.newTab') }}</span>
                </a>
                <!-- 채팅에 인용(사용자 2026-12-09) — 이 화면 채팅 입력 줄에 붙인다 -->
                <StockChatQuoteButton :label="`${d.corpName} ${d.title}`" data-testid="stock-disclosure-quote" @quote="emit('quote', d.rcpNo)" />
            </li>
        </ul>

        <p class="m-0 mt-auto flex shrink-0 items-center gap-2 border-t border-hairline pt-2 text-[0.6875rem] leading-relaxed text-muted-color" data-testid="stock-disclosures-source">
            <span class="min-w-0 flex-1 truncate">{{ t('stock.disclosuresSource') }}</span>
            <a
                :href="UtilStock.DART_HOME"
                target="_blank"
                rel="noopener noreferrer"
                class="shrink-0 rounded hover:text-color hover:underline focus-visible:outline-2 focus-visible:outline-primary"
                data-testid="stock-disclosures-dart"
            >
                {{ t('stock.disclosuresToDart') }} ›<span class="sr-only"> {{ t('stock.newTab') }}</span>
            </a>
        </p>
    </section>
</template>

<script setup lang="ts">
import type { StockDisclosure } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';

interface Props {
    items: StockDisclosure[];
    status: 'loading' | 'ready' | 'error';
    errorMessage?: string;
    /** 불러오는 중 자리 줄 수 */
    rows?: number;
    /** 수집이 켜져 있는가(DART 인증키 있음) — 꺼져 있으면 「준비 중」 안내 */
    configured?: boolean;
    /** xl 오른쪽 좁은 열 — 공시 이름을 아랫줄로 */
    narrowXl?: boolean;
}

withDefaults(defineProps<Props>(), { errorMessage: '', rows: 6, configured: true, narrowXl: false });

const emit = defineEmits<{
    retry: [];
    /** 채팅에 인용 — 접수번호 */
    quote: [rcpNo: string];
}>();

const { t } = useI18n();
const time = useDisplayTime();
const headingId = useId();

/** 오늘(표시 시간대) 공시는 시각, 그 전은 짧은 날짜 */
function when(iso: string): string {
    const then = time.value.parts(iso);
    const now = time.value.parts(new Date().toISOString());
    const sameDay = !!then && !!now && then.y === now.y && then.mo === now.mo && then.d === now.d;
    return sameDay ? time.value.clock(iso) : time.value.shortDate(iso);
}
</script>
