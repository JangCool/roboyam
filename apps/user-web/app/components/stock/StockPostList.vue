<template>
    <!--
        주식 글 카드(stock-page-contract) — 머리(아이콘 · 제목 · 차례 단추(인기/최신 — `tabs`) · 「게시판 ›」) + 글 줄(제목 한 줄 — 칩·자물쇠·[댓글 수]·새 글은 `PostRowTitle` · 날짜(`showDate` 로 뺄 수 있다)).
        넓은 화면(lg 이상)에서 `columns=2` 면 두 열로 늘어놓는다(시안 「주식 인기글」). `narrowXl` 이면 xl(오른쪽 좁은 열)에서는 한 열로 두고 말머리 칩을 짧게 줄여(말줄임) 제목이 보이게 한다. 차례 단추는 고르기만 알린다(`tab`) — 글 줄은 부르는 쪽이 바꿔 넣는다.
        `showBoard` 면 줄 앞에 그 글의 게시판 이름(작은 회색 글자)을 둔다 — 게시판이 섞인 줄(`PostFeedRow` — 주식 인기글)에만 뜻이 있다.
        차단한 회원·단어의 글은 접어 둔다(`FoldedRow` — 다른 글 목록과 같다). 불러오는 중 · 오류(다시 시도) · 빈 목록을 다룬다.
    -->
    <section class="gadget-card" :aria-labelledby="headingId" :data-testid="testid">
        <div class="gadget-head flex h-11 min-w-0 items-center gap-1.5 md:h-12">
            <i :class="[icon, 'text-sm text-primary']" aria-hidden="true" />
            <h2 :id="headingId" class="m-0 truncate text-base font-bold">{{ title }}</h2>
            <div v-if="tabs.length" class="ml-1.5 flex shrink-0 gap-1" role="group" :aria-label="tabsLabel">
                <button
                    v-for="tb in tabs"
                    :key="tb.key"
                    type="button"
                    class="inline-flex min-h-7 cursor-pointer items-center rounded-full px-2.5 text-xs font-semibold leading-none focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                    :class="tb.key === activeTab ? 'bg-surface-800 text-surface-0 dark:bg-surface-100 dark:text-surface-900' : 'bg-surface-100 text-muted-color hover:text-color dark:bg-surface-800'"
                    :aria-pressed="tb.key === activeTab"
                    :data-testid="`${testid}-tab-${tb.key}`"
                    @click="emit('tab', tb.key)"
                >
                    {{ tb.label }}
                </button>
            </div>
            <span class="flex-1" />
            <NuxtLink :to="moreTo" class="gadget-more shrink-0 whitespace-nowrap rounded text-[0.8125rem] text-muted-color hover:text-color hover:underline focus-visible:outline-2 focus-visible:outline-primary">
                {{ moreLabel }} ›
            </NuxtLink>
        </div>

        <div :class="fixedBox ? ['flex flex-col overflow-y-auto md:overscroll-contain [scrollbar-width:thin]', fixedBox.cls] : ''" :style="fixedBox?.style" data-testid="stock-posts-body">
            <div v-if="status === 'loading'" role="status" :aria-label="t('stock.postsLoading')" :class="fixedBox ? columnsClass : ''">
                <div v-for="n in rows || 5" :key="n" class="border-t border-hairline py-2.5 first:border-t-0" :class="fixedBox ? secondRowClass : ''" aria-hidden="true">
                    <div class="h-3.5 animate-pulse rounded bg-surface-100 dark:bg-surface-800" :class="n % 2 ? 'w-11/12' : 'w-2/3'" />
                </div>
            </div>
            <div v-else-if="status === 'error'" :class="fixedBox ? 'flex flex-1 flex-col justify-center' : ''">
                <ErrorState :title="t('stock.postsLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
            </div>
            <div v-else-if="posts.length === 0" :class="fixedBox ? 'flex flex-1 flex-col justify-center' : ''">
                <EmptyState :title="emptyTitle || t('stock.postsEmpty')" icon="pi pi-file" />
            </div>
            <ul v-else class="m-0 list-none p-0" :class="[columnsClass, narrowXl ? 'stock-posts-narrow' : '']">
                <li v-for="row in posts" :key="row.id" class="border-t border-hairline first:border-t-0" :class="secondRowClass">
                    <FoldedRow :reason="overrides.blockedOf(row.author.memberId, row.blocked)" kind="post" class="py-2 text-sm" hide-class="pb-2">
                        <div class="flex min-w-0 items-center gap-1">
                        <NuxtLink :to="`/posts/${row.id}`" class="group flex min-w-0 flex-1 items-center gap-2 py-2 text-sm focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary" data-testid="stock-post-row">
                            <span v-if="showBoard && boardOf(row)" class="shrink-0 whitespace-nowrap text-xs text-muted-color" data-testid="stock-post-board">{{ boardOf(row) }}</span>
                            <span class="min-w-0 flex-1 group-hover:underline"><PostRowTitle :row="row" :new-post-hours="display.newPostHours" :show-prefix="showPrefix" chips truncate /></span>
                            <PostListDate v-if="showDate" :iso="row.createdAt" :mode="display.dateDisplay" class="shrink-0 text-xs tabular-nums text-muted-color" />
                        </NuxtLink>
                        <StockChatQuoteButton small :label="row.title" @quote="emit('quote', `post:${row.id}`)" />
                        </div>
                    </FoldedRow>
                </li>
            </ul>
        </div>
    </section>
