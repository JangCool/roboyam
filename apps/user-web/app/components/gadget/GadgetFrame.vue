<template>
    <!--
        가젯의 공통 껍데기(community `GadgetFrame`) — 가젯 꾸미기(`style`)를 그린다: 머리 모양(막대·밑줄·색 채움·장식 없음·머리 숨김) · 아이콘 · 제목 크기·색 · 부제 · 「더보기」 ·
        모바일 접기 · 카드 모양(테마 카드·평평·테두리 강조·옅은 색 바탕) · 비었을 때(영역 유지 + 안내/빈 틀 — 자리 줄(`ghost`)로 꽉 찬 높이를 지키는 목록 가젯은 슬롯을 그리고 그 위에 안내를 겹친다). 내용은 기본 슬롯이다.
        모양 두 가지(`useGadgetLook` — 템플릿이 정한다):
          · 기본형 `classic` — 구역 이름 줄(아래 선) + 내용 + 아래 가운데 「더보기 ›」 줄. 평평하지 않은 가젯은 테두리 카드(`gadget-card`).
          · 카드형 `card` — 카드(`gadget-card`, 값은 테마 역할 변수) + 높이 48 머리(제목 · 오른쪽 「더보기 ›」).
        제목은 `h2`(페이지 `h1` 은 사이트 이름) — 머리를 숨긴 가젯은 영역 이름(`aria-label`)으로만 읽힌다. 색은 컴포넌트에 박지 않는다(고른 색은 `--gx-*` 변수).
        제목 아이콘(`GadgetTitleIcon`, 2026-11-10): 보이기·출처(PrimeIcons·Tabler·올린 파일)·색·바탕(옅은 네모)은 꾸미기 칸, 칸이 없으면 테마 기본(모든 테마 보이기, 아이로빗은 옅은 네모 — `UtilGadget.titleIcon`).
        클래스 `gadget-icon`(머리 아이콘)·`gadget-more`(「더보기」)·`gadget-head`(머리 줄)는 테마 CSS 가 모양을 바꾸는 고리다 — 데스크톱에는 기본 규칙이 없어 다른 테마에서는 아무것도 바뀌지 않는다(아이로빗: 옅은 주 색상 칩 · 작은 글자, `main.css`).
        한 열(모바일, 격자 `stack`)에서는 머리 「더보기 ›」의 터치 영역을 44px 로 넓힌다(`main.css` `[data-grid-mode='stack'] .gadget-head .gadget-more` — 모든 테마).
        머리 슬롯 `head`(post-tags-contract): 제목·부제 바로 뒤, 오른쪽 「더보기」 앞 — 새소식 태그 탭(PC)이 쓴다. `moreTo` 는 「더보기」 주소만 바꾼다(고른 태그의 게시판 목록).
        마우스 올림 효과: 설정 `hover`(기본 켬 — `UtilGadget.hoverOn`)면 뿌리에 `data-gadget-hover` 를 달고, 가젯 컴포넌트가 항목에 붙인 `gadget-hover`·`gadget-hover-box`·`gadget-hover-photo` 가 그때만 반응한다(`main.css`).
    -->
    <section
        ref="card"
        :class="rootClass"
        :style="rootStyle"
        :aria-labelledby="showHeader ? headingId : undefined"
        :aria-label="showHeader ? undefined : gadget.title || undefined"
        :data-gadget="gadget.type"
        :data-gadget-id="gadget.id"
        :data-look="look"
        :data-headless="showHeader ? undefined : ''"
        :data-gadget-hover="hoverOn ? '' : undefined"
        data-grid-fill
        data-testid="home-gadget"
    >
        <div v-if="showHeader" :class="['gadget-head', headerClass]" :style="headerStyle" data-testid="home-gadget-header">
            <i v-if="style.headerStyle === 'BAR'" class="gadget-bar block h-4 w-1 shrink-0 rounded-sm" aria-hidden="true" />
            <GadgetTitleIcon v-if="titleIcon" :icon="titleIcon" :style="iconColorStyle" />
            <h2 :id="headingId" class="m-0 min-w-0 truncate font-bold" :class="UtilGadget.titleSizeClass(style.titleSize, look)" :style="titleColorStyle" data-testid="home-gadget-title">{{ gadget.title }}</h2>
            <span v-if="style.subtitle" class="min-w-0 shrink truncate text-xs font-normal" :class="style.headerStyle === 'FILLED' ? 'opacity-80' : 'text-muted-color'">{{ style.subtitle }}</span>
            <!-- 가젯이 제목 바로 옆에 덧붙이는 것(새소식 태그 탭 — PC) — 넘치면 그 안에서 가로로 민다 -->
            <slot name="head" />
            <span class="flex-1" />
            <!-- 카드형은 「더보기」가 머리 오른쪽 -->
            <NuxtLink
                v-if="more && look === 'card'"
                :to="moreTarget"
                class="gadget-more shrink-0 whitespace-nowrap rounded text-[0.8125rem] font-normal hover:underline focus-visible:outline-2 focus-visible:outline-primary"
                :class="style.headerStyle === 'FILLED' ? '' : 'text-muted-color hover:text-color'"
                data-testid="home-gadget-more"
            >
                {{ moreLabel }} ›
            </NuxtLink>
            <button
                v-if="foldable"
                type="button"
                class="grid size-7 shrink-0 place-items-center rounded-full hover:bg-surface-100 focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800"
                :class="style.headerStyle === 'FILLED' ? '' : 'text-muted-color'"
                :aria-expanded="open"
                :aria-controls="bodyId"
                :aria-label="UtilGadgetMessages.foldLabel(t, gadget.title, open)"
                data-testid="home-gadget-fold"
                @click="open = !open"
            >
                <i class="pi pi-chevron-down text-xs transition-transform motion-reduce:transition-none" :class="open ? 'rotate-180' : ''" aria-hidden="true" />
            </button>
        </div>

        <!-- 내용 — 접어도 DOM 은 남긴다(안쪽 상태를 잃지 않게) -->
        <!-- 본문이 남는 높이를 받아 바닥 줄(`mt-auto`)·「더보기」 줄은 카드 아래에 붙는다 -->
        <!-- 카드 한 장(`boxed` — 모바일 뉴스형 카드 `ONE`): 머리는 카드 밖, 본문 전체를 카드 한 장(글 카드와 같은 면·테두리)에 — 목록은 그대로 -->
        <div v-show="bodyShown" :id="bodyId" class="@container flex min-w-0 flex-1 flex-col" :class="[ghostEmpty ? 'relative' : '', boxed ? 'gadget-news-card mt-1 px-3.5 py-1' : '']" data-grid-fill>
            <template v-if="showEmpty && !ghost">
                <!-- 칸이 크면 세로 가운데에 띄운다 — 띄움 여백은 `useGadgetInk` 가 걸고 격자 높이 재기는 세지 않는다 -->
                <!-- 아이콘을 글 위 한 줄로 — `.pi` 가 inline-block 이라 `block` 클래스로는 줄이 바뀌지 않아 세로 flex 로 쌓는다 -->
                <p v-if="style.empty.message" class="m-0 flex flex-col items-center px-1 py-8 text-center text-sm text-muted-color" :class="plain ? 'gadget-news-card mt-1' : ''" data-grid-float data-testid="home-gadget-empty">
                    <i :class="[emptyIcon, 'mb-2 text-xl']" aria-hidden="true" />{{ UtilGadgetMessages.emptyTitle(t, gadget) }}
                </p>
                <!-- 안내를 끈 경우 — 틀은 남기고 높이만 조금 가진 빈 칸 -->
                <div v-else class="min-h-20" aria-hidden="true" data-testid="home-gadget-empty-frame" />
            </template>
            <template v-else>
                <slot />
                <!-- 자리 줄(`ghost`)이 꽉 찬 높이를 지키는 가젯 — 빈 문구는 자리 줄 위 가운데에 겹친다(높이를 더하지 않는다 — 격자 재기·여백 맞추기는 절대 위치를 세지 않는다, 사용자 2026-12-02) -->
                <p v-if="ghostEmpty && style.empty.message" class="absolute inset-0 m-0 flex flex-col items-center justify-center px-1 text-center text-sm text-muted-color" data-testid="home-gadget-empty">
                    <i :class="[emptyIcon, 'mb-2 text-xl']" aria-hidden="true" />{{ UtilGadgetMessages.emptyTitle(t, gadget) }}
                </p>
            </template>
        </div>
        <!-- 자리 줄로 비운 가젯 — 아래 「더보기」 줄 자리도 지킨다(보이지 않는 같은 상자, 꽉 찬 높이) -->
        <span
            v-if="ghostEmpty && more && bodyShown && (look === 'classic' || !showHeader)"
            v-bind="UtilGadgetGhost.attrs(true)"
            :style="look === 'classic' ? classicMoreStyle : undefined"
            :class="look === 'classic' ? 'mt-1 block border-t border-surface py-2.5 text-center text-sm' : 'block pt-2 text-right text-[0.8125rem]'"
            >{{ moreLabel }}</span
        >

        <!-- 기본형의 「더보기」 줄 -->
        <NuxtLink
            v-if="more && look === 'classic' && bodyShown && !showEmpty"
            :to="moreTarget"
            :style="classicMoreStyle"
            class="mt-1 block border-t border-surface py-2.5 text-center text-sm text-muted-color hover:bg-surface-100 hover:text-color focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary dark:hover:bg-surface-800"
            data-testid="home-gadget-more"
        >
            {{ moreLabel }}<i class="pi pi-angle-right ml-0.5 align-middle text-xs" aria-hidden="true" />
        </NuxtLink>
        <!-- 머리 없는 카드 한 장(`wrapped` — 모바일 영상·짤) — 카드 아래쪽 선 + 가운데 「영상·짤 더보기 ›」(사용자 2026-12-11 「더보기 칸 아래 영역에」) -->
        <NuxtLink
            v-else-if="more && wrapped && bodyShown && !showEmpty"
            :to="moreTarget"
            class="gadget-more mt-2 block border-t border-surface py-2.5 text-center text-[0.8125rem] text-muted-color hover:text-color focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
            data-testid="home-gadget-more"
        >
            {{ gadget.title }} {{ moreLabel }} ›
        </NuxtLink>
        <!-- 카드형인데 머리를 숨긴 가젯 — 「더보기」를 내용 아래 오른쪽에 -->
        <NuxtLink
            v-else-if="more && look === 'card' && !showHeader && bodyShown && !showEmpty"
            :to="moreTarget"
            class="gadget-more block rounded pt-2 text-right text-[0.8125rem] text-muted-color hover:text-color focus-visible:outline-2 focus-visible:outline-primary"
            data-testid="home-gadget-more"
        >
            {{ moreLabel }} ›
        </NuxtLink>
    </section>
