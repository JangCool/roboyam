<template>
    <!--
        라이브 뉴스 — 속보 가젯(stock-page-contract 「속보 가젯」 — 사용자 2026-12-09 「공시 자리에 속보 가젯, 첨부 그림처럼」).
        머리(빨간 점 · 「라이브 뉴스」 · 「더보기 ›」 뉴스 게시판 — 사용자 2026-12-09 「실시간 속보 글자 빼고 한글로」) → 차례 줄(작은 단추 전체 n · 속보 n — 받은 줄 수, 머리와 몸통 사이 — 사용자 2026-12-09 「전체 속보 버튼을 라이브뉴스와 본문 사이에」) → 시간 줄(왼쪽 시각 · n분 전, 가운데 점과 세로 줄, 오른쪽 칩을 앞에 붙인 제목 두 줄 — 굵게 하지 않는다, 사용자 2026-12-09 「스크롤 생기니 높이 줄이고 굵게 끄고」)
        → 푸터(「더보기 (남은 n) ⌄」 둥근 상자 단추 — 모바일 항목 가젯과 같은 모양, 3줄씩). 「속보 알림」 소리는 뺐다(사용자 2026-12-09 「속보알림 왜 있는 거야, 빼」).
        전체 = 뉴스 게시판 최신 글, 속보 = 그중 「속보」 태그 글에서 외신을 뺀 것(공식 발표 속보 — ai-news-reporter-contract 「속보」), 외신 = 「외신」 태그 글(외신 속보 — 같은 계약 「외신 속보」, 사용자 2026-12-11 「외신 탭 다시 넣어줘」).
        칩은 외신이면 하늘색 「외신」, 속보면 빨강 「속보」, 아니면 말머리 이름.
        시각은 오늘 글이면 `09:48` + 「2시간 전」, 그 전이면 짧은 날짜 + 시각. 맨 위 줄이 한 시간 안이면 점을 빨갛게 채운다(지금 들어온 소식).
        부모가 높이를 고정하면(lg 이상) 줄 목록이 남는 높이를 채우고 안에서 스크롤한다. 불러오는 중 · 오류(다시 시도) · 빈 목록을 다룬다.
    -->
    <section class="gadget-card flex flex-col" :aria-labelledby="headingId" data-testid="stock-breaking">
        <div class="gadget-head flex h-11 min-w-0 shrink-0 items-center gap-1.5 md:h-12">
            <span class="size-2 shrink-0 rounded-full bg-red-500" aria-hidden="true" />
            <h2 :id="headingId" class="m-0 shrink-0 whitespace-nowrap text-base font-bold">
                {{ t('stock.breakingTitle') }}
            </h2>
            <span class="flex-1" />
            <NuxtLink
                :to="allTo"
                class="gadget-more shrink-0 whitespace-nowrap rounded text-[0.8125rem] text-muted-color hover:text-color hover:underline focus-visible:outline-2 focus-visible:outline-primary"
                data-testid="stock-breaking-all"
            >
                {{ t('stock.infoMore') }} ›
            </NuxtLink>
        </div>

        <!-- 차례 — 머리와 몸통 사이 -->
        <div class="flex shrink-0 gap-1 pt-1.5" role="group" :aria-label="t('stock.breakingTabs')">
            <button
                v-for="tb in tabs"
                :key="tb.key"
                type="button"
                class="inline-flex min-h-7 shrink-0 cursor-pointer items-center gap-1 rounded-full px-2 text-xs font-semibold leading-none focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                :class="tb.key === tab ? 'bg-surface-800 text-surface-0 dark:bg-surface-100 dark:text-surface-900' : 'bg-surface-100 text-muted-color hover:text-color dark:bg-surface-800'"
                :aria-pressed="tb.key === tab"
                :data-testid="`stock-breaking-tab-${tb.key}`"
                @click="pick(tb.key)"
            >
                {{ tb.label }}
                <span class="tabular-nums opacity-70">{{ tb.count }}</span>
            </button>
        </div>

        <!-- 몸통 — 카드 바탕 그대로(따로 상자 없음, 사용자 2026-12-09) -->
        <div class="flex min-h-0 flex-1 flex-col">
            <div v-if="status === 'loading'" class="min-h-0 flex-1 overflow-hidden py-2" role="status" :aria-label="t('stock.breakingLoading')">
                <div v-for="n in 4" :key="n" class="flex gap-3 py-2.5" aria-hidden="true">
                    <div class="h-3.5 w-10 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                    <div class="h-3.5 flex-1 animate-pulse rounded bg-surface-100 dark:bg-surface-800" :class="n % 2 ? 'max-w-[90%]' : 'max-w-[70%]'" />
                </div>
            </div>
            <ErrorState v-else-if="status === 'error'" class="min-h-0 flex-1" :title="t('stock.breakingLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
            <EmptyState v-else-if="rows.length === 0" class="min-h-0 flex-1" :title="emptyTitle" icon="pi pi-bolt" />
            <div v-else class="min-h-0 flex-1 overflow-y-auto [scrollbar-width:thin]">
                <ol ref="listRef" class="m-0 list-none p-0 pt-3">
                    <li v-for="(p, i) in visible" :key="p.id" class="grid grid-cols-[3.25rem_1rem_minmax(0,1fr)] gap-x-2" :class="i >= shownMobile ? 'max-md:hidden' : ''" data-testid="stock-breaking-row">
                        <div class="text-right" :class="rowPad(i)">
                            <div class="text-[0.8125rem] font-semibold tabular-nums leading-5">
                                {{ today(p) ? time.clock(p.createdAt) : time.shortDate(p.createdAt) }}
                            </div>
                            <div class="text-[0.6875rem] tabular-nums leading-4 text-muted-color">
                                {{ today(p) ? time.ago(p.createdAt, now) : time.clock(p.createdAt) }}
                            </div>
                        </div>
                        <div class="relative flex justify-center" aria-hidden="true">
                            <span v-if="i < visible.length - 1" class="absolute bottom-0 top-3 w-px bg-surface-300 dark:bg-surface-600" :class="i >= mobileCount - 1 ? 'max-md:hidden' : ''" />
                            <span
                                class="relative mt-[0.3125rem] size-2.5 rounded-full border-2"
                                :class="
                                    i === 0 && fresh(p)
                                        ? 'border-red-500 bg-red-500 shadow-[0_0_0_3px_rgb(239_68_68/0.2)]'
                                        : 'border-surface-400 bg-surface-0 dark:border-surface-500 dark:bg-surface-900'
                                "
                            />
                        </div>
                        <!-- 제목 + 끝에 붙은 「채팅에 인용」(사용자 2026-12-09 「맨 우측 고정이 아니고 제목 끝에」).
                             두 줄 안에 들면 단추가 제목 글자 바로 뒤(같은 줄)에 붙고, 넘쳐 말줄임이 되면 둘째 줄 끝(… 바로 뒤)에 붙는다 -->
                        <div class="min-w-0" :class="rowPad(i)">
                            <div v-if="clipped.has(p.id)" class="flex min-w-0 items-end gap-0.5">
                                <NuxtLink :to="`/posts/${p.id}`" class="group line-clamp-2 min-w-0 text-[0.8125rem] leading-5 focus-visible:outline-2 focus-visible:outline-primary">
                                    <span
                                        v-if="chipOf(p)"
                                        class="mr-1 inline-flex -translate-y-px items-center rounded px-1.5 py-0.5 align-middle text-[0.6875rem] font-semibold leading-none"
                                        :class="chipOf(p)!.cls"
                                    >
                                        {{ chipOf(p)!.label }}
                                    </span>
                                    <span class="group-hover:underline">{{ p.title }}</span>
                                </NuxtLink>
                                <StockChatQuoteButton small :label="p.title" class="-my-0.5" @quote="emit('quote', `post:${p.id}`)" />
                            </div>
                            <div v-else :data-title-id="p.id" class="line-clamp-2 text-[0.8125rem] leading-5">
                                <NuxtLink :to="`/posts/${p.id}`" class="group focus-visible:outline-2 focus-visible:outline-primary">
                                    <span
                                        v-if="chipOf(p)"
                                        class="mr-1 inline-flex -translate-y-px items-center rounded px-1.5 py-0.5 align-middle text-[0.6875rem] font-semibold leading-none"
                                        :class="chipOf(p)!.cls"
                                    >
                                        {{ chipOf(p)!.label }}
                                    </span>
                                    <span class="group-hover:underline">{{ p.title }}</span>
                                </NuxtLink>
                                <StockChatQuoteButton small :label="p.title" class="-my-1 ml-0.5 inline-grid align-middle" @quote="emit('quote', `post:${p.id}`)" />
                            </div>
                        </div>
                    </li>
                </ol>
            </div>
        </div>

        <!-- 푸터 — 「더보기 (n) ⌄」 둥근 상자(남은 줄이 있을 때, 모바일 항목 가젯 모양). 시각 기준 · 속보 뜻 줄은 높이가 모자라 뺐다(2026-12-09) -->
        <div class="mt-auto shrink-0 pt-2">
            <button
                v-if="status === 'ready' && (rest > 0 || restMobile > 0)"
                type="button"
                :class="[rest > 0 ? '' : 'md:hidden', restMobile > 0 ? '' : 'max-md:hidden']"
                class="flex w-full cursor-pointer items-center justify-center gap-1 rounded-lg border border-hairline py-2 text-[0.8125rem] font-semibold text-muted-color hover:text-color focus-visible:outline-2 focus-visible:outline-primary"
                data-testid="stock-breaking-more"
                @click="more"
            >
                <span class="md:hidden">{{ t('stock.showMore', { n: restMobile }) }}</span>
                <span class="max-md:hidden">{{ t('stock.showMore', { n: rest }) }}</span>
                <i class="pi pi-chevron-down text-[0.625rem]" aria-hidden="true" />
            </button>
        </div>
    </section>
