<template>
    <!--
        시세 목록 탭(stock-page-contract, 시안 왼쪽 위 「지금 / 관심 ★ / 전체」) — 탭은 화면 상태다(주소에 넣지 않는다 — 모바일 `?tab=` 과 겹친다).
          · 지금(기본): 기본 묶음(해외 추정가 · 미국 주식 · 코인). 모바일은 장 시간에 맞는 줄만 보이고 나머지는 「더보기」(`UtilStock.mobileKeep`).
          · 관심 ★: 별로 담은 항목만 담은 차례로 한 덩어리. 비회원이 누르면 탭을 바꾸지 않고 로그인 안내(`login`). 비면 「☆ 를 눌러 …」 안내.
          · 전체: 위에 검색(이름·영문명·코드 — 초성 검색은 하지 않는다) + 기본 묶음과 코스피·코스닥 주요 종목. 맞는 줄이 없으면 빈 안내.
        「관심」·「전체」는 전체 목록이 있어야 해서 처음 열 때 `need-universe` 를 알린다(받기는 부르는 쪽). 줄 고르기·별은 그대로 위로 알린다.
    -->
    <div class="min-w-0">
        <div class="flex gap-1 px-1 pb-2" role="group" :aria-label="t('stock.listTabs')" data-testid="stock-list-tabs">
            <button
                v-for="lt in UtilStock.LIST_TABS"
                :key="lt"
                type="button"
                class="inline-flex min-h-7 cursor-pointer items-center rounded-full px-2.5 text-xs font-semibold leading-none focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                :class="lt === listTab ? 'bg-surface-800 text-surface-0 dark:bg-surface-100 dark:text-surface-900' : 'bg-surface-100 text-muted-color hover:text-color dark:bg-surface-800'"
                :aria-pressed="lt === listTab"
                :data-testid="`stock-list-tab-${lt}`"
                @click="pick(lt)"
            >
                {{ t(`stock.listTab.${lt}`) }}
            </button>
        </div>

        <div v-if="listTab === 'ALL'" class="px-1 pb-2">
            <label :for="searchId" class="sr-only">{{ t('stock.searchLabel') }}</label>
            <input
                :id="searchId"
                v-model="query"
                type="search"
                :placeholder="t('stock.searchPlaceholder')"
                autocomplete="off"
                enterkeyhint="search"
                class="h-9 w-full rounded-lg border border-hairline-strong bg-surface-50 px-2.5 text-[0.8125rem] text-color placeholder:text-muted-color focus-visible:outline-2 focus-visible:outline-primary dark:bg-surface-800"
                data-testid="stock-search"
            />
        </div>

        <StockQuoteList v-if="listTab === 'NOW'" :sections="UtilStock.sections(board.groups)" :mobile-keep="UtilStock.mobileKeep(board.groups)" :selected="selected" :watched="watched" @select="emit('select', $event)" @star="emit('star', $event)" />

        <template v-else>
            <div v-if="busy" role="status" :aria-label="t('stock.boardLoading')">
                <div v-for="n in 6" :key="n" class="flex items-center gap-3 py-2" aria-hidden="true">
                    <div class="h-3.5 flex-1 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                    <div class="h-3.5 w-16 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                </div>
            </div>
            <ErrorState v-else-if="universeStatus === 'error'" :title="t('stock.boardLoadFailed')" :description="universeError" retry @retry="emit('retryUniverse')" />
            <ErrorState v-else-if="listTab === 'WATCH' && watchStatus === 'error'" :title="t('stock.watchLoadFailed')" :description="watchError" retry @retry="emit('retryWatch')" />
            <template v-else-if="listTab === 'WATCH'">
                <p v-if="watchRows.length === 0" class="m-0 px-1 py-6 text-center text-[0.8125rem] text-muted-color" data-testid="stock-watch-empty">{{ t('stock.watchEmpty') }}</p>
                <StockQuoteList v-else :sections="[{ key: 'WATCH', group: null, rows: watchRows }]" :selected="selected" :watched="watched" @select="emit('select', $event)" @star="emit('star', $event)" />
            </template>
            <template v-else>
                <p v-if="found.length === 0" class="m-0 px-1 py-6 text-center text-[0.8125rem] text-muted-color" data-testid="stock-search-empty">{{ t('stock.searchEmpty', { q: query.trim() }) }}</p>
                <StockQuoteList v-else :sections="found" :selected="selected" :watched="watched" @select="emit('select', $event)" @star="emit('star', $event)" />
            </template>
        </template>
    </div>
</template>

<script setup lang="ts">
import type { StockBoard } from '~/composables/stock/api/useStockApi.types';
import UtilStock, { type StockListTab } from '~/utils/util-stock';

interface Props {
    /** 기본 묶음(「지금」) */
    board: StockBoard;
    /** 전체 목록 — 아직 안 받았으면 null */
    universe?: StockBoard | null;
    universeStatus?: 'idle' | 'loading' | 'ready' | 'error';
    universeError?: string;
    /** 관심 키(담은 차례) */
    watchKeys?: string[];
    watchStatus?: 'loading' | 'ready' | 'error';
    watchError?: string;
    /** 로그인했는가 — 아니면 「관심」 탭을 누를 때 로그인 안내 */
    member?: boolean;
    /** 고른 항목 키 */
    selected: string;
}

const props = withDefaults(defineProps<Props>(), {
    universe: null,
    universeStatus: 'idle',
    universeError: '',
    watchKeys: () => [],
    watchStatus: 'ready',
    watchError: '',
    member: false,
});

const emit = defineEmits<{
    select: [key: string];
    star: [key: string];
    login: [];
    needUniverse: [];
    retryUniverse: [];
    retryWatch: [];
}>();

const { t } = useI18n();
const searchId = useId();

const listTab = ref<StockListTab>('NOW');
const query = ref('');

const watched = computed(() => new Set(props.watchKeys));
/** 찾을 곳 — 전체 목록이 있으면 그것, 없으면 기본 묶음 */
const catalog = computed(() => props.universe?.groups ?? props.board.groups);
const busy = computed(() => props.universeStatus === 'loading' || props.universeStatus === 'idle' || (listTab.value === 'WATCH' && props.watchStatus === 'loading'));
const watchRows = computed(() => UtilStock.watchRows(catalog.value, props.watchKeys));
const found = computed(() => UtilStock.search(catalog.value, query.value));

// 로그아웃하면 「관심」에 머물지 않는다
watch(
    () => props.member,
    (member) => {
        if (!member && listTab.value === 'WATCH') listTab.value = 'NOW';
    },
);

function pick(next: StockListTab): void {
    if (next === 'WATCH' && !props.member) {
        emit('login');
        return;
    }
    listTab.value = next;
    if (next !== 'NOW' && props.universeStatus === 'idle') emit('needUniverse');
}
</script>
