<template>
    <!--
        글 목록 가젯(`POST_LIST`) — 게시판·정렬·개수는 서버가 정해 `data.items` 로 준다(화면은 자르지 않는다). 줄 모양·꾸미기는 `GadgetPostRow` 가 지킨다.
        두 열(`columns: 2`)은 순위 번호가 보이면 세로로 먼저 채우고(1~5위 왼쪽, 6~10위 오른쪽 — `gadget-cols2`), 그 밖(최신순 등)은 가로로 채운다(왼쪽 → 오른쪽, 위 → 아래 —
        맨 위 줄이 가장 최근, 세로로 채우면 읽는 순서를 알기 어려웠다, 2026-11-06 사용자). 첫 글을 크게 하면 가로로(큰 글이 두 칸). 칸이 좁으면 한 열.
        인기글 기간 탭(`data.periods` — 실시간·어제·이번 주, 사용자 결정 2026-10-28): 기간별 순위를 한 번에 받아 탭으로 바꿔 그린다(가젯은 서버를 부르지 않는다). 탭은 `/popular` 화면과 같은 이름이다.
        한 열(모바일, 격자 `stack` — 모든 테마): 두 열을 쓰지 않고 한 열. 기간 탭은 알약이 아닌 작은 글자 탭(고른 탭만 굵게 + 밑줄, 2026-11-05 사용자 결정) — 모바일은 누르기 쉽게 높이 32px.
        첫 글 작은 사진 줄(`lead: THUMB`): 두 열이면 두 칸을 차지하고 아래 구분선(home-news-contract).
        모바일 쪽 넘기기(`mobilePages` 2~3, home-news-contract): 한 열이면 받은 글을 앞에서부터 `mobilePageSize` 개씩 쪽으로 나눠 가로로 밀어 넘긴다(쪽마다 카드 글자 폭을 꽉 채워 옆 쪽이 비치지 않게 — 쪽 시작에 스냅).
        아래 동그라미(쪽 수만큼, 지금 쪽 강조 — 누르면 그 쪽으로, 밀면 따라간다). 쪽들은 가로 flex 라 가장 긴 쪽 높이로 같다. 첫 글 사진 줄(lead THUMB)은 쪽마다 첫 줄(사용자 2026-11-15). 인기글 기간 탭이 있으면 쪽 넘기기는 쓰지 않는다(순위 쪽이 따로 있다).
        태그 탭(`tagTabs` — post-tags-contract 「시안 2」): 「전체 · #태그 …」 글자 탭(`GadgetTagTabs`). PC 는 머리 제목 옆(`GadgetFrame` `head` 슬롯 — 머리를 숨긴 가젯·한 열은 목록 위 한 줄).
          탭마다의 글은 한 번에 받은 `data.tagged`(가젯은 서버를 부르지 않는다) — 탭을 바꾸면 목록만 바꾼다(첫 글 사진 줄·두 열·모바일 쪽 넘기기 그대로, 쪽은 첫 쪽으로).
          「더보기」는 대상이 한 게시판이면 `/boards/{slug}?tag=`(`UtilGadget.tagMoreTo`), 아니면 그대로. 인기글 기간 탭과 함께면 태그 탭은 쓰지 않는다.
        꽉 찬 높이(사용자 2026-12-02): 격자 모양(한 열 아님)에서는 글이 모자라도 설정 `count`(기간 탭은 그 쪽 10개) 줄이 다 찼을 때의 높이를 지킨다 — 보이지 않는 자리 줄(`UtilGadgetGhost`, 두 열이면 줄 수는 절반 올림),
          비었으면 빈 문구·탭 빈 안내는 그 위 가운데에 겹친다.
        모바일 뉴스형 카드(유형 `cardStyle`, 시안 B안 2026-12-10 — `UtilGadgetNewsCard`): 한 열이면 가젯 틀을 카드 없이 두고 글마다 카드(`GadgetPostNewsCard`).
          글마다 카드(`EACH`): 첫 글을 크게 보이는 설정(`lead: THUMB`·`HERO`)이면 첫 글(쪽 넘기기면 쪽마다 첫 글)만 카드, 나머지는 카드 상자 안 원래 목록.
          카드 한 장(`ONE` — 뉴스·공지): 카드 상자 하나 안에 [첫 글 카드 내용] + 원래 목록(`GadgetPostListCards`). 인기글 기간 탭은 탭 · 순위 목록 그대로 카드 한 장 안. 격자(PC)는 원래 모양.
        community 와 다른 점: 글 사이 광고(`inlineAd`)·채운 줄 표시(`fills`)는 옮기지 않았다.
    -->
    <GadgetFrame :gadget="gadget" :empty="frameEmpty" :empty-icon="cfg.sort === 'POPULAR' ? 'pi pi-chart-line' : 'pi pi-file'" :more-to="tagMore" :ghost="fillOn" :plain="newsCards || oneBox">
        <template v-if="tagTabs.length && tabsInHead" #head>
            <GadgetTagTabs v-model="tag" :tags="tagTabs" :id-base="uid" :panel-id="`${uid}-panel`" class="ml-2" />
        </template>
        <!-- 카드 한 장(`cardStyle: ONE` — 뉴스·공지): 태그 탭 · 첫 글 카드 · 목록 · 쪽 점까지 모두 카드 한 장 안(사용자 2026-12-10 「태그 탭은 카드 안 상단」). 그 밖은 감싸지 않는다(`contents`) -->
        <div :class="oneBox ? 'gadget-news-card mt-1 overflow-hidden' : 'contents'" :data-testid="oneBox ? 'home-post-one-card' : undefined">
        <GadgetTagTabs v-if="tagTabs.length && !tabsInHead" v-model="tag" :tags="tagTabs" :id-base="uid" :panel-id="`${uid}-panel`" :stacked="stacked" :class="oneBox ? 'border-b border-surface px-3.5 pb-1 pt-2' : 'mb-2.5'" />
        <div v-if="periods" class="flex items-center gap-3" :class="oneBox ? 'border-b border-surface px-3.5 pt-1.5' : 'mb-2.5'">
            <div role="tablist" :aria-label="t('home.periodTabs')" class="flex gap-3.5" data-testid="home-period-tabs">
                <button
                    v-for="key in periodKeys"
                    :id="`${uid}-tab-${key}`"
                    :key="key"
                    type="button"
                    role="tab"
                    :aria-selected="key === period"
                    :aria-controls="`${uid}-panel`"
                    class="inline-flex shrink-0 items-center border-b-2 text-xs focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
                    :class="[key === period ? 'border-primary font-bold text-color' : 'border-transparent text-muted-color hover:text-color', stacked ? 'min-h-8' : 'min-h-6']"
                    @click="period = key"
                >
                    {{ UtilFeedMessages.periodLabel(t, key) }}
                </button>
            </div>
            <!-- 순위 쪽(보배드림식) — 기간마다 10개씩, 1~10 · 11~20 -->
            <div v-if="pageCount > 1" role="group" :aria-label="t('home.rankPages')" class="ml-auto flex shrink-0 items-center gap-0.5" data-testid="home-rank-pages">
                <button
                    v-for="p in pageCount"
                    :key="p"
                    type="button"
                    :aria-pressed="p - 1 === page"
                    :aria-label="t('home.rankRangeLabel', rangeOf(p - 1))"
                    class="inline-flex items-center rounded px-1.5 text-[0.6875rem] tabular-nums focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                    :class="[p - 1 === page ? 'bg-surface-100 font-bold text-color dark:bg-surface-800' : 'text-muted-color hover:text-color', stacked ? 'min-h-8' : 'min-h-6']"
                    data-testid="home-rank-page"
                    @click="page = p - 1"
                >
                    {{ t('home.rankRange', rangeOf(p - 1)) }}
                </button>
            </div>
        </div>
        <!-- 빈 상태 안내와 같은 위·아래 균형(`data-grid-float`) -->
        <p
            v-if="tabEmpty && !fillOn"
            :id="`${uid}-panel`"
            role="tabpanel"
            :aria-labelledby="selectedTabId"
            class="m-0 py-6 text-center text-sm text-muted-color"
            data-grid-float
            :data-testid="periods ? 'home-period-empty' : 'home-tag-empty'"
        >
            {{ periods ? t('home.periodEmpty') : t('postTag.tabEmpty') }}
        </p>
        <!-- 모바일 뉴스형 카드(`cardStyle: EACH`, 첫 글 크게 아님): 글마다 카드, 쪽 넘기기·자리 줄은 쓰지 않는다 -->
        <ul
            v-else-if="allCards"
            :id="tabbed ? `${uid}-panel` : undefined"
            :role="tabbed ? 'tabpanel' : undefined"
            :aria-labelledby="tabbed ? selectedTabId : undefined"
            class="m-0 flex list-none flex-col gap-2.5 p-0 pt-1"
            data-testid="home-post-news-list"
        >
            <GadgetPostNewsCard v-for="row in shown" :key="row.id" :item="UtilGadgetNewsCard.fromPost(row)" :new-hours="cfg.newBadgeHours" small />
        </ul>
        <!-- 모바일 쪽 넘기기 -->
        <div
            v-else-if="pages"
            :id="tabbed ? `${uid}-panel` : undefined"
            :role="tabbed ? 'tabpanel' : undefined"
            :aria-labelledby="tabbed ? selectedTabId : undefined"
            data-testid="home-post-pages"
        >
            <div ref="pager" class="flex snap-x snap-mandatory overflow-x-auto overscroll-x-contain [scrollbar-width:none] [&::-webkit-scrollbar]:hidden" role="group" :aria-label="t('home.scrollRowLabel', { name: gadget.title })" @scroll.passive="onPagerScroll">
                <!-- 모바일 뉴스형 카드(글마다 카드는 위 갈래)면 쪽마다 카드 묶음(`GadgetPostListCards`) -->
                <div v-for="(pg, p) in pages" :key="p" class="w-full shrink-0 snap-start" data-testid="home-post-page">
                    <GadgetPostListCards v-if="newsCards" :rows="pg" :cfg="cfg" :one="oneCard" :lead="leadCard" :ranked="ranked" :rank-base="p * cfg.mobilePageSize" />
                    <ul v-else class="m-0 list-none p-0">
                        <GadgetPostRow
                            v-for="(row, i) in pg"
                            :key="row.id"
                            :row="row"
                            :cfg="cfg"
                            :rank="ranked ? p * cfg.mobilePageSize + i + 1 : null"
                            :hero="hero && p === 0 && i === 0"
                            :lead-thumb="leadThumb && i === 0"
                            :class="leadThumb && i === 0 ? leadThumbClass : ''"
                        />
                    </ul>
                </div>
            </div>
            <div role="group" :aria-label="t('home.pageDots', { name: gadget.title })" class="mt-1 flex justify-center gap-0.5" :class="oneCard ? 'pb-1' : ''" data-testid="home-post-page-dots">
                <button
                    v-for="(_, p) in pages"
                    :key="p"
                    type="button"
                    class="grid size-6 place-items-center rounded-full focus-visible:outline-2 focus-visible:outline-primary"
                    :aria-label="t('home.pageDot', { n: p + 1, total: pages.length })"
                    :aria-current="p === pageNow ? 'true' : undefined"
                    data-testid="home-post-page-dot"
                    @click="goPage(p)"
                >
                    <span class="block size-1.5 rounded-full" :class="p === pageNow ? 'bg-primary' : 'bg-surface-300 dark:bg-surface-600'" aria-hidden="true" />
                </button>
            </div>
        </div>
        <!-- 모바일 뉴스형 카드 묶음(쪽 넘기기 없음) — 카드 한 장(`ONE`) 또는 첫 글 카드 + 카드 상자 안 나머지 목록 -->
        <div
            v-else-if="newsCards"
            :id="tabbed ? `${uid}-panel` : undefined"
            :role="tabbed ? 'tabpanel' : undefined"
            :aria-labelledby="tabbed ? selectedTabId : undefined"
            data-testid="home-post-card-group"
        >
            <GadgetPostListCards :rows="shown" :cfg="cfg" :one="oneCard" :lead="leadCard" :ranked="ranked" />
        </div>
        <!-- 격자 모양에서는 모자란 줄을 보이지 않는 자리 줄로 채워 `count` 줄이 다 찼을 때의 높이를 지킨다(사용자 2026-12-02) — 고른 탭이 비었으면 안내를 그 위 가운데에 겹친다 -->
        <div v-else class="relative min-w-0" :class="oneBox ? 'px-3.5 py-1' : ''">
            <ul
                ref="listEl"
                :id="tabbed ? `${uid}-panel` : undefined"
                :role="tabbed ? 'tabpanel' : undefined"
                :aria-labelledby="tabbed ? selectedTabId : undefined"
                class="m-0 list-none p-0"
                :class="listClass"
                :style="listStyle"
                data-testid="home-post-list"
            >
                <GadgetGhost v-for="(row, i) in rows" :key="row.id" :on="fill.ghosts.has(row)">
                    <GadgetPostRow
                        v-bind="UtilGadgetGhost.attrs(fill.ghosts.has(row))"
                        :row="row"
                        :cfg="cfg"
                        :rank="ranked ? page * RANK_PAGE + i + 1 : null"
                        :hero="hero && i === 0"
                        :lead-thumb="leadThumb && i === 0"
                        :dense="!!periods"
                        :class="[(hero || leadThumb) && i === 0 ? 'col-span-full' : '', leadThumb && i === 0 ? leadThumbClass : '', i === leftColumnEnd ? '@min-[28rem]:border-b-0!' : '', cutRows.has(i) ? 'invisible' : '']"
                    />
                </GadgetGhost>
            </ul>
            <p v-if="tabEmpty && fillOn && !frameEmpty" class="absolute inset-0 m-0 flex items-center justify-center text-center text-sm text-muted-color" :data-testid="periods ? 'home-period-empty' : 'home-tag-empty'">
                {{ periods ? t('home.periodEmpty') : t('postTag.tabEmpty') }}
            </p>
        </div>
        </div>
    </GadgetFrame>