</template>

<script setup lang="ts">
import type { PostRow } from '~/composables/board/api/usePostApi.types';
type Tab = 'all' | 'breaking' | 'world';
type LoadStatus = 'loading' | 'ready' | 'error';

interface Props {
    /** 뉴스 게시판 최신 글 */
    all: PostRow[];
    /** 그중 「속보」 태그 글(외신 포함 — 속보 탭은 외신을 뺀다) */
    breaking: PostRow[];
    /** 그중 「외신」 태그 글 */
    world: PostRow[];
    status: LoadStatus;
    errorMessage?: string;
    /** 「전체 뉴스 ›」 */
    allTo: string;
}

const props = withDefaults(defineProps<Props>(), { errorMessage: '' });
const emit = defineEmits<{ retry: []; quote: [ref: string] }>();

const { t } = useI18n();
const timeRef = useDisplayTime();
const time = computed(() => timeRef.value);
const headingId = useId();

/** 처음 보이는 줄(넓은 화면 5 · 모바일 4 — 사용자 2026-12-09 「모바일 라이브 목록 4개」) · 「더 보기」 한 번에 더 보이는 줄 */
const FIRST = 5;
const FIRST_MOBILE = 4;
const STEP = 3;
const FRESH_MS = 60 * 60 * 1000;

