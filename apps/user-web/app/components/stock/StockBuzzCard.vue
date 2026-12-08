<template>
    <!--
        높이는 부르는 쪽이 고정할 수 있다(PC lg 이상) — 줄 목록이 남는 높이를 쓰고 넘치면 안에서 스크롤한다(높이를 주지 않으면 내용 높이).
        커뮤니티 화제 종목(stock-page-contract, 시안) — 머리(아이콘 · 제목 · 「언급 24시간 · 등락은 최근 종가」) + 줄(순위 · 이름 · 언급 막대 · 언급 수 · 등락률).
        줄은 단추 — 누르면 그 종목을 고른다(`select`, 차트·이야기가 바뀐다). 고른 종목 줄은 옅은 바탕 + `aria-pressed`. 막대는 첫째(가장 많이 언급)를 100 으로 맞춘 꾸밈.
        `narrowLg` 이면 lg 이상(채팅 옆 16rem 칸)에서 막대를 빼고 이름이 남는 폭을 쓴다(이름 · 횟수 · 등락만). 머리 오른쪽 설명은 머리 아래 한 줄로 내린다. 늘어난 높이를 받으면 줄 목록 아래가 빈다(카드는 위에서부터 채운다).
    -->
    <section class="gadget-card flex flex-col" :aria-labelledby="headingId" data-testid="stock-buzz">
        <div class="gadget-head flex h-11 min-w-0 shrink-0 items-center gap-1.5 md:h-12">
            <i class="pi pi-bolt text-sm text-primary" aria-hidden="true" />
            <h2 :id="headingId" class="m-0 shrink-0 text-base font-bold">{{ t('stock.buzzTitle') }}</h2>
            <span class="flex-1" />
            <span class="min-w-0 truncate text-xs text-muted-color" :class="narrowLg ? 'lg:hidden' : ''">{{ t('stock.buzzNote') }}</span>
        </div>
        <p v-if="narrowLg" class="m-0 -mt-1 mb-1 hidden truncate text-[0.6875rem] text-muted-color lg:block">{{ t('stock.buzzNote') }}</p>

        <div v-if="status === 'loading'" role="status" :aria-label="t('stock.buzzLoading')">
            <div v-for="n in 5" :key="n" class="flex items-center gap-3 py-2.5" aria-hidden="true">
                <div class="h-3.5 w-24 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                <div class="h-1.5 flex-1 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
            </div>
        </div>
        <ErrorState v-else-if="status === 'error'" :title="t('stock.buzzLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
        <EmptyState v-else-if="items.length === 0" :title="t('stock.buzzEmpty')" icon="pi pi-bolt" />
        <ol v-else class="m-0 min-h-0 flex-1 list-none overflow-y-auto md:overscroll-contain p-0 [scrollbar-width:thin]">
            <li v-for="(item, i) in items" :key="item.key">
                <!-- 시세 항목만 누르면 차트(국내 상장사 `kr:` 는 시세가 없어 누를 수 없고 등락 「—」) -->
                <component
                    :is="item.quoted ? 'button' : 'div'"
                    :type="item.quoted ? 'button' : undefined"
                    :class="[item.key === selected ? 'bg-surface-100 dark:bg-surface-800' : '', narrowLg ? 'lg:gap-2' : '', item.quoted ? 'cursor-pointer hover:bg-surface-100 dark:hover:bg-surface-800' : '']"
                    class="flex w-full items-center gap-2.5 rounded-lg px-1.5 py-2 text-left text-[0.8125rem] focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                    :aria-pressed="item.quoted ? item.key === selected : undefined"
                    :data-testid="`stock-buzz-${item.key}`"
                    @click="item.quoted && emit('select', item.key)"
                >
                    <span class="w-4 shrink-0 font-extrabold tabular-nums text-primary">{{ i + 1 }}</span>
                    <span class="w-28 shrink-0 truncate font-semibold" :class="narrowLg ? 'lg:w-auto lg:min-w-0 lg:flex-1 lg:shrink' : ''">{{ localizedName(item.name, item.nameEn) }}</span>
                    <span class="h-1.5 min-w-8 flex-1 overflow-hidden rounded-full bg-surface-200 dark:bg-surface-700" :class="narrowLg ? 'lg:hidden' : ''" aria-hidden="true">
                        <span class="block h-full rounded-full bg-primary" :style="{ width: `${UtilStock.barWidth(item.mentions, max)}%` }" />
                    </span>
                    <span class="w-10 shrink-0 text-right text-xs tabular-nums text-muted-color" :class="narrowLg ? 'lg:w-auto' : ''">{{ t('stock.buzzMentions', { n: item.mentions }) }}</span>
                    <span class="w-14 shrink-0 text-right text-xs font-bold tabular-nums" :class="[UtilStock.toneClass(item.changePct), narrowLg ? 'lg:w-12' : '']">{{ UtilStock.pct(item.changePct) }}</span>
                </component>
            </li>
        </ol>
    </section>
</template>

<script setup lang="ts">
import type { StockBuzzItem } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';

interface Props {
    items: StockBuzzItem[];
    status: 'loading' | 'ready' | 'error';
    errorMessage?: string;
    /** 고른 항목 키 */
    selected?: string;
    /** lg 이상에서 좁은 칸(16rem)에 놓인다 — 막대를 빼고 이름 · 횟수 · 등락만 */
    narrowLg?: boolean;
}

const props = withDefaults(defineProps<Props>(), { errorMessage: '', selected: '', narrowLg: false });

const emit = defineEmits<{ select: [key: string]; retry: [] }>();

const { t } = useI18n();
const { localizedName } = useLocalizedName();
const headingId = useId();

const max = computed(() => Math.max(0, ...props.items.map((i) => i.mentions)));
</script>