</template>

<script setup lang="ts">
import type { PostFeedRow } from '~/composables/board/api/usePostApi.types';
import type { PopularPeriod } from '~/composables/home/api/useHomeApi.types';
import type { Gadget } from '~/composables/gadget/api/useGadgetApi.types';
import UtilFeedMessages from '~/utils/util-feed-messages';
import UtilGadget from '~/utils/util-gadget';
import UtilGadgetGhost from '~/utils/util-gadget-ghost';
import UtilGadgetNewsCard from '~/utils/util-gadget-news-card';
import UtilPostTag from '~/utils/util-post-tag';

interface Props {
    gadget: Gadget;
}

const props = withDefaults(defineProps<Props>(), {});
const { t } = useI18n();
const uid = useId();

/** 템플릿이 고른 모바일 「목록형」(`mobile.listRows`, 한 열일 때만 — 사용자 2026-11-19 시험) */
const listRows = useGadgetListRows();
/** 「목록형」(폭과 무관) — 두 줄 줄(최신글)은 데스크톱도 같은 줄 */
const listLook = useGadgetListLook();
/**
 * 글 목록 설정(정규화) — 목록형이면 최신글 줄(줄마다 구분선 · 왼쪽 사진 칸 + 제목 한 줄 + 정보 줄 …… 추천 · 보통 줄 간격). 뉴스형 한 줄(`LINE`)은 모바일에서 선만.
 * 촘촘 줄(`COMPACT` — 인기글 순위)은 모바일(한 열)에서 줄마다 선만 더한다(줄 위아래 8px — `GadgetPostRow`). 인기글을 최신글 줄로 바꿔 봤다가 처음 모양으로 되돌림(사용자 2026-11-19)
 */
