<template>
    <!--
        아이로빗 역사관 `/history?filter=&board=` (pioneer-history-contract 「역사관」, 시안 18 · 18b · 19 + 사용자 추가 요구 2026-12-13). 누구나.
        명예의 전당 = 사람 중심, 역사관 = 시간순 사건 — 서로 링크. 실록 원칙: 지우지 않고 「정정」을 덧붙인다(덧붙인 메모 느낌).
          · 머리: 은은한 그라데이션 + 별빛·종이 느낌 바탕, 기념관 아이콘, 제목 위 여백 넉넉히(PC·모바일) · 「명예의 전당 ›」
          · 거르기: 전체 · 개척자 · 게시판 · 이정표 · 운영 기록(주소 `?filter=` — 서버 `kind` 는 쉼표로 이은 종류) + 게시판 고르기(`?board=`)
          · 게시판을 고르면 위에 연혁 카드(아이콘 · 열린 날 · 글 수 · 기록 수 · 개척자) — `GET /api/history/boards/{slug}`
          · 연표: 연도(큰 글씨) → 월 → 기록. 세로선은 카드 **왼쪽 끝**에 붙이고(모바일에서도 글자와 겹치지 않게) 종류별 색 동그라미 아이콘이 선 위에, 날짜는 선 오른쪽 내용 위.
            카드는 마우스를 올리면 살짝 떠오른다(움직임 줄이기면 색만). 다크·라이트 모두 scoped CSS 변수로 칠한다.
        Tailwind 임의 클래스 대신 모양은 아래 scoped CSS(종류 색 `data-tone`).
    -->
    <div class="content-card">
        <!-- 테마의 「카드 첫 머리」 규칙(.content-card > header:first-child 의 위 여백)이 덮지 않게 한 겹 감싼다 — 위 여백은 이 겹이 맡는다 -->
        <div class="history-hero-wrap">
            <header class="history-hero" data-testid="history-hero">
                <span class="history-hero-icon" aria-hidden="true"><TablerIcon name="building-monument" class="size-6" /></span>
                <div class="min-w-0 flex-1">
                    <h1 class="m-0 text-xl font-bold leading-tight tracking-tight md:text-2xl">{{ t('history.title') }}</h1>
                    <p class="m-0 mt-1.5 text-sm text-muted-color">{{ boardSlug ? t('history.leadBoard') : t('history.lead') }}</p>
                </div>
                <NuxtLink :to="UtilMemberTitle.HALL_PATH" class="history-hero-link" data-testid="history-hall-link">{{ t('memberTitle.hallOfFame') }} ›</NuxtLink>
            </header>
        </div>

        <!-- 거르기 — 종류 묶음 칩 + 게시판 고르기 -->
        <div class="mt-4 flex flex-wrap items-center gap-2">
            <nav class="flex min-w-0 flex-1 flex-wrap gap-1.5" :aria-label="t('history.filterLabel')">
                <NuxtLink
                    v-for="f in UtilPioneer.FILTERS"
                    :key="f"
                    :to="link({ filter: f })"
                    class="inline-flex h-8 items-center whitespace-nowrap rounded-full border px-3 text-sm focus-visible:outline-2 focus-visible:outline-primary"
                    :class="filter === f ? 'border-surface-900 bg-surface-900 font-semibold text-surface-0 dark:border-surface-300 dark:bg-surface-300 dark:text-surface-900' : 'border-surface text-muted-color hover:text-color'"
                    :aria-current="filter === f ? 'page' : undefined"
                    :data-filter="f"
                >
                    {{ t(`history.filter.${f}`) }}
                </NuxtLink>
            </nav>
            <Select
                :model-value="boardSlug"
                :options="boardOptions"
                option-label="label"
                option-value="value"
                filter
                :filter-placeholder="t('history.boardSearch')"
                size="small"
                class="ml-auto min-w-40"
                :aria-label="t('history.boardLabel')"
                data-testid="history-board-select"
                @update:model-value="onBoard"
            />
        </div>

        <!-- 게시판 연혁 카드 -->
        <section v-if="chronicle" class="history-chronicle mt-4" :aria-label="t('history.chronicleLabel', { board: chronicle.board.name })" data-testid="history-chronicle">
            <div class="flex min-w-0 flex-1 items-center gap-3">
                <span class="history-chronicle-icon" :style="UtilBoard.textStyle(chronicle.board.color)" aria-hidden="true">
                    <span class="absolute inset-0 rounded-xl opacity-15" :style="UtilBoard.dotStyle(chronicle.board.color) ?? { background: 'currentColor' }" />
                    <TablerIcon :name="UtilPioneer.boardIcon(chronicle.board.icon) ?? 'messages'" class="relative size-6" />
                </span>
                <div class="min-w-0">
                    <p class="m-0 flex flex-wrap items-baseline gap-x-1.5 text-lg font-bold">
                        <NuxtLink v-if="!chronicle.board.gone" :to="`/boards/${chronicle.board.slug}`" class="hover:underline" :style="UtilBoard.textStyle(chronicle.board.color)">{{ chronicle.board.name }}</NuxtLink>
                        <span v-else class="text-muted-color">{{ t('pioneer.goneBoard', { name: chronicle.board.name }) }}</span>
                        <span class="text-xs font-normal text-muted-color">{{ t('history.chronicleSuffix') }}</span>
                    </p>
                    <p class="m-0 mt-0.5 text-xs text-muted-color tabular-nums">{{ chronicleLine }}</p>
                </div>
            </div>
            <div v-if="chronicle.holders.length" class="min-w-0">
                <p class="m-0 flex items-center gap-1 text-xs font-semibold"><TablerIcon name="flag" class="size-3.5" :class="UtilPioneer.FLAG_CLASS" />{{ t('pioneer.bandTitle') }}</p>
                <ul class="m-0 mt-1.5 flex list-none flex-wrap gap-x-3 gap-y-1.5 p-0">
                    <li v-for="holder in chronicle.holders" :key="holder.rank">
                        <PioneerMemberChip :member="holder.member" :rank="holder.status === 'DEAD' ? null : holder.rank" :first="holder.first" :board-name="chronicle.board.name" where="band" link dead-label size="2xs" />
                    </li>
                </ul>
            </div>
        </section>

        <!-- 연표 -->
        <div class="mt-2" :aria-busy="state === 'loading'">
            <div v-if="state === 'loading'" class="mt-6 space-y-3" role="status" :aria-label="t('history.loading')">
                <div v-for="n in 4" :key="n" class="ml-10 h-20 animate-pulse rounded-xl bg-surface-200 dark:bg-surface-800" />
            </div>
            <ErrorState v-else-if="state === 'error'" :title="t('history.loadFailed')" :description="errorMessage" retry @retry="load" />
            <EmptyState v-else-if="items.length === 0" :title="t('history.empty')" :description="t('history.emptyHint')" icon="pi pi-history" />
            <template v-else>
                <section v-for="year in groups" :key="year.year" class="mt-6" :aria-labelledby="`history-y-${year.year}`">
                    <h2 :id="`history-y-${year.year}`" class="history-year">{{ year.year }}</h2>
                    <section v-for="month in year.months" :key="month.month" class="mt-3" :aria-label="t('history.monthLabel', { year: year.year, month: monthName(month.month) })">
                        <h3 class="history-month">
                            <span>{{ monthName(month.month) }}</span>
                        </h3>
                        <ol class="history-line">
                            <li v-for="entry in month.items" :key="entry.id" class="history-item" :data-tone="UtilPioneer.kindLook(entry.kind).tone" :data-kind="entry.kind" data-testid="history-entry">
                                <span class="history-dot" aria-hidden="true"><TablerIcon :name="UtilPioneer.kindLook(entry.kind).icon" class="size-4" /></span>
                                <article class="history-card">
                                    <p class="m-0 flex flex-wrap items-center gap-x-2 gap-y-1 text-xs">
                                        <time :datetime="entry.occurredAt" :title="time.full(entry.occurredAt)" class="font-semibold tabular-nums text-muted-color">{{ time.shortDate(entry.occurredAt) }}</time>
                                        <span class="history-badge">{{ t(`history.kind.${entry.kind}`) }}</span>
                                        <template v-if="entry.board">
                                            <NuxtLink v-if="!entry.board.gone" :to="link({ board: entry.board.slug })" class="inline-flex items-center gap-1 text-muted-color hover:text-color hover:underline">
                                                <span class="size-1.5 rounded-full bg-surface-400" :style="UtilBoard.dotStyle(entry.board.color)" aria-hidden="true" />{{ entry.board.name }}
                                            </NuxtLink>
                                            <span v-else class="text-muted-color">{{ t('pioneer.goneBoard', { name: entry.board.name }) }}</span>
                                        </template>
                                    </p>
                                    <p class="m-0 mt-1.5 text-[0.9375rem] font-bold leading-snug">{{ localizedName(entry.title, entry.titleEn) }}</p>
                                    <!-- 글 — 지워진 글은 제목만 남기고 「지워진 글」 -->
                                    <p v-if="entry.post" class="m-0 mt-1 text-sm">
                                        <NuxtLink v-if="!entry.post.deleted" :to="`/posts/${entry.post.id}`" class="history-post-link">「{{ entry.post.title }}」</NuxtLink>
                                        <span v-else class="text-muted-color"
                                            >「{{ entry.post.title }}」 <span class="text-xs">{{ t('history.deletedPost') }}</span></span
                                        >
                                    </p>
                                    <div v-if="entry.members.length" class="mt-1.5 flex flex-wrap items-center gap-x-3 gap-y-1.5 text-sm">
                                        <PioneerMemberChip
                                            v-for="(member, i) in entry.members"
                                            :key="member.memberId ?? `m${i}`"
                                            :member="member"
                                            :rank="isPioneerKind(entry.kind) ? member.rank : null"
                                            :first="isPioneerKind(entry.kind) && member.first"
                                            :board-name="entry.board?.name ?? null"
                                            where="history"
                                            link
                                            :dead-label="entry.kind === 'PIONEER_DEAD'"
                                            size="2xs"
                                        />
                                        <span v-if="entry.kind === 'PIONEER_PASSED'" class="text-xs text-muted-color">{{ t('history.passedTail') }}</span>
                                    </div>
                                    <p v-if="entry.kind === 'PIONEER_DEAD'" class="m-0 mt-1 text-xs text-muted-color">{{ t('history.deadTail') }}</p>
                                    <p v-else-if="entry.kind === 'OPS'" class="m-0 mt-1 text-xs text-muted-color">{{ t('history.opsBy') }}</p>
                                    <!-- 정정 — 원문은 그대로, 덧붙인 메모 -->
                                    <ul v-if="entry.corrections.length" class="m-0 mt-2 flex list-none flex-col gap-1.5 p-0">
                                        <li v-for="(fix, i) in entry.corrections" :key="i" class="history-note">
                                            <span class="font-semibold">{{ t('history.correction') }}</span>
                                            <span class="tabular-nums opacity-80"> · {{ time.shortDate(fix.createdAt) }}</span>
                                            — {{ fix.body }}
                                        </li>
                                    </ul>
                                </article>
                            </li>
                        </ol>
                    </section>
                </section>
                <div v-if="nextCursor" class="mt-6 flex justify-center">
                    <Button type="button" :label="t('history.more')" icon="pi pi-angle-down" severity="secondary" variant="outlined" :loading="loadingMore" data-testid="history-more" @click="loadMore" />
                </div>
            </template>
        </div>
    </div>
