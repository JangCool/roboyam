<template>
    <!--
        게시판 카드 묶음 가젯(`BOARD_CARDS`) — 게시판마다 카드 하나(로고 + 이름 → 대표 글 사진·제목 → 최신 제목들 → 「게시판 가기 ›」). 네이버 언론사 카드를 본뜬 모양(community `GadgetBoardCards`).
        카드는 서버가 준 순서이고 글이 없는 게시판도 카드는 나온다. 열 수는 가젯 칸 폭을 따른다(`AUTO`: 1열 → 2열 → 넓으면 3열, 설정 `2`·`3` 은 그 열까지).
        한 열(모바일) + 템플릿이 `mobile.boardCardsScroll` 을 고르면(네이버형) 격자 대신 가로로 미는 카드 줄(`gadget-scroll-row` — 한 칸 84%, 줄 안 카드는 둥근 모서리).
        산업·주식(투자 고지) 게시판 카드에는 고지 한 줄이 늘 붙는다 — 카드의 `board.investmentNotice`(slug 로 짐작하지 않는다).
        로고 색: 자동은 운영자가 고른 게시판 표시색, 없으면 순서로 정한 색(`UtilBoard.toneAt`) · 고정 색 · 회색. 로고에는 글자가 늘 있다(색만으로 뜻을 전하지 않는다).
        설정 `cardHead` 가 꺼지면(관리자 ⚙ — 게시판 하나짜리 카드 가젯) 카드 머리(로고·이름)와 「게시판 가기 ›」를 그리지 않는다 — 가젯 제목·「더보기」가 그 게시판을 가리킨다. 투자 고지 줄은 그대로 붙는다.
        격자 모양(한 열 아님)에서는 글이 모자라도 카드마다 대표 글 + `perBoard` 줄이 다 찼을 때의 높이를 지킨다(보이지 않는 자리 줄 `UtilGadgetGhost`, 글 없는 게시판 안내는 그 위에 겹침 — 사용자 2026-12-02).
        대표 글 사진 자리(`leadPlaceholder`, 기본 켬): 사진이 없어도 빈 썸네일 자리(`EmptyThumb` — 뉴스 게시판은 뉴스 면)를 둬 카드끼리 모양이 같다.
        선: 카드 외곽선(`outline`)·줄 구분선(`dividers`)은 설정으로 켜고 기본은 끈다 — 선 대신 여백으로 나누고(가젯 제목과 첫 글 사이 10px — 글 목록 가젯과 같게) 줄에 마우스를 올리면 옅은 배경(2026-11-06 사용자 — 효과는 모든 가젯 공통 `gadget-hover`·설정 `hover`, 2026-11-10). 카드 테마의 평평한 카드형은 테마 카드 그대로.
    -->
    <GadgetFrame :gadget="gadget" :empty="gadget.empty || cards.length === 0" empty-icon="pi pi-th-large" :ghost="fillOn && cards.length > 0">
        <div
            :class="scroll ? 'gadget-scroll-row' : ['grid grid-cols-1', boxed ? 'gap-2.5 md:gap-3.5' : 'gap-x-8 gap-y-6 pt-2.5', colsClass]"
            :style="scroll ? { ...fixedVars, '--row-item': '84%' } : fixedVars"
            :role="scroll ? 'group' : undefined"
            :aria-label="scroll ? t('home.scrollRowLabel', { name: gadget.title }) : undefined"
            data-testid="home-board-cards"
        >
            <article v-for="(card, i) in view.cards" :key="card.board.slug" class="flex min-w-0 flex-col" :class="[innerCard, view.blank.has(card) ? 'relative' : '']" :data-headless="innerCard === 'gadget-card' ? '' : undefined" :aria-label="nameOf(card)" data-testid="home-board-card">
                <header v-if="cfg.cardHead" class="mb-3 flex items-center gap-2">
                    <span class="grid size-8 shrink-0 place-items-center rounded-full text-xs font-extrabold" :class="logoClass(i, card)" :style="logoStyle(card)" aria-hidden="true">{{ UtilBoard.iconText(nameOf(card)) }}</span>
                    <NuxtLink :to="`/boards/${card.board.slug}`" class="min-w-0 flex-1 truncate rounded text-[0.9375rem] font-extrabold hover:underline focus-visible:outline-2 focus-visible:outline-primary">{{ nameOf(card) }}</NuxtLink>
                </header>

                <FoldedRow v-if="card.lead" :reason="foldOf(card.lead)" kind="post" class="mb-2 py-2 text-sm" hide-class="pb-2">
                    <!-- 대표 글 = 작은 사진(글 두 줄 높이) + 제목 한 줄 · 본문 한 줄(넘치면 말줄임 — 2026-11-15 사용자) — 사진이 줄보다 커지지 않게. 사진이 없으면 같은 크기의 빈 썸네일(설정 `leadPlaceholder`, 기본 켬 — 끄면 제목만, 2026-11-06 사용자) -->
                    <NuxtLink v-bind="UtilGadgetGhost.attrs(view.ghosts.has(card.lead))" :to="`/posts/${card.lead.id}`" class="gadget-hover-photo mb-2 flex items-center gap-3 rounded focus-visible:outline-2 focus-visible:outline-primary" data-testid="home-board-lead">
                        <GadgetThumb v-if="card.lead.thumbnailUrl || cfg.leadPlaceholder" :src="view.ghosts.has(card.lead) ? null : card.lead.thumbnailUrl" :variant="UtilBoard.isNews(card.board.slug) ? 'news' : 'default'" ratio="16 / 10" class="w-[4.5rem] shrink-0" />
                        <span class="flex min-w-0 flex-1 flex-col gap-0.5">
                            <span class="gadget-hover-title truncate text-[0.9375rem] leading-snug" :class="listRows ? 'font-medium' : 'font-semibold'">{{ card.lead.title }}</span>
                            <span v-if="card.lead.excerpt" class="truncate text-[0.8125rem] leading-snug text-muted-color" data-testid="home-board-lead-excerpt">{{ card.lead.excerpt }}</span>
                        </span>
                    </NuxtLink>
                </FoldedRow>

                <ul v-if="card.items.length" class="m-0 list-none p-0" :class="listRows && card.lead ? 'border-t border-surface' : ''">
                    <li v-for="row in card.items" :key="row.id" v-bind="UtilGadgetGhost.attrs(view.ghosts.has(row))" :class="cfg.dividers ? 'border-t border-surface first:border-t-0' : ''">
                        <FoldedRow :reason="foldOf(row)" kind="post" class="py-2 text-sm" hide-class="pb-2">
                            <NuxtLink :to="`/posts/${row.id}`" class="gadget-hover flex items-baseline gap-1 py-2 text-sm focus-visible:outline-2 focus-visible:outline-primary">
                                <span class="min-w-0 flex-1 truncate">{{ row.title }}</span>
                                <span v-if="row.commentCount > 0" class="shrink-0 text-xs font-bold text-primary">
                                    <span class="sr-only">{{ t('home.commentCount', { n: row.commentCount }) }}</span><span aria-hidden="true">{{ row.commentCount }}</span>
                                </span>
                            </NuxtLink>
                        </FoldedRow>
                    </li>
                </ul>
                <p v-else-if="!card.lead" class="m-0 py-4 text-center text-xs text-muted-color">{{ t('home.boardEmpty') }}</p>
                <!-- 글이 없는 게시판(격자 모양) — 자리 줄이 꽉 찬 높이를 지키고 안내는 그 위 가운데에 겹친다(높이를 더하지 않는다, 사용자 2026-12-02) -->
                <p v-if="view.blank.has(card)" class="pointer-events-none absolute inset-0 m-0 flex items-center justify-center text-center text-xs text-muted-color">{{ t('home.boardEmpty') }}</p>

                <footer v-if="cfg.cardHead || card.board.investmentNotice" class="mt-auto flex items-center justify-between gap-2 text-xs text-muted-color" :class="cfg.dividers ? 'border-t border-surface pt-2.5' : 'pt-2'">
                    <span v-if="card.board.investmentNotice" class="min-w-0 text-color" data-testid="home-board-stock-note"><i class="pi pi-exclamation-triangle mr-1 text-[0.6875rem]" aria-hidden="true" />{{ t('home.boardStockNote') }}</span>
                    <span v-else />
                    <NuxtLink
                        v-if="cfg.cardHead"
                        :to="`/boards/${card.board.slug}`"
                        class="shrink-0 whitespace-nowrap rounded hover:text-color hover:underline focus-visible:outline-2 focus-visible:outline-primary"
                        :aria-label="t('home.boardGoLabel', { name: nameOf(card) })"
                    >
                        {{ t('home.boardGo') }} ›
                    </NuxtLink>
                </footer>
            </article>
        </div>
    </GadgetFrame>
