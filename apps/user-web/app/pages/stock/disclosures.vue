<template>
    <!--
        공시 소식 전체 목록 `/stock/disclosures`(stock-page-contract — 사용자 2026-12-08 주식 서브 메뉴 「공시 소식」 = DART 공시 전체 목록 화면).
        배치: 보통 본문 폭 + 사이트 사이드 메뉴(🔥불장연구소 묶음 — 게시판 화면과 같은 메뉴, 셸이 그린다).
        목록: 종류 거르기(전체 · 실적 · 증자 · 자사주 · 계약 · 기타 — 주소 `?kind=`) → 날짜로 묶은 공시 줄(시각 · 종류 칩 · 회사 · 공시 이름, 줄 전체가 DART 원문 새 탭) → 「더 보기」(커서).
        수집이 꺼져 있으면(`configured: false` — DART 인증키 없음) 「수집이 아직 꺼져 있어요」. 보관은 서버가 7일이라 그만큼만 보인다(안내 한 줄).
        서버: `GET /api/stock/disclosures/list?kind&before&size` → `{configured, items, nextBefore}`.
    -->
    <div data-testid="stock-disclosures-page">
        <section class="gadget-card min-w-0" :aria-labelledby="headingId">
            <div class="gadget-head flex min-w-0 items-center gap-1.5 pt-1">
                <NuxtLink
                    :to="UtilStock.PATH"
                    class="inline-flex shrink-0 items-center gap-1 rounded text-[0.8125rem] text-muted-color hover:text-color focus-visible:outline-2 focus-visible:outline-primary"
                    data-testid="stock-disclosures-back"
                >
                    <i class="pi pi-angle-left text-xs" aria-hidden="true" />{{ t('stock.disclosuresBack') }}
                </NuxtLink>
                <span class="text-muted-color" aria-hidden="true">·</span>
                <i class="pi pi-megaphone text-sm text-primary" aria-hidden="true" />
                <h1 :id="headingId" class="m-0 truncate text-lg font-bold">{{ t('stock.disclosuresPageTitle') }}</h1>
                <!-- 즐겨찾기 ☆ — 이 주소를 가리키는 공개 메뉴 링크 항목(PATH)이 있을 때만(게시판 제목 옆과 같은 ☆, board-favorites-contract) -->
                <PageLinkFavoriteStar />
            </div>
            <p class="m-0 mt-1 text-[0.8125rem] leading-relaxed text-muted-color">{{ t('stock.disclosuresPageLead') }}</p>

            <!-- 종류 거르기 — 주소의 `?kind=` 가 상태(뒤로 가기 기록을 쌓지 않는다) -->
            <nav class="mt-3 flex gap-1.5 overflow-x-auto pb-1 [scrollbar-width:none]" :aria-label="t('stock.disclosuresKindsLabel')" data-testid="stock-disclosures-kinds">
                <NuxtLink
                    v-for="k in kindOptions"
                    :key="k.value ?? 'ALL'"
                    :to="{ path: UtilStock.DISCLOSURES_PATH, query: k.value ? { kind: k.value } : {} }"
                    replace
                    class="inline-flex h-8 shrink-0 items-center rounded-full border px-3 text-[0.8125rem] focus-visible:outline-2 focus-visible:outline-primary"
                    :class="kind === k.value ? 'border-(--p-text-color) bg-(--p-text-color) font-semibold text-(--p-content-background)' : 'border-hairline hover:bg-surface-100 dark:hover:bg-surface-800'"
                    :aria-current="kind === k.value ? 'page' : undefined"
                    :data-testid="`stock-disclosures-kind-${k.value ?? 'ALL'}`"
                >
                    {{ k.label }}
                </NuxtLink>
            </nav>

            <div v-if="status === 'loading' && items.length === 0" class="mt-2" role="status" :aria-label="t('stock.disclosuresLoading')">
                <div v-for="n in 10" :key="n" class="border-t border-hairline py-3 first:border-t-0" aria-hidden="true">
                    <div class="h-4 animate-pulse rounded bg-surface-100 dark:bg-surface-800" :class="n % 2 ? 'w-11/12' : 'w-3/4'" />
                </div>
            </div>
            <ErrorState v-else-if="status === 'error' && items.length === 0" :title="t('stock.disclosuresLoadFailed')" :description="errorMessage" retry @retry="reload" />
            <EmptyState v-else-if="status === 'ready' && !configured" :title="t('stock.disclosuresOff')" :description="t('stock.disclosuresOffHint')" icon="pi pi-megaphone" />
            <EmptyState v-else-if="status === 'ready' && items.length === 0" :title="t('stock.disclosuresListEmpty')" icon="pi pi-megaphone" />
            <template v-else>
                <div v-for="g in groups" :key="g.day" class="mt-3" data-testid="stock-disclosures-day">
                    <h2 class="m-0 border-b border-hairline pb-1.5 text-[0.8125rem] font-bold tabular-nums text-muted-color">{{ g.label }}</h2>
                    <ul class="m-0 list-none p-0">
                        <li v-for="d in g.items" :key="d.rcpNo" class="flex items-center gap-1 border-t border-hairline first:border-t-0">
                            <a
                                :href="UtilStock.dartUrl(d.rcpNo)"
                                target="_blank"
                                rel="noopener noreferrer"
                                class="group flex min-w-0 flex-1 items-center gap-2.5 py-2.5 text-sm focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary max-sm:flex-wrap max-sm:gap-y-1"
                                data-testid="stock-disclosure"
                            >
                                <span class="w-11 shrink-0 tabular-nums text-muted-color">{{ time.clock(d.at) }}</span>
                                <span class="inline-flex shrink-0 items-center rounded bg-surface-100 px-1.5 py-0.5 text-[0.6875rem] font-semibold leading-none text-muted-color dark:bg-surface-800">{{ t(`stock.disclosureKind.${d.kind}`) }}</span>
                                <span class="max-w-[10rem] shrink-0 truncate font-bold">{{ d.corpName }}</span>
                                <span class="min-w-0 flex-1 truncate group-hover:underline max-sm:basis-full max-sm:pl-[3.375rem]">{{ d.title }}</span>
                                <i class="pi pi-external-link shrink-0 text-[0.625rem] text-muted-color max-sm:hidden" aria-hidden="true" />
                                <span class="sr-only">{{ t('stock.newTab') }}</span>
                            </a>
                            <!-- 채팅에 인용(사용자 2026-12-09) — 주식 채팅 입력 줄에 이 공시를 붙인다 -->
                            <button
                                type="button"
                                class="grid size-8 shrink-0 cursor-pointer place-items-center rounded-md text-muted-color hover:bg-surface-100 hover:text-primary focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800"
                                :aria-label="`${t('stock.chatQuoteToChat')} — ${d.corpName} ${d.title}`"
                                :title="t('stock.chatQuoteToChat')"
                                data-testid="stock-disclosure-quote"
                                @click="quoteToChat(d.rcpNo)"
                            >
                                <i class="pi pi-comments text-xs" aria-hidden="true" />
                            </button>
                        </li>
                    </ul>
                </div>

                <div v-if="nextBefore || (status === 'error' && items.length > 0)" class="mt-3 flex flex-col items-center gap-1.5">
                    <p v-if="status === 'error'" class="m-0 text-xs text-red-600 dark:text-red-400" role="alert">{{ errorMessage }}</p>
                    <Button :label="t('stock.disclosuresListMore')" severity="secondary" outlined size="small" :loading="status === 'loading'" data-testid="stock-disclosures-more-btn" @click="loadMore" />
                </div>
            </template>

            <p class="m-0 mt-4 flex items-center gap-2 border-t border-hairline pt-2.5 text-[0.6875rem] leading-relaxed text-muted-color">
                <span class="min-w-0 flex-1">{{ t('stock.disclosuresSource') }} · {{ t('stock.disclosuresKeepNote') }}</span>
                <a :href="UtilStock.DART_HOME" target="_blank" rel="noopener noreferrer" class="shrink-0 rounded hover:text-color hover:underline focus-visible:outline-2 focus-visible:outline-primary">
                    {{ t('stock.disclosuresToDart') }} ›<span class="sr-only"> {{ t('stock.newTab') }}</span>
                </a>
            </p>
        </section>
    </div>