</template>

<script setup lang="ts">
import type { RouteLocationRaw } from 'vue-router';
import type { PostFeedRow, PostRow } from '~/composables/board/api/usePostApi.types';

interface Props {
    title: string;
    /** 머리 아이콘(primeicons) */
    icon?: string;
    posts: PostRow[];
    status: 'loading' | 'ready' | 'error';
    errorMessage?: string;
    /** 「게시판 ›」 주소 */
    moreTo: RouteLocationRaw;
    moreLabel: string;
    testid?: string;
    /** 차례 단추(인기 · 최신) — 없으면 단추 없음 */
    tabs?: { key: string; label: string }[];
    /** 고른 차례 단추 키 */
    activeTab?: string;
    /** 차례 단추 묶음 이름(화면 읽기 프로그램) */
    tabsLabel?: string;
    /** lg 이상 열 수 */
    columns?: 1 | 2;
    /** xl 에서 좁은 열(약 20rem)에 놓인다 — 한 열 · 말머리 줄임 */
    narrowXl?: boolean;
    /** 말머리를 보인다 — 끄면 칩 중 말머리만 뺀다(처리 상태 · 19 는 남는다) */
    showPrefix?: boolean;
    /** 줄 끝 날짜를 보인다 */
    showDate?: boolean;
    /** 빈 목록 문구 — 없으면 「아직 글이 없어요」 */
    emptyTitle?: string;
    /** 줄 앞에 게시판 이름을 보인다(게시판이 섞인 줄) */
    showBoard?: boolean;
    /** 몸통 높이를 이 줄 수에 맞춰 고정한다(두 열이면 그 반) — 글이 적거나 없어도 같은 높이, 넘치면 안에서 스크롤. 0 이면 내용만큼 */
    rows?: number;
}

const props = withDefaults(defineProps<Props>(), { icon: 'pi pi-list', errorMessage: '', testid: 'stock-posts', tabs: () => [], activeTab: '', tabsLabel: '', columns: 1, narrowXl: false, showPrefix: true, showDate: true, emptyTitle: '', showBoard: false, rows: 0 });

const emit = defineEmits<{ retry: []; tab: [key: string]; quote: [ref: string] }>();

const { t } = useI18n();
const overrides = useBlockOverrides();
/** 날짜 표시 방식·새 글 기준 — 사이트 정보(앱 시작 때 받는다, 페이지가 `ensureLoaded`)를 읽기만 한다 */
const { display } = useBoardDisplay();
const headingId = useId();
const { localizedName } = useLocalizedName();

/** 게시판이 섞인 줄이면 그 글의 게시판 이름 */
function boardOf(row: PostRow): string {
    const board = (row as Partial<PostFeedRow>).board;
    return board ? localizedName(board.name, board.nameEn) : '';
}

/** 두 열 — lg 이상(좁은 열에 놓이면 lg ~ xl 사이만) */
const columnsClass = computed(() => {
    if (props.columns !== 2) return '';
    return props.narrowXl ? 'lg:max-xl:grid lg:max-xl:grid-cols-2 lg:max-xl:gap-x-6' : 'lg:grid lg:grid-cols-2 lg:gap-x-6';
});
/** 줄 하나의 높이(위 선 1px 빼고) — 글 줄(`py-2` + `text-sm`)·불러오는 중 줄과 같다 */
const ROW_REM = 2.25;
/** 고정 높이 몸통 — 한 열은 `rows` 줄, 두 열(lg 이상 · 좁은 열이면 lg ~ xl)은 그 반의 높이 */
const fixedBox = computed(() => {
    if (!props.rows) return null;
    const h = (n: number) => `calc(${n * ROW_REM}rem + ${Math.max(n - 1, 0)}px)`;
    const style = { '--rows-h': h(props.rows), '--rows-h2': h(Math.ceil(props.rows / 2)) };
    if (props.columns !== 2) return { style, cls: 'h-[var(--rows-h)]' };
    return { style, cls: props.narrowXl ? 'h-[var(--rows-h)] lg:max-xl:h-[var(--rows-h2)]' : 'h-[var(--rows-h)] lg:h-[var(--rows-h2)]' };
});
/** 두 열일 때 둘째 줄(오른쪽 열 첫 줄)도 위 선을 뺀다 */
const secondRowClass = computed(() => {
    if (props.columns !== 2) return '';
    return props.narrowXl ? 'lg:max-xl:[&:nth-child(2)]:border-t-0' : 'lg:[&:nth-child(2)]:border-t-0';
});
</script>

<style scoped>
/* 좁은 열(xl) — 말머리 칩·글자를 짧게(말줄임) 해서 제목 자리를 남긴다 */
@media (min-width: 80rem) {
    .stock-posts-narrow :deep(.chip-label),
    .stock-posts-narrow :deep(.prefix-text) {
        display: inline-block;
        max-width: 3.25rem;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
        vertical-align: bottom;
    }
}
</style>
