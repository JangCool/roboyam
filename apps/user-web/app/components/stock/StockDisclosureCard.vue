<template>
    <!--
        공시 소식(stock-page-contract) — 머리(아이콘 · 「공시 소식」 · 「더보기 ›」 공시 소식 화면) + 공시 줄(시각 · 종류 칩 · 회사 · 공시 이름) + 출처 한 줄(오른쪽 「DART ›」 새 탭).
        시각은 오늘(표시 시간대)이면 `09:05`, 그 전이면 짧은 날짜(`12.04`). 줄 전체가 DART 원문(새 탭)으로 간다.
        종류 칩은 옅은 회색 하나(색으로 뜻을 나누지 않는다 — 글자로 읽는다). 회사 이름은 굵게, 공시 이름은 한 줄 말줄임.
        부모가 높이를 고정하면(lg 이상) 줄 목록이 남는 높이를 채우고 넘치는 줄은 잘린다 · 출처 줄은 카드 맨 아래에 붙는다.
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
        <EmptyState v-else-if="items.length === 0" class="min-h-0 flex-1" :title="t('stock.disclosuresEmpty')" icon="pi pi-megaphone" />
        <ul v-else class="m-0 min-h-0 flex-1 list-none overflow-hidden p-0">
            <li v-for="d in items" :key="d.rcpNo" class="border-t border-hairline first:border-t-0">
                <a
                    :href="UtilStock.dartUrl(d.rcpNo)"
                    target="_blank"
                    rel="noopener noreferrer"
                    class="group flex min-w-0 items-center gap-2 py-2 text-[0.8125rem] focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                    data-testid="stock-disclosure"
                >
                    <span class="w-10 shrink-0 tabular-nums text-muted-color">{{ when(d.at) }}</span>
                    <span class="inline-flex shrink-0 items-center rounded bg-surface-100 px-1.5 py-0.5 text-[0.6875rem] font-semibold leading-none text-muted-color dark:bg-surface-800">{{ t(`stock.disclosureKind.${d.kind}`) }}</span>
                    <span class="max-w-[7rem] shrink-0 truncate font-bold">{{ d.corpName }}</span>
                    <span class="min-w-0 flex-1 truncate group-hover:underline">{{ d.title }}</span>
                    <span class="sr-only">{{ t('stock.newTab') }}</span>
                </a>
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
}

withDefaults(defineProps<Props>(), { errorMessage: '', rows: 6 });

const emit = defineEmits<{ retry: [] }>();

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