</template>

<script setup lang="ts">
import type { Gadget } from '~/composables/gadget/api/useGadgetApi.types';
import UtilAd from '~/utils/util-ad';
import UtilGadget from '~/utils/util-gadget';
import UtilGadgetGhost from '~/utils/util-gadget-ghost';
import UtilGadgetNewsCard from '~/utils/util-gadget-news-card';
import UtilGadgetMessages from '~/utils/util-gadget-messages';

interface Props {
    gadget: Gadget;
    /** 비었을 때 안내의 아이콘(PrimeIcons 클래스) */
    emptyIcon?: string;
    /** 서버의 `gadget.empty` 대신 화면이 판정한 「비었다」 — 주지 않으면(null) `gadget.empty` */
    empty?: boolean | null;
    /** 「더보기」 주소를 바꾼다(새소식 태그 탭 — 고른 태그의 게시판 목록) — 「더보기」가 있을 때만, null 이면 가젯 「더보기」 그대로 */
    moreTo?: string | null;
    /**
     * 내용(슬롯)이 보이지 않는 자리 줄로 꽉 찬 높이를 지킨다(`UtilGadgetGhost` — 격자 모양의 목록 가젯, 사용자 2026-12-02) — 비어도 슬롯을 그리고 빈 문구는 그 위 가운데에 겹친다.
     * 영역 유지가 꺼진 빈 가젯은 이전처럼 템플릿이 자리째 뺀다(`UtilGadget.hiddenWhenEmpty`)
     */
    ghost?: boolean;
    /** 카드 없이(배경·테두리·안 여백 없음) — 안의 글이 저마다 카드인 목록(최신글 뉴스형 카드, 시안 B안 2026-12-10). 빈 안내는 카드 한 장 안에 */
    plain?: boolean;
    /**
     * 머리 없는 카드 한 장(모바일 영상·짤 슬라이드 — 가젯 유형 카드형, 사용자 2026-12-11 시안 안 3): 뿌리가 글 카드와 같은 면·테두리(`gadget-news-card`)이고 머리 줄 없이 본문 + 아래 「○○ 더보기 ›」 줄.
     * 안의 가로로 미는 줄은 카드 안 여백(`--gadget-bleed`)만큼 카드 끝까지 나간다
     */
    wrapped?: boolean;
}