/** 한 열(모바일)인가 — 그러면 두 열 설정이어도 한 열 */
const stacked = useGadgetStacked();
const cfg = computed(() => {
    const base = UtilGadget.postList(props.gadget.config);
    if (!listLook) return base;
    // 촘촘 줄(인기글)·뉴스형 한 줄(뉴스)은 모바일(한 열)에서 줄마다 선만 더한다(사용자 2026-11-19 「뉴스 가젯에도 아래 목록 선」)
    if (base.rowStyle === 'COMPACT' || base.rowStyle === 'LINE') return listRows.value ? { ...base, dividers: true } : base;
    // 두 줄 줄(최신글 — 모바일·데스크톱 같게) — 줄 위아래 여백 보통(10px) · 제목 한 줄 + 왼쪽 사진 칸(사진 없는 글은 게시판 이모지 · 없으면 첫 글자)
    return { ...base, dividers: true, rowSpacing: 'NORMAL' as const, thumbnail: 'LEFT' as const, titleLines: 1 as const };
});
/** 기간 탭의 기간별 글 — 없으면 탭 없이 `items` */
const periods = computed(() => UtilGadget.postPeriods(props.gadget.data));
/** 보이는 기간 탭(받은 기간만, 실시간 · 어제 · 이번 주 순) */
const periodKeys = computed(() => (['REALTIME', 'YESTERDAY', 'WEEK'] as const).filter((key) => periods.value?.[key] !== undefined));
/** 고른 기간 — 처음은 글이 있는 첫 기간(실시간 → 어제 → 이번 주, 다 비면 받은 첫 기간). 실시간이 비어 큰 빈 카드가 먼저 보이지 않게 */
const period = ref<PopularPeriod>('REALTIME');
watch(periodKeys, (keys) => {
    if (!keys.length) return;
    if (keys.includes(period.value as (typeof keys)[number]) && (periods.value?.[period.value]?.length ?? 0) > 0) return;
    period.value = keys.find((key) => (periods.value?.[key]?.length ?? 0) > 0) ?? keys[0]!;
}, { immediate: true });