</template>

<script setup lang="ts">
import type { BoardCard, Gadget } from '~/composables/gadget/api/useGadgetApi.types';
import type { PostFeedRow } from '~/composables/board/api/usePostApi.types';
import UtilBoard from '~/utils/util-board';
import UtilColor from '~/utils/util-color';
import UtilGadget from '~/utils/util-gadget';
import UtilGadgetGhost from '~/utils/util-gadget-ghost';

interface Props {
    gadget: Gadget;
}

const props = withDefaults(defineProps<Props>(), {});

const { t } = useI18n();
const look = useGadgetLook();
const { localizedName } = useLocalizedName();
const overrides = useBlockOverrides();

/** 모바일 목록형(템플릿 `mobile.listRows`, 한 열일 때만) — 글 줄마다 선 + 대표 글과 목록 사이 선(사용자 2026-11-19 「팁과강좌·사용기도 선」) */
const listRows = useGadgetListRows();
const cfg = computed(() => {
    const base = UtilGadget.boardCardsConfig(props.gadget.config);
    return listRows.value ? { ...base, dividers: true } : base;
});
const cards = computed(() => UtilGadget.boardCards(props.gadget.data));

/**
 * 꽉 찬 높이(사용자 2026-12-02) — 격자 모양(한 열 아님)이면 카드마다 대표 글 1 + 설정 `perBoard`(1~10, 기본 4) 줄이 다 찼을 때의 높이를 지킨다:
 * 모자란 줄은 마지막 줄(없으면 대표 글)을 본뜬 보이지 않는 자리 줄, 대표 글이 없으면 가짜 대표 글(사진 칸 크기 그대로, 그림은 받지 않는다).
 * 글이 없는 게시판은 안내를 그 위에 겹친다(`blank`). 카드가 하나도 없으면(게시판 수를 모른다) 자리 줄 없이 빈 상태 그대로
 */