</template>

<script setup lang="ts">
import type { HistoryBoardChronicle, HistoryEntry, HistoryKind } from '~/composables/history/api/useHistoryApi.types';
import UtilBoard from '~/utils/util-board';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilMemberTitle from '~/utils/util-member-title';
import UtilPioneer, { type HistoryFilter } from '~/utils/util-pioneer';

/**
 * 아이로빗 역사관 — 한 화면의 값이라 페이지 `ref` 로 둔다. 서버는 `useHistoryApi`. 주소(`?filter=&board=`)가 화면 상태다.
 */
const PAGE_SIZE = 30;

const { t } = useI18n();
const route = useRoute();
const router = useRouter();
const api = useHistoryApi();
const time = useDisplayTime();
const toast = useAppToast();
const { localizedName } = useLocalizedName();
const { boards, ensureLoaded: ensureBoards } = useBoards();
void ensureBoards();

const filter = computed<HistoryFilter>(() => UtilPioneer.parseFilter(route.query.filter));
const boardSlug = computed(() => {
    const raw = Array.isArray(route.query.board) ? route.query.board[0] : route.query.board;
    return typeof raw === 'string' ? raw : '';
});

function link(change: { filter?: HistoryFilter; board?: string }) {
    const next = { filter: change.filter ?? filter.value, board: change.board ?? boardSlug.value };
    const query: Record<string, string> = {};
    if (next.filter !== 'ALL') query.filter = next.filter;
    if (next.board) query.board = next.board;
    return { path: UtilPioneer.HISTORY_PATH, query };
}