/* ── 태그 탭(post-tags-contract) ── */

/** 보이는 태그 탭 — 인기글 기간 탭과 함께면 쓰지 않는다 */
const tagTabs = computed(() => (periods.value ? [] : cfg.value.tagTabs));
/** 탭별 글(`data.tagged`) */
const tagged = computed(() => UtilGadget.postTagged(props.gadget.data));
/** 고른 태그 — `''` = 전체(지금 목록) */
const tag = ref('');
// 설정이 바뀌어(관리자 미리보기) 고른 탭이 없어지면 전체로
watch(tagTabs, (tabs) => {
    if (tag.value && !UtilPostTag.has(tabs, tag.value)) tag.value = '';
});
/** 「전체」 목록 */
const baseItems = computed(() => UtilGadget.postItems(props.gadget.data));
/** 고른 태그의 「더보기」(대상이 한 게시판일 때만) — 아니면 가젯 「더보기」 그대로 */
const tagMore = computed(() => (tag.value ? UtilGadget.tagMoreTo(props.gadget.more?.to, props.gadget.config, tag.value) : null));
/** 탭이 있는 목록인가(기간 탭 · 태그 탭) — 목록이 탭 패널이 된다 */
const tabbed = computed(() => Boolean(periods.value) || tagTabs.value.length > 0);
/** 고른 탭의 id(목록 `aria-labelledby`) — `GadgetTagTabs` 의 id 규칙과 같다 */
const selectedTabId = computed(() => {
    if (periods.value) return `${uid}-tab-${period.value}`;
    const i = tag.value ? tagTabs.value.findIndex((x) => UtilPostTag.key(x) === UtilPostTag.key(tag.value)) : -1;
    return `${uid}-tag-${i < 0 ? 'all' : i}`;
});
/** 한 열이 아니고 머리가 보이면 태그 탭은 머리 제목 옆, 아니면 목록 위 한 줄 */
const tabsInHead = computed(() => !stacked.value && props.gadget.style.headerStyle !== 'HIDDEN');