const props = withDefaults(defineProps<Props>(), { emptyIcon: 'pi pi-inbox', empty: null, moreTo: null, ghost: false, plain: false, wrapped: false });

defineSlots<{ default?(): unknown; head?(): unknown }>();

const { t } = useI18n();
const look = useGadgetLook();
const { wide } = useGadgetShared();

const uid = useId();
const headingId = `${uid}-title`;
const bodyId = `${uid}-body`;

const style = computed(() => props.gadget.style);
/** 항목 마우스 올림 효과(설정 `hover`, 기본 켬) */
const hoverOn = computed(() => UtilGadget.hoverOn(props.gadget.type, props.gadget.config));
/** 머리 줄 — 꾸미기에서 숨겼거나 머리 없는 카드 한 장(`wrapped` — 모바일 영상·짤, 「더보기」는 카드 아래 줄)이면 없다 */
const showHeader = computed(() => !props.wrapped && style.value.headerStyle !== 'HIDDEN');
/** 잠긴 가젯에는 「더보기」가 없다(서버도 비운다) */
const more = computed(() => (props.gadget.locked ? null : props.gadget.more));
const moreLabel = computed(() => more.value?.label ?? t('home.more'));
const moreTarget = computed(() => props.moreTo ?? more.value?.to ?? '');