</template>

<script setup lang="ts">
import type { StockDisclosure, StockDisclosureKind } from '~/composables/stock/api/useStockApi.types';
import { ApiError } from '~/composables/common/useApiClient';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilStock from '~/utils/util-stock';

const { t, locale } = useI18n();
const route = useRoute();
const api = useStockApi();
const displayTime = useDisplayTime();
const time = computed(() => displayTime.value);
const headingId = useId();

/** 채팅에 인용 — 주식 페이지 채팅(모바일은 전체 화면)으로 가서 입력 줄에 붙인다 */
function quoteToChat(rcpNo: string): void {
    void navigateTo({ path: UtilStock.PATH, query: { tab: 'chat', quote: `dart:${rcpNo}` } });
}

/** 주소의 `?kind=` — 알 수 없는 값이면 전체 */
const kind = computed<StockDisclosureKind | null>(() => {
    const raw = route.query.kind;
    const v = Array.isArray(raw) ? raw[0] : raw;
    return UtilStock.DISCLOSURE_KINDS.includes(v as StockDisclosureKind) ? (v as StockDisclosureKind) : null;
});
const kindOptions = computed(() => [
    { value: null, label: t('stock.disclosuresKindAll') },
    ...UtilStock.DISCLOSURE_KINDS.map((k) => ({ value: k, label: t(`stock.disclosureKind.${k}`) })),
]);