const items = computed(() => {
    if (periods.value) return periods.value[period.value] ?? [];
    return tag.value ? UtilGadget.taggedRows(tagged.value, tag.value) : baseItems.value;
});
/** 빈 가젯인가 — 태그 탭이 있으면 전체·모든 태그 글이 비었을 때만(고른 태그만 비면 탭은 남기고 안내) */
const frameEmpty = computed(() => {
    if (tagTabs.value.length) return baseItems.value.length === 0 && tagTabs.value.every((x) => UtilGadget.taggedRows(tagged.value, x).length === 0);
    return props.gadget.empty || (!periods.value && items.value.length === 0);
});

/** 기간 탭 목록은 10개씩 쪽을 나눈다(설정 개수가 20이면 1~10 · 11~20 — 사용자 결정 2026-11-06, 보배드림식) */
const RANK_PAGE = 10;
const page = ref(0);
const pageCount = computed(() => (periods.value ? Math.ceil(items.value.length / RANK_PAGE) : 1));
watch(period, () => {
    page.value = 0;
});
watch(pageCount, (n) => {
    if (page.value >= n) page.value = 0;
});
/** 그리는 줄 — 기간 탭이면 고른 쪽의 10개, 아니면 전부 */
const shown = computed(() => (periods.value ? items.value.slice(page.value * RANK_PAGE, (page.value + 1) * RANK_PAGE) : items.value));
function rangeOf(p: number) {
    return { from: p * RANK_PAGE + 1, to: Math.min((p + 1) * RANK_PAGE, items.value.length) };
}
const ranked = computed(() => UtilGadget.rankShown(cfg.value));
/** 모바일 뉴스형 카드인가(한 열 + 유형 `cardStyle` — 기간 탭 목록은 제외). 그러면 가젯 틀은 카드 없이 */
const newsCards = computed(() => stacked.value && UtilGadgetNewsCard.on(props.gadget.config) && !periods.value);
/** 카드 한 장(`ONE` — 뉴스·공지) */
const oneCard = computed(() => newsCards.value && UtilGadgetNewsCard.mode(props.gadget.config) === 'ONE');
/**
 * 카드 한 장 상자(`cardStyle: ONE` + 한 열) — 뉴스·공지(첫 글 카드 + 목록)와 인기글 기간 탭(탭 · 순위 목록 그대로, 사용자 2026-12-10 「커뮤니티 라운지 카드형」)이 같이 쓴다.
 * 기간 탭은 글 카드 묶음(`newsCards`)을 쓰지 않고 원래 순위 목록을 카드 한 장 안에 그린다
 */