function onBoard(value: string | null): void {
    void router.push(link({ board: value ?? '' }));
}

/** 게시판 고르기 — 모든 게시판 + 공개 게시판 목록(주소의 게시판이 목록에 없으면 — 사라진 게시판 — 그 주소로 끝에) */
const boardOptions = computed(() => {
    const options = [{ value: '', label: t('history.allBoards') }, ...(boards.value ?? []).map((b) => ({ value: b.slug, label: localizedName(b.name, b.nameEn ?? null) }))];
    const picked = boardSlug.value;
    if (picked && !options.some((o) => o.value === picked)) options.push({ value: picked, label: chronicle.value?.board.name ?? picked });
    return options;
});

/* ── 연표 ── */
const items = ref<HistoryEntry[]>([]);
const nextCursor = ref<string | null>(null);
const state = ref<'loading' | 'ready' | 'error'>('loading');
const errorMessage = ref('');
const loadingMore = ref(false);
let request = 0;

async function load(): Promise<void> {
    const mine = ++request;
    state.value = 'loading';
    try {
        const page = await api.list({ kind: UtilPioneer.kindParam(filter.value), board: boardSlug.value, size: PAGE_SIZE });
        if (mine !== request) return;
        items.value = page.items;
        nextCursor.value = page.nextCursor;
        state.value = 'ready';
    } catch (e) {
        if (mine !== request) return;
        errorMessage.value = UtilBoardMessages.of(t, e);
        state.value = 'error';
    }
}