const items = ref<StockDisclosure[]>([]);
const configured = ref(true);
const nextBefore = ref<string | null>(null);
const status = ref<'loading' | 'ready' | 'error'>('loading');
const errorMessage = ref('');
let controller: AbortController | null = null;

/** 표시 시간대 날짜로 묶는다(서버가 최근 순으로 준다) */
const groups = computed(() => {
    const out: { day: string; label: string; items: StockDisclosure[] }[] = [];
    const fmt = new Intl.DateTimeFormat(locale.value, { month: 'long', day: 'numeric', weekday: 'short' });
    for (const d of items.value) {
        const p = time.value.parts(d.at);
        const day = p ? `${p.y}-${p.mo}-${p.d}` : d.at.slice(0, 10);
        let g = out[out.length - 1];
        if (!g || g.day !== day) {
            const label = p ? fmt.format(new Date(Date.UTC(p.y, p.mo - 1, p.d, 12))) : day;
            g = { day, label, items: [] };
            out.push(g);
        }
        g.items.push(d);
    }
    return out;
});

async function fetchPage(before: string | null): Promise<void> {
    controller?.abort();
    const own = new AbortController();
    controller = own;
    status.value = 'loading';
    try {
        const res = await api.disclosureList(kind.value, before, UtilStock.DISCLOSURE_PAGE, own.signal);
        configured.value = res.configured;
        items.value = before ? [...items.value, ...res.items] : res.items;
        nextBefore.value = res.nextBefore;
        status.value = 'ready';
    } catch (e) {
        if (e instanceof ApiError && e.code === 'ABORTED') return;
        errorMessage.value = UtilBoardMessages.of(t, e);
        status.value = 'error';
    }
}
function reload(): void {
    items.value = [];
    nextBefore.value = null;
    void fetchPage(null);
}
function loadMore(): void {
    if (nextBefore.value) void fetchPage(nextBefore.value);
}

watch(kind, reload, { immediate: true });
onBeforeUnmount(() => controller?.abort());

useSeoMeta({
    title: () => t('stock.disclosuresPageTitle'),
    description: () => t('stock.disclosuresPageLead'),
});
</script>