const oneBox = computed(() => stacked.value && UtilGadgetNewsCard.mode(props.gadget.config) === 'ONE');
/** 첫 글을 카드로(첫 글을 크게 보이는 설정 — 뉴스) */
const leadCard = computed(() => newsCards.value && (cfg.value.lead === 'THUMB' || cfg.value.lead === 'HERO'));
/** 글마다 카드(`EACH` + 첫 글 크게 아님) — 그 밖의 카드 모양은 `GadgetPostListCards` */
const allCards = computed(() => newsCards.value && !oneCard.value && !leadCard.value);

/* ── 꽉 찬 높이(사용자 2026-12-02 「데이터가 다 꽉 찬 상태일 때의 높이」) ── */

/** 격자 모양(한 열 아님)이면 모자란 줄을 보이지 않는 자리 줄로 채운다(`UtilGadgetGhost`) */
const fillOn = useGadgetFillRows();
/** 설정 개수(1~30, 기본 10 — 서버 `GadgetConfigs`) */
const want = computed(() => UtilGadgetGhost.count(props.gadget.config, 'count', { initial: 10, min: 1, max: 30 }));
/** 고른 탭·쪽이 비었는가(기간 탭·태그 탭) */
const tabEmpty = computed(() => Boolean(periods.value || tag.value) && items.value.length === 0);
/**
 * 그리는 줄 + 자리 줄 — 꽉 찬 줄 수는 기간 탭이면 그 쪽이 다 찼을 때(10개씩 — 마지막 쪽은 남은 개수), 그 밖은 설정 개수.
 * 두 열이면 줄 수가 절반(올림)이 되는 것은 격자가 그대로 한다. 모자란 줄은 마지막 줄을 본뜨고, 없으면 가짜 줄(같은 `GadgetPostRow`)
 */