async function loadMore(): Promise<void> {
    const cursor = nextCursor.value;
    if (!cursor || loadingMore.value) return;
    const mine = request;
    loadingMore.value = true;
    try {
        const page = await api.list({ kind: UtilPioneer.kindParam(filter.value), board: boardSlug.value, cursor, size: PAGE_SIZE });
        if (mine !== request) return;
        items.value = [...items.value, ...page.items];
        nextCursor.value = page.nextCursor;
    } catch (e) {
        toast.error(UtilBoardMessages.of(t, e), 8000);
    } finally {
        loadingMore.value = false;
    }
}

/** 연 → 월 묶음(표시 시간대 기준) */
const groups = computed(() =>
    UtilPioneer.groupByMonth(items.value, (iso) => {
        const p = time.value.parts(iso);
        return { year: p?.y ?? 0, month: p?.mo ?? 0 };
    }),
);

function monthName(month: number): string {
    return t(`history.months.m${month}`);
}

function isPioneerKind(kind: HistoryKind): boolean {
    return kind === 'PIONEER_CONFIRMED' || kind === 'PIONEER_PASSED' || kind === 'PIONEER_DEAD';
}

/* ── 게시판 연혁 카드 ── */
const chronicle = ref<HistoryBoardChronicle | null>(null);
let chronicleRequest = 0;
async function loadChronicle(): Promise<void> {
    const mine = ++chronicleRequest;
    const slug = boardSlug.value;
    if (!slug) {
        chronicle.value = null;
        return;
    }
    if (chronicle.value?.board.slug !== slug) chronicle.value = null;
    try {
        const result = await api.board(slug);
        if (mine === chronicleRequest) chronicle.value = result;
    } catch {
        if (mine === chronicleRequest) chronicle.value = null;
    }
}
const chronicleLine = computed(() => {
    const c = chronicle.value;
    if (!c) return '';
    const parts = [];
    if (c.openedAt) parts.push(t('history.chronicleOpened', { date: time.value.date(c.openedAt) }));
    parts.push(t('history.chroniclePosts', { n: c.postCount.toLocaleString() }));
    parts.push(t('history.chronicleEntries', { n: c.entryCount.toLocaleString() }));
    return parts.join(' · ');
});

