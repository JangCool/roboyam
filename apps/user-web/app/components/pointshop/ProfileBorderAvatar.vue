<template>
    <!--
        프로필 동그라미 — 아바타 그림(`src`, 없으면 이니셜) + (있으면) 프로필 테두리. 공개 프로필 머리(큰 것)·글 보기 머리의 작성자(작은 것)·포인트 상점 미리보기·내 아이템·프로필 설정이 같이 쓴다.
        테두리 = 그라데이션 고리(`UtilPointShop.BORDERS` 의 값) 안쪽에 바탕색 틈 하나를 두고 동그라미를 앉힌다 — 두 테마에서 고리가 동그라미와 붙어 보이지 않게.
        테두리가 있어도 없어도 바깥 크기는 같다(줄 높이가 바뀌지 않는다). 모르는 테두리 키는 테두리 없이 그린다.
        아바타는 **`<img>` 로만**(`v-html`·인라인 SVG 금지), 틀 안에서 `object-contain`(284종이 가로로 조금 넓다). 못 불러오면 `basic-default`, 그것도 못 불러오면 이니셜.
        움직이는 아바타(`stillSrc` 가 있다)는 `<picture>` 로 그려 움직임 줄이기(`prefers-reduced-motion: reduce`)면 브라우저가 정지 그림을 고른다(스크립트 없이 — 설정을 바꾸면 바로 따른다).
    -->
    <span class="relative inline-grid shrink-0 place-items-center rounded-full" :class="SIZE[size].box" :style="ringStyle" :data-border="border ? borderStyle : undefined" :aria-hidden="alt ? undefined : 'true'">
        <span class="grid size-full place-items-center rounded-full" :class="border ? [SIZE[size].gap, GAP_BG[surface]] : ''">
            <!-- 전설이 된 개척자(탈퇴 — pioneer-history-contract 규칙 6): 아바타 자리에 유령. 무겁지 않게 옅은 바탕 + 선 유령 -->
            <span v-if="ghost" class="grid size-full place-items-center rounded-full bg-slate-100 text-slate-500 dark:bg-slate-800 dark:text-slate-300" data-pioneer-ghost-avatar>
                <TablerIcon name="ghost-2" class="size-[68%]" />
            </span>
            <picture v-else-if="shown" class="contents">
                <source v-if="still" media="(prefers-reduced-motion: reduce)" :srcset="still" />
                <img
                    :src="shown"
                    :alt="alt"
                    class="size-full rounded-full bg-surface-100 object-contain dark:bg-surface-800"
                    :loading="lazy ? 'lazy' : undefined"
                    decoding="async"
                    @error="onError"
                />
            </picture>
            <span v-else class="grid size-full place-items-center rounded-full bg-surface-100 font-bold text-muted-color dark:bg-surface-800" :class="SIZE[size].text">{{ initial }}</span>
        </span>
        <!-- AI 회원 표시(ai-members-contract) — 동그라미 위쪽 가운데 「AI」 꼬리표. 옆의 AI 배지가 이름을 읽어 주므로 장식(aria-hidden). 바탕색 테두리로 그림·고리와 떨어져 보이게 -->
        <span
            v-if="ai"
            class="pointer-events-none absolute top-0 left-1/2 inline-flex -translate-x-1/2 -translate-y-[45%] items-center justify-center rounded-full bg-violet-600 font-bold leading-none text-white dark:bg-violet-500"
            :class="[SIZE[size].ai, AI_RING[surface]]"
            aria-hidden="true"
            data-ai-avatar-mark
            >{{ t('aiMember.avatarMark') }}</span
        >
        <!-- 1번 개척자 표시(pioneer-history-contract 규칙 11) — AI 표시와 같은 자리(위쪽 가운데)에 초록 알약 + 새싹. 옆의 깃발 툴팁이 읽어 주므로 장식 -->
        <span
            v-else-if="seedling && !ghost"
            class="pointer-events-none absolute top-0 left-1/2 inline-flex -translate-x-1/2 -translate-y-[45%] items-center justify-center rounded-full bg-[#059669] leading-none text-white"
            :class="[SEED[size], AI_RING[surface]]"
            aria-hidden="true"
            data-pioneer-avatar-mark
            ><TablerIcon name="seedling" class="size-[1em]"
        /></span>
    </span>
</template>

<script setup lang="ts">
import UtilAvatar from '~/utils/util-avatar';
import UtilPointShop from '~/utils/util-point-shop';

/** 크기 — `3xs` 주식 채팅 이름 줄(18px, 사용자 2026-12-12 「아바타 약간 더 작게」) · `2xs` 게시판 목록 작성자(닉네임 왼쪽 — 목록 줄 높이를 거의 바꾸지 않는 20px) · `xs` 글 보기 머리 작성자 · `sm` 상점 카드·격자 · `md` 내 정보·내 아이템 · `lg` 공개 프로필 머리 · `xl` 상점 아바타 미리보기 */
type AvatarSize = '3xs' | '2xs' | 'xs' | 'sm' | 'md' | 'lg' | 'xl';
/** 동그라미가 놓인 바탕 — 틈 색을 그 바탕에 맞춘다(`page` 화면 바탕 · `card` 카드 안) */
type AvatarSurface = 'page' | 'card';