const fill = computed(() => {
    const full = periods.value ? Math.min(RANK_PAGE, want.value - page.value * RANK_PAGE) : want.value;
    return UtilGadgetGhost.fill(shown.value, full, fillOn.value, UtilGadgetGhost.post);
});
const rows = computed(() => fill.value.rows);

/* ── 칸 안에 다 들어가는 줄만(사용자 2026-12-14 「뉴스 목록이 바닥선과 붙어 있다」) ── */

/**
 * 칸 높이보다 줄이 많으면(뉴스를 9칸으로 줄여 두 열 → 한 열이 된 때 등) 끝 줄이 카드 바닥에 반쯤 잘려 붙는다.
 * 카드 바닥 테두리에 닿는 줄은 보이지 않게(자리는 그대로 — 재는 값이 흔들리지 않게) 둔다. 한 열(모바일)은 칸 높이가 없어 재지 않는다
 */
const listEl = ref<HTMLUListElement | null>(null);
const cutRows = ref<ReadonlySet<number>>(new Set());
let fitObserver: ResizeObserver | null = null;
function measureFit(): void {
    const ul = listEl.value;
    const card = ul?.closest<HTMLElement>('.gadget-card');
    if (!ul || !card || stacked.value) {
        if (cutRows.value.size) cutRows.value = new Set();
        return;
    }
    // 카드 테두리에 닿거나 넘는 줄만(테두리 6px 안쪽까지) — 안 여백에 조금 걸치는 줄(최신글 TIGHT 등)은 지금처럼 둔다
    const limit = card.getBoundingClientRect().bottom - 6;
    const next = new Set<number>();
    Array.from(ul.children).forEach((li, i) => {
        if (li.getBoundingClientRect().bottom > limit) next.add(i);
    });
    if (next.size !== cutRows.value.size || [...next].some((i) => !cutRows.value.has(i))) cutRows.value = next;
}
onMounted(() => {
    if (typeof ResizeObserver === 'undefined') return;
    fitObserver = new ResizeObserver(() => measureFit());
    watch(
        listEl,
        (ul) => {
            fitObserver?.disconnect();
            const card = ul?.closest<HTMLElement>('.gadget-card');
            // 목록 위 칸(머리·탭·첫 글)의 키가 바뀌면 목록이 크기는 그대로 위아래로만 움직인다 — 카드의 자식·목록의 형제도 본다
            const watched = new Set<Element>([...(card ? [card, ...Array.from(card.children)] : []), ...(ul?.parentElement ? Array.from(ul.parentElement.children) : [])]);
            if (ul) watched.add(ul);
            watched.forEach((el) => fitObserver?.observe(el));
            measureFit();
        },
        { immediate: true },
    );
});
watch([rows, stacked], () => nextTick(measureFit));
if (import.meta.client) void document.fonts?.ready.then(() => measureFit());
onBeforeUnmount(() => fitObserver?.disconnect());

const hero = computed(() => cfg.value.lead === 'HERO' && rows.value.length > 0);
/** 첫 글만 작은 사진 줄(`lead: THUMB` — 왼쪽 작은 사진 + 제목 + 메타) — 나머지 줄은 설정 그대로 */
const leadThumb = computed(() => cfg.value.lead === 'THUMB' && rows.value.length > 0);
/** 첫 글 사진 줄 아래 구분선 */
const LEAD_THUMB_CLASS = 'mb-2.5 border-b border-surface pb-2.5';
/** 모바일 목록형(줄마다 선)은 첫 글 사진 줄 아래도 다른 줄과 같은 여백 — 선 아래 바깥 여백 없이 안 여백 8px(사용자 2026-11-19 「상단 영역 여백을 아래 행들과 맞춰」) */
const leadThumbClass = computed(() => (listRows.value ? 'border-b border-surface pb-2' : LEAD_THUMB_CLASS));
/** 첫 글이 두 칸을 차지하는가(크게 · 작은 사진 줄) — 그러면 두 열은 가로로 채운다 */
const wideFirst = computed(() => hero.value || leadThumb.value);