const tab = ref<Tab>('all');
const shown = ref(FIRST);
/** 모바일에서 보이는 줄 수 — 줄은 넓은 화면만큼 그려 두고 넘는 줄은 CSS 로 숨긴다(서버 그림과 같게) */
const shownMobile = ref(FIRST_MOBILE);
const now = ref(Date.now());

const breakingIds = computed(() => new Set(props.breaking.map((p) => p.id)));
const worldIds = computed(() => new Set(props.world.map((p) => p.id)));
/** 속보 탭 — 외신을 뺀 속보(공식 발표 등) */
const domestic = computed(() => props.breaking.filter((p) => !worldIds.value.has(p.id)));
const tabs = computed(() => [
    {
        key: 'all' as const,
        label: t('stock.breakingTabAll'),
        count: props.all.length,
    },
    {
        key: 'breaking' as const,
        label: t('stock.breakingTabBreaking'),
        count: domestic.value.length,
    },
    {
        key: 'world' as const,
        label: t('stock.breakingTabWorld'),
        count: props.world.length,
    },
]);
const rows = computed(() => (tab.value === 'breaking' ? domestic.value : tab.value === 'world' ? props.world : props.all));
const emptyTitle = computed(() =>
    tab.value === 'breaking' ? t('stock.breakingEmpty') : tab.value === 'world' ? t('stock.breakingEmptyWorld') : t('stock.breakingEmptyAll'),
);
const visible = computed(() => rows.value.slice(0, shown.value));
const rest = computed(() => Math.max(0, rows.value.length - shown.value));
const mobileCount = computed(() => Math.min(visible.value.length, shownMobile.value));
const restMobile = computed(() => Math.max(0, rows.value.length - shownMobile.value));
/** 줄 아래 여백 — 마지막 줄은 작게, 모바일은 줄 사이를 더 띄운다(사용자 2026-12-09 「상하 여백 좀 더」) */
function rowPad(i: number): string {
    const desk = i === visible.value.length - 1 ? 'md:pb-1' : 'md:pb-3';
    const mob = i === mobileCount.value - 1 ? 'max-md:pb-1' : 'max-md:pb-[1.125rem]';
    return `${desk} ${mob}`;
}
function more(): void {
    shown.value += STEP;
    shownMobile.value += STEP;
    // 모바일이 넓은 화면보다 앞서지 않게(그려 둔 줄 안에서만 숨긴다)
    if (shownMobile.value > shown.value) shown.value = shownMobile.value;
}