/** 접을 수 있는가 — 모바일 폭에서만(데스크톱은 늘 펼침) */
const foldable = computed(() => !wide.value && UtilGadget.foldable(style.value));
const open = ref(props.gadget.style.mobileFold !== 'CLOSED');
watch(
    () => props.gadget.id,
    () => {
        open.value = props.gadget.style.mobileFold !== 'CLOSED';
    },
);
const bodyShown = computed(() => !foldable.value || open.value);

/** 비었는데 영역 유지 — 머리·틀은 그대로, 내용 자리에 안내 또는 빈 틀(영역 유지가 꺼져 있으면 템플릿이 이미 걸렀다) */
const showEmpty = computed(() => !props.gadget.locked && (props.empty ?? props.gadget.empty) && style.value.empty.keep);
/** 비었는데 자리 줄이 높이를 지킨다 — 빈 문구는 겹쳐 그린다 */
const ghostEmpty = computed(() => showEmpty.value && props.ghost);

/** 제목·아이콘 글자색 — 색을 골랐을 때만(채움 머리는 채움 위 글자색을 쓴다) */
const titleColorStyle = computed(() => (style.value.titleColor !== null && style.value.headerStyle !== 'FILLED' ? { color: 'var(--gx-c)' } : undefined));

/** 제목 아이콘 — 보이기·출처·바탕(칸이 없으면 테마 기본 — 보이기, 아이로빗은 옅은 네모) */
const { theme } = useTheme();
const titleIcon = computed(() => UtilGadget.titleIcon(style.value, theme.value));
/** 아이콘 색 — 고른 색(`--gx-ic`), 아니면 글자색 그대로(제목 색) */
const iconColorStyle = computed(() => (style.value.iconColor !== null ? { color: 'var(--gx-ic)' } : titleColorStyle.value));

const rootStyle = computed(() => {
    const vars: Record<string, string> = UtilGadget.frameVars(style.value);
    const accent = 'var(--gx-card-c, var(--p-primary-color))';
    if (style.value.cardLook === 'OUTLINE') {
        vars.borderColor = accent;
        vars.borderWidth = '2px';
    }
    if (style.value.cardLook === 'TINT') vars.backgroundColor = `color-mix(in srgb, ${accent} 8%, var(--gadget-card-bg))`;
    // 카드 아래 보이는 여백 좁게(`bottomSpace: TIGHT` — 글자 끝~카드 끝 12px). 여백은 `useGadgetInk` 가 맞추므로 padding 이 아니라 목표 값 변수로(home-news-contract)
    if (style.value.bottomSpace === 'TIGHT') vars['--gadget-ink-bottom'] = '12px';
    return vars;
});