/** 두 열 — 순위 목록(큰 글 없음)은 세로로 먼저(행 수 = 글 수의 절반 올림), 그 밖은 가로 격자 */
const listClass = computed(() => {
    // 한 열은 줄을 펴지 않는다 — 인기글 줄 간격은 줄 여백으로 고정해 쪽마다 같다(`GadgetPostRow` `dense`, 2026-11-06 사용자)
    if (cfg.value.columns !== 2 || stacked.value) return '';
    // 칸이 좁아 한 열일 때도 열 폭을 `minmax(0,1fr)` 로 묶는다 — 암묵 열(auto)은 한 줄 제목(nowrap)만큼 늘어 카드 밖으로 넘친다(뉴스 9칸, irobit-talk-contract 「홈 배치」)
    return wideFirst.value || !ranked.value ? 'grid grid-cols-[minmax(0,1fr)] @min-[28rem]:grid-cols-2 @min-[28rem]:gap-x-6' : 'gadget-cols2';
});
/** 세로로 채우는 두 열의 왼쪽 열 끝 줄(`last:` 는 오른쪽 열 끝에만 걸린다) — 두 열이 아니면 -1 */
const leftColumnEnd = computed(() => (cfg.value.columns === 2 && !wideFirst.value && ranked.value && !stacked.value && rows.value.length > 1 ? Math.ceil(rows.value.length / 2) - 1 : -1));
const listStyle = computed(() => (cfg.value.columns === 2 && !wideFirst.value && ranked.value && !stacked.value ? { '--gx-rows': String(Math.ceil(rows.value.length / 2)) } : undefined));

/* ── 모바일 쪽 넘기기(`mobilePages` 2~3) ── */

/**
 * 쪽마다의 글 — 한 열이고 쪽 넘기기를 켰을 때 받은 글을 앞에서부터 `mobilePageSize` 개씩(쪽 수까지 — 나머지 글은 PC 만 보인다).
 * 기간 탭 목록은 순위 쪽이 따로 있어 나누지 않는다. 한 쪽 분량도 안 되면 null(보통 목록)
 */
const pages = computed<PostFeedRow[][] | null>(() => {
    if (!stacked.value || periods.value || cfg.value.mobilePages < 2) return null;
    const size = cfg.value.mobilePageSize;
    const out: PostFeedRow[][] = [];
    for (let p = 0; p < cfg.value.mobilePages; p++) {
        const page = shown.value.slice(p * size, (p + 1) * size);
        if (page.length) out.push(page);
    }
    return out.length > 1 ? out : null;
});
const pager = ref<HTMLElement | null>(null);
const pagerIndex = ref(0);
/** 지금 쪽(쪽 수가 줄면 끝 쪽으로) */
const pageNow = computed(() => Math.min(pagerIndex.value, Math.max(0, (pages.value?.length ?? 1) - 1)));
// 태그 탭을 바꾸면 첫 쪽으로(그 태그 글로 쪽을 다시 나눈다)
watch(tag, () => {
    pagerIndex.value = 0;
    pager.value?.scrollTo({ left: 0 });
});

/** 밀면 지금 쪽을 따라간다 — 쪽 폭이 같아 끝까지 민 거리를 쪽 수로 나눈다 */
function onPagerScroll(): void {
    const el = pager.value;
    const n = pages.value?.length ?? 0;
    if (!el || n < 2) return;
    const max = el.scrollWidth - el.clientWidth;
    pagerIndex.value = max > 0 ? Math.round((el.scrollLeft / max) * (n - 1)) : 0;
}

/** 동그라미를 누르면 그 쪽으로(움직임 줄이기 설정이면 바로) */
function goPage(p: number): void {
    const el = pager.value;
    const first = el?.children[0] as HTMLElement | undefined;
    const target = el?.children[p] as HTMLElement | undefined;
    if (!el || !first || !target) return;
    pagerIndex.value = p;
    const reduce = typeof window !== 'undefined' && window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    el.scrollTo({ left: target.offsetLeft - first.offsetLeft, behavior: reduce ? 'auto' : 'smooth' });
}
</script>