/** 두 줄을 넘어 말줄임이 된 제목(글 id) — 인용 단추를 둘째 줄 끝으로 옮긴다. 너비가 바뀌면 다시 잰다 */
const clipped = ref(new Set<string>());
const listRef = ref<HTMLElement | null>(null);
function measure(): void {
    const el = listRef.value;
    if (!el) return;
    const next = new Set<string>();
    el.querySelectorAll<HTMLElement>('[data-title-id]').forEach((t) => {
        // 셋째 줄이 생겼을 때만(단추 · 칩이 줄 높이를 몇 px 늘리는 것은 넘침이 아니다)
        const line = parseFloat(getComputedStyle(t).lineHeight) || 20;
        if (t.scrollHeight > line * 2 + line / 2) next.add(t.dataset.titleId!);
    });
    clipped.value = next;
}
/** 모두 제목 끝에 붙인 모양으로 되돌린 뒤 다시 잰다(줄 · 너비 · 글꼴이 바뀔 때) */
function remeasure(): void {
    clipped.value = new Set();
    void nextTick(measure);
}
let lastWidth = 0;
let observer: ResizeObserver | null = null;
watch(listRef, (el) => {
    observer?.disconnect();
    if (!el) return;
    observer = new ResizeObserver(([entry]) => {
        const w = Math.round(entry!.contentRect.width);
        if (w === lastWidth) return;
        lastWidth = w;
        remeasure();
    });
    observer.observe(el);
});
watch(visible, remeasure, { flush: 'post' });
onMounted(() => void document.fonts?.ready.then(remeasure));
onBeforeUnmount(() => observer?.disconnect());

function pick(key: Tab): void {
    tab.value = key;
    shown.value = FIRST;
    shownMobile.value = FIRST_MOBILE;
}
/** 제목 앞 칩 — 외신(하늘색) · 속보(빨강) · 말머리(호박색) · 없음 */
function chipOf(p: PostRow): { label: string; cls: string } | null {
    if (worldIds.value.has(p.id)) return { label: t('stock.breakingChipWorld'), cls: 'bg-sky-500/15 text-sky-700 dark:text-sky-300' };
    if (breakingIds.value.has(p.id)) return { label: t('stock.breakingChip'), cls: 'bg-red-500/15 text-red-600 dark:text-red-400' };
    if (p.prefix) return { label: p.prefix.name, cls: 'bg-amber-500/15 text-amber-700 dark:text-amber-300' };
    return null;
}
/** 오늘(표시 시간대) 글은 시각 + n분 전, 그 전은 짧은 날짜 + 시각 */
function today(p: PostRow): boolean {
    const a = time.value.parts(p.createdAt);
    const b = time.value.parts(new Date(now.value).toISOString());
    return !!a && !!b && a.y === b.y && a.mo === b.mo && a.d === b.d;
}
function fresh(p: PostRow): boolean {
    return now.value - Date.parse(p.createdAt) < FRESH_MS;
}

let ticker: ReturnType<typeof setInterval> | null = null;
onMounted(() => {
    ticker = setInterval(() => (now.value = Date.now()), 30_000);
});
onBeforeUnmount(() => {
    if (ticker) clearInterval(ticker);
});
</script>