const fillOn = useGadgetFillRows();
const view = computed(() => {
    const ghosts = new Set<PostFeedRow>();
    const blank = new Set<BoardCard>();
    if (!fillOn.value) return { cards: cards.value, ghosts, blank };
    const perBoard = UtilGadgetGhost.count(props.gadget.config, 'perBoard', { initial: 4, min: 1, max: 10 });
    const out = cards.value.map((card) => {
        const items = UtilGadgetGhost.fill(card.items, perBoard, true, (last, i) => UtilGadgetGhost.post(last ?? card.lead ?? undefined, i));
        items.ghosts.forEach((g) => ghosts.add(g));
        let lead = card.lead;
        if (!lead) {
            lead = UtilGadgetGhost.post(card.items[0], perBoard);
            ghosts.add(lead);
        }
        const next: BoardCard = { ...card, lead, items: items.rows };
        if (!card.lead && card.items.length === 0) blank.add(next);
        return next;
    });
    return { cards: out, ghosts, blank };
});

/** 열 수 — 가젯 칸(`@container`) 폭으로. 2열은 34rem, 3열은 54rem 이상 */
const colsClass = computed(() => (cfg.value.columns === 2 ? '@min-[34rem]:grid-cols-2' : '@min-[34rem]:grid-cols-2 @min-[54rem]:grid-cols-3'));

/** 가로로 미는 카드 줄 — 한 열(모바일)이고 템플릿이 골랐을 때만 */
const stacked = useGadgetStacked();
const mobile = useGadgetLookOptions().mobile;
const scroll = computed(() => stacked.value && mobile.boardCardsScroll);

/** 안쪽 카드 — 바깥이 평평한 카드형이면 카드 한 장 한 장이 테마 카드(머리 줄이 없어 네 쪽 여백을 같게 — `data-headless`, `main.css`), 외곽선을 켜면 테두리 상자, 그 밖은 선 없이 */
const innerCard = computed(() => {
    if (look === 'card' && props.gadget.style.cardLook === 'FLAT') return 'gadget-card';
    return cfg.value.outline ? 'rounded-lg border border-surface p-3' : '';
});
/** 카드가 상자(테마 카드·외곽선)인가 — 아니면 카드 사이를 여백으로 더 벌린다 */
const boxed = computed(() => innerCard.value !== '');

function nameOf(card: BoardCard): string {
    return localizedName(card.board.name, card.board.nameEn);
}

/** 고정 색 변수 — 로고 바탕(`--gx-bc`)과 그 위 글자색(`--gx-bc-on`) */
const fixedVars = computed(() => {
    const vars: Record<string, string> = UtilGadget.colorVar('--gx-bc', cfg.value.badge.color);
    const on = UtilColor.cssOnPair(cfg.value.badge.color);
    if (on) vars['--gx-bc-on'] = on;
    return vars;
});

function logoStyle(card: BoardCard): Record<string, string> | undefined {
    const mode = cfg.value.badge.mode;
    if (mode === 'FIXED') return { background: 'var(--gx-bc)', color: 'var(--gx-bc-on)' };
    if (mode === 'NEUTRAL') return undefined;
    const dot = UtilBoard.dotStyle(card.board.color);
    const on = UtilColor.cssOnPair(UtilBoard.boardColor(card.board.color));
    return dot && on ? { ...dot, color: on } : undefined;
}

function logoClass(index: number, card: BoardCard): string {
    const mode = cfg.value.badge.mode;
    if (mode === 'FIXED') return '';
    if (mode === 'NEUTRAL') return 'bg-surface-600 text-surface-0 dark:bg-surface-500';
    if (UtilBoard.boardColor(card.board.color)) return '';
    return `${UtilBoard.dotClass(UtilBoard.toneAt(index))} text-surface-0`;
}

function foldOf(row: PostFeedRow) {
    return overrides.blockedOf(row.author.memberId, row.blocked);
}
</script>