interface Props {
    /** 닉네임 첫 글자 — 그림이 없을 때(비회원) */
    initial?: string;
    /** 아바타 그림 주소 — 없으면 이니셜 */
    src?: string | null;
    /** 움직이는 아바타의 정지 그림 — 움직임 줄이기면 이것을 그린다(정지 아바타는 null) */
    stillSrc?: string | null;
    /** 대체 글 — 비면 장식(옆에 이름이 있다) */
    alt?: string;
    /** 테두리 팔레트 키 — 없으면 테두리 없음 */
    borderStyle?: string | null;
    size?: AvatarSize;
    surface?: AvatarSurface;
    /** 화면 밖이면 나중에 받는다(격자) */
    lazy?: boolean;
    /** AI 회원 — 위쪽 가운데에 「AI」 꼬리표 */
    ai?: boolean;
    /** 1번 개척자 — 위쪽 가운데에 새싹 알약(AI 표시와 같은 자리, pioneer-history-contract 규칙 11) */
    seedling?: boolean;
    /** 전설이 된 개척자(탈퇴) — 그림 대신 유령 */
    ghost?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
    initial: '',
    src: null,
    stillSrc: null,
    alt: '',
    borderStyle: null,
    size: 'lg',
    surface: 'page',
    lazy: false,
    ai: false,
    seedling: false,
    ghost: false,
});

const { t } = useI18n();

/** 크기별 상자·고리 두께(바깥 여백)·틈·글자 */
const SIZE: Record<AvatarSize, { box: string; ring: string; gap: string; text: string; ai: string }> = {
    '3xs': { box: 'size-[1.125rem]', ring: '1.5px', gap: 'p-px', text: 'text-[0.5rem]', ai: 'px-[2px] py-px text-[0.3125rem] ring-1' },
    '2xs': { box: 'size-5', ring: '1.5px', gap: 'p-px', text: 'text-[0.5625rem]', ai: 'px-[2px] py-px text-[0.375rem] ring-1' },
    xs: { box: 'size-6', ring: '2px', gap: 'p-px', text: 'text-[0.625rem]', ai: 'px-[3px] py-px text-[0.4375rem] ring-1' },
    sm: { box: 'size-10', ring: '2px', gap: 'p-0.5', text: 'text-sm', ai: 'px-1 py-0.5 text-[0.5rem] ring-2' },
    md: { box: 'size-12', ring: '3px', gap: 'p-0.5', text: 'text-lg', ai: 'px-1 py-0.5 text-[0.5625rem] ring-2' },
    lg: { box: 'size-[4.5rem]', ring: '4px', gap: 'p-[3px]', text: 'text-2xl', ai: 'px-1.5 py-0.5 text-[0.6875rem] ring-2' },
    xl: { box: 'size-28', ring: '5px', gap: 'p-1', text: 'text-4xl', ai: 'px-2 py-1 text-xs ring-2' },
};

/** 새싹 알약 — 안쪽 여백·아이콘 크기(글자 크기 = 아이콘 크기). AI 꼬리표와 같은 높이쯤 */
const SEED: Record<AvatarSize, string> = {
    '3xs': 'px-[2px] py-px text-[0.4375rem] ring-1',
    '2xs': 'px-[2px] py-px text-[0.5rem] ring-1',
    xs: 'px-[3px] py-px text-[0.5625rem] ring-1',
    sm: 'px-1 py-0.5 text-[0.6875rem] ring-2',
    md: 'px-1 py-0.5 text-xs ring-2',
    lg: 'px-1.5 py-0.5 text-sm ring-2',
    xl: 'px-2 py-1 text-base ring-2',
};

/** AI 꼬리표 테두리 — 놓인 바탕색(틈 색과 같다) */
const AI_RING: Record<AvatarSurface, string> = {
    page: 'ring-surface-50 dark:ring-surface-950',
    card: 'ring-surface-0 dark:ring-surface-900',
};

const GAP_BG: Record<AvatarSurface, string> = {
    page: 'bg-surface-50 dark:bg-surface-950',
    card: 'bg-surface-0 dark:bg-surface-900',
};

const border = computed(() => UtilPointShop.border(props.borderStyle));
/** 고리 — 바깥 상자의 바탕을 그라데이션으로 칠하고 안쪽 여백만큼 보이게 한다 */
const ringStyle = computed(() => (border.value ? { background: border.value.gradient, padding: SIZE[props.size].ring } : undefined));

/** 그림을 못 불러왔다 — 주소가 바뀌면 처음부터 */
const failed = ref(false);
const fallbackFailed = ref(false);
watch(
    () => props.src,
    () => {
        failed.value = false;
        fallbackFailed.value = false;
    },
);

/** 지금 그릴 주소 — 받은 주소 > 기본 아바타 > 없음(이니셜). 그림 주소가 없으면(비회원) 이니셜 */
const shown = computed<string | null>(() => {
    if (!props.src) return null;
    if (props.src !== UtilAvatar.FALLBACK_URL && !failed.value) return props.src;
    return fallbackFailed.value ? null : UtilAvatar.FALLBACK_URL;
});

/** 정지 그림 — 받은 그림을 그릴 때만(대체 이미지로 바뀌었으면 없다) */
const still = computed<string | null>(() => (props.stillSrc && shown.value === props.src ? props.stillSrc : null));

function onError() {
    if (shown.value === UtilAvatar.FALLBACK_URL) fallbackFailed.value = true;
    else failed.value = true;
}
</script>