// 거르기·게시판이 바뀌면 처음부터
watch(
    () => [filter.value, boardSlug.value] as const,
    () => void load(),
    { immediate: true },
);
watch(boardSlug, () => void loadChronicle(), { immediate: true });

useSeoMeta({ title: () => (chronicle.value ? `${chronicle.value.board.name} · ${t('history.title')}` : t('history.title')), description: () => t('history.lead') });
</script>

<style scoped>
.history-hero-wrap {
    padding-top: 0.75rem;
}
/* ── 머리: 은은한 그라데이션 + 별빛 점 + 종이 결. 제목 위 여백을 넉넉히(사용자 2026-12-13) ── */
.history-hero {
    position: relative;
    display: flex;
    flex-wrap: wrap;
    align-items: flex-start;
    gap: 0.75rem 1rem;
    overflow: hidden;
    padding: 2.25rem 1.25rem 1.5rem;
    border-radius: 1rem;
    border: 1px solid rgb(245 158 11 / 0.18);
    background:
        radial-gradient(1.2px 1.2px at 12% 22%, rgb(180 120 30 / 0.35) 50%, transparent 51%),
        radial-gradient(1px 1px at 78% 18%, rgb(180 120 30 / 0.3) 50%, transparent 51%),
        radial-gradient(1.4px 1.4px at 62% 70%, rgb(180 120 30 / 0.25) 50%, transparent 51%),
        radial-gradient(1px 1px at 30% 80%, rgb(180 120 30 / 0.25) 50%, transparent 51%),
        radial-gradient(1px 1px at 90% 60%, rgb(180 120 30 / 0.3) 50%, transparent 51%),
        repeating-linear-gradient(0deg, rgb(120 90 40 / 0.025) 0 1px, transparent 1px 4px),
        radial-gradient(120% 140% at 0% 0%, rgb(254 243 199 / 0.9), transparent 60%),
        radial-gradient(90% 120% at 100% 100%, rgb(237 233 254 / 0.8), transparent 60%),
        linear-gradient(135deg, #fffbeb, #faf5ff);
}
@media (min-width: 768px) {
    .history-hero {
        padding: 3rem 1.75rem 1.75rem;
    }
    .history-hero-wrap {
        padding-top: 1.25rem;
    }
}
html[data-color-scheme='dark'] .history-hero {
    border-color: rgb(251 191 36 / 0.16);
    background:
        radial-gradient(1.2px 1.2px at 12% 22%, rgb(255 255 255 / 0.55) 50%, transparent 51%),
        radial-gradient(1px 1px at 78% 18%, rgb(255 255 255 / 0.45) 50%, transparent 51%),
        radial-gradient(1.4px 1.4px at 62% 70%, rgb(253 230 138 / 0.5) 50%, transparent 51%),
        radial-gradient(1px 1px at 30% 80%, rgb(255 255 255 / 0.35) 50%, transparent 51%),
        radial-gradient(1px 1px at 90% 60%, rgb(255 255 255 / 0.4) 50%, transparent 51%),
        radial-gradient(1px 1px at 45% 35%, rgb(255 255 255 / 0.3) 50%, transparent 51%),
        radial-gradient(120% 140% at 0% 0%, rgb(251 191 36 / 0.14), transparent 60%),
        radial-gradient(90% 120% at 100% 100%, rgb(139 92 246 / 0.16), transparent 60%),
        linear-gradient(135deg, rgb(30 27 46 / 0.6), rgb(23 23 38 / 0.6));
}
.history-hero-icon {
    display: grid;
    flex-shrink: 0;
    place-items: center;
    width: 2.75rem;
    height: 2.75rem;
    border-radius: 9999px;
    color: #b45309;
    background: rgb(251 191 36 / 0.2);
    box-shadow: 0 0 0 4px rgb(251 191 36 / 0.08);
}
html[data-color-scheme='dark'] .history-hero-icon {
    color: #fbbf24;
    background: rgb(251 191 36 / 0.14);
}
.history-hero-link {
    align-self: flex-end;
    flex-shrink: 0;
    font-size: 0.8125rem;
    color: var(--p-text-muted-color);
}
.history-hero-link:hover {
    color: var(--p-text-color);
    text-decoration: underline;
}

/* ── 게시판 연혁 카드 ── */
.history-chronicle {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 0.75rem 1.5rem;
    padding: 1rem;
    border-radius: 0.875rem;
    border: 1px solid rgb(14 165 233 / 0.35);
    background: rgb(14 165 233 / 0.05);
}
.history-chronicle-icon {
    position: relative;
    display: grid;
    flex-shrink: 0;
    place-items: center;
    width: 2.75rem;
    height: 2.75rem;
    border-radius: 0.75rem;
    color: var(--p-text-muted-color);
}

/* ── 연도 · 월 ── */
.history-year {
    margin: 0;
    font-size: 2rem;
    font-weight: 800;
    line-height: 1.1;
    letter-spacing: -0.02em;
    font-variant-numeric: tabular-nums;
    color: #b45309;
}
html[data-color-scheme='dark'] .history-year {
    color: #fbbf24;
}
.history-month {
    display: flex;
    align-items: center;
    gap: 0.75rem;
    margin: 0 0 0.75rem;
    font-size: 0.9375rem;
    font-weight: 700;
}
.history-month::after {
    content: '';
    flex: 1;
    height: 1px;
    background: var(--p-content-border-color);
}

/* ── 연표: 세로선은 왼쪽 끝(점 가운데 = 14px), 카드는 선 오른쪽 ── */
.history-line {
    position: relative;
    margin: 0;
    padding: 0 0 0 2.5rem;
    list-style: none;
}
.history-line::before {
    content: '';
    position: absolute;
    top: 0.5rem;
    bottom: 0.5rem;
    left: calc(0.875rem - 1px);
    width: 2px;
    border-radius: 2px;
    background: linear-gradient(180deg, rgb(245 158 11 / 0.45), var(--p-content-border-color) 30%, var(--p-content-border-color));
}
.history-item {
    position: relative;
    padding-bottom: 0.75rem;
    --tone: #64748b;
    --tone-soft: rgb(100 116 139 / 0.14);
}
.history-item[data-tone='amber'] {
    --tone: #d97706;
    --tone-soft: rgb(245 158 11 / 0.15);
}
.history-item[data-tone='sky'] {
    --tone: #0284c7;
    --tone-soft: rgb(14 165 233 / 0.14);
}
.history-item[data-tone='emerald'] {
    --tone: #059669;
    --tone-soft: rgb(16 185 129 / 0.14);
}
.history-item[data-tone='rose'] {
    --tone: #db2777;
    --tone-soft: rgb(236 72 153 / 0.14);
}
.history-item[data-tone='violet'] {
    --tone: #7c3aed;
    --tone-soft: rgb(139 92 246 / 0.15);
}
.history-item[data-tone='cyan'] {
    --tone: #0891b2;
    --tone-soft: rgb(6 182 212 / 0.14);
}
html[data-color-scheme='dark'] .history-item {
    --tone: #94a3b8;
}
html[data-color-scheme='dark'] .history-item[data-tone='amber'] {
    --tone: #fbbf24;
}
html[data-color-scheme='dark'] .history-item[data-tone='sky'] {
    --tone: #38bdf8;
}
html[data-color-scheme='dark'] .history-item[data-tone='emerald'] {
    --tone: #34d399;
}
html[data-color-scheme='dark'] .history-item[data-tone='rose'] {
    --tone: #f472b6;
}
html[data-color-scheme='dark'] .history-item[data-tone='violet'] {
    --tone: #a78bfa;
}
html[data-color-scheme='dark'] .history-item[data-tone='cyan'] {
    --tone: #22d3ee;
}
.history-dot {
    position: absolute;
    top: 0.75rem;
    left: -2.5rem;
    display: grid;
    place-items: center;
    width: 1.75rem;
    height: 1.75rem;
    border-radius: 9999px;
    color: var(--tone);
    background: var(--card-bg, var(--p-content-background));
    box-shadow:
        inset 0 0 0 1.5px var(--tone),
        0 0 0 3px var(--card-bg, var(--p-content-background));
}
.history-dot::after {
    content: '';
    position: absolute;
    inset: 0;
    border-radius: inherit;
    background: var(--tone-soft);
}
.history-card {
    padding: 0.75rem 0.875rem;
    border-radius: 0.875rem;
    border: 1px solid var(--p-content-border-color);
    background: var(--card-bg, var(--p-content-background));
    transition:
        transform 0.15s ease,
        box-shadow 0.15s ease,
        border-color 0.15s ease;
}
.history-card:hover {
    transform: translateY(-1px);
    border-color: color-mix(in srgb, var(--tone) 45%, transparent);
    box-shadow: 0 6px 18px -10px color-mix(in srgb, var(--tone) 60%, transparent);
}
@media (prefers-reduced-motion: reduce) {
    .history-card {
        transition: border-color 0.15s ease;
    }
    .history-card:hover {
        transform: none;
        box-shadow: none;
    }
}
.history-badge {
    display: inline-flex;
    align-items: center;
    padding: 0.25rem 0.5rem;
    border-radius: 9999px;
    font-size: 0.6875rem;
    font-weight: 700;
    line-height: 1;
    color: var(--tone);
    background: var(--tone-soft);
}
.history-post-link {
    color: var(--p-primary-color);
    text-decoration: underline;
    text-decoration-color: color-mix(in srgb, var(--p-primary-color) 40%, transparent);
    text-underline-offset: 3px;
}
.history-post-link:hover {
    text-decoration-color: currentColor;
}

/* ── 정정: 원문 아래 덧붙인 메모(옅은 노란 쪽지 + 점선 왼쪽 선, 살짝 기울임) ── */
.history-note {
    padding: 0.375rem 0.625rem;
    border-left: 3px dashed #eab308;
    border-radius: 0.375rem;
    font-size: 0.75rem;
    line-height: 1.5;
    color: #713f12;
    background: #fef9c3;
    transform: rotate(-0.25deg);
}
html[data-color-scheme='dark'] .history-note {
    color: #fde68a;
    background: rgb(250 204 21 / 0.08);
    border-left-color: rgb(250 204 21 / 0.55);
}
</style>