/** 카드 — 평평한 가젯만 카드 없이. 세로 flex 라 운영자가 키운 높이의 남는 공간은 본문(`flex-1`)이 받는다 */
/** 카드 없는 가젯 — 꾸미기 「평평」, 또는 한 줄 광고의 띠 모양(BAND — 글 보기 한 줄 광고처럼, 카드·안 여백 없음) */
/**
 * 카드 한 장(모바일 뉴스형 카드 `cardStyle: ONE`, 한 열에서만 — 사용자 2026-12-10 「목록은 그대로, 카드 디자인만」): 틀은 카드 없이 본문 전체를 카드 한 장에.
 * 글 목록(`POST_LIST`)은 첫 글 카드를 섞어 스스로 그린다(`GadgetPostListCards`) — 여기서는 그 밖 가젯(핫딜 등)
 */
const stackedFrame = useGadgetStacked();
const boxed = computed(() => !props.wrapped && stackedFrame.value && props.gadget.type !== 'POST_LIST' && UtilGadgetNewsCard.mode(props.gadget.config) === 'ONE');
const bare = computed(() => props.plain || props.wrapped || boxed.value || style.value.cardLook === 'FLAT' || (props.gadget.type === 'AD_TEXT_LINE' && UtilAd.textLineLook(props.gadget.config) === 'BAND'));
const rootClass = computed(() => (props.wrapped ? 'gadget-news-card min-w-0 flex flex-col px-3.5 pt-2.5 pb-1 [--gadget-bleed:0.875rem]' : `${bare.value ? 'min-w-0' : 'gadget-card'} flex flex-col`));

const card = ref<HTMLElement | null>(null);
// 한 줄 광고 가젯은 맞추지 않는다 — 줄이 40px 높이라 위아래는 얇게(`main.css` `[data-gadget='AD_TEXT_LINE']`, 2026-11-06 사용자)
useGadgetInk(
    card,
    () => !bare.value && props.gadget.type !== 'AD_TEXT_LINE',
    () => style.value.bottomSpace,
);

/** 기본형 「더보기」 줄은 카드 좌우 끝까지 — 아래 바깥 여백은 `useGadgetInk` 가 건다 */
const classicMoreStyle = computed(() =>
    bare.value
        ? undefined
        : {
              marginLeft: 'calc(-1 * var(--gadget-card-pad-x))',
              marginRight: 'calc(-1 * var(--gadget-card-pad-x))',
              borderBottomLeftRadius: 'var(--gadget-card-radius)',
              borderBottomRightRadius: 'var(--gadget-card-radius)',
          },
);

const headerClass = computed(() => {
    const h = style.value.headerStyle;
    const base = 'flex min-w-0 items-center gap-1.5';
    if (look === 'card') {
        if (h === 'FILLED') return `${base} my-1.5 h-10 rounded-lg px-3`;
        return `${base} h-11 md:h-12 ${h === 'UNDERLINE' ? 'border-b-2' : ''}`;
    }
    if (h === 'FILLED') return `${base} mb-1 rounded-md px-3 py-1.5`;
    if (h === 'UNDERLINE') return `${base} border-b-2 pb-2`;
    // 카드 모양(뉴스형 카드·한 장 상자) 가젯은 머리 아래 선을 긋지 않는다 — 아래 카드가 따로 상자라 선이 겹쳐 보인다(사용자 2026-12-11 「아래 선 빼」)
    if (props.plain || props.wrapped || boxed.value) return `${base} pb-2`;
    return `${base} border-b border-surface pb-2`;
});

const headerStyle = computed(() => {
    const h = style.value.headerStyle;
    if (h === 'UNDERLINE') return { borderBottomColor: 'var(--gx-c, var(--p-primary-color))' };
    if (h === 'FILLED') return { background: 'var(--gx-c, var(--p-primary-color))', color: 'var(--gx-on, var(--p-primary-contrast-color))' };
    return undefined;
});
</script>
