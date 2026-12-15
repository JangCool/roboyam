<template>
    <!--
        스티커 팡(아프리카형 — stock-chat-sticker-contract 「팡」, 시안 m/p-product-name-mixed ① · m-strip-avatar-name ① 로 확정).
        채팅 목록 위를 살짝 어둡게(남색 12%), 큰 스티커(모바일 170px · PC 카드 140px)가 아래에서 잔상 3개를 남기며 솟구치고, 노란 세로 줄이 오르며,
        수량 2 이상이면 「x3」 큰 글자, 그 아래 알약 「닉네임님 · 상품명」. 약 2.5초 뒤 `done`(부르는 쪽이 다음 것을 띄운다).
        채팅 목록 칸(PC 카드 · 모바일 전체 화면) 안에만 덮는다 — 다른 가젯을 가리지 않는다. 누르기는 막지 않는다(pointer-events: none).
        `prefers-reduced-motion` 이면 움직임 없이 0.8초 보여 주고 사라진다. 화면 읽기는 채팅 목록의 기록 카드가 맡아 이 장식은 숨긴다.
    -->
    <div class="sticker-burst pointer-events-none absolute inset-0 z-20 overflow-hidden" :class="reduced ? 'sticker-burst--still' : ''" aria-hidden="true" data-testid="stock-chat-sticker-burst">
        <div class="sticker-dim absolute inset-0 bg-[rgba(23,37,84,0.12)]" />
        <span v-for="(line, i) in LINES" :key="i" class="sticker-line absolute bottom-0 w-[2px] rounded-full" :style="{ left: `${line.x}%`, height: `${line.h}px`, animationDelay: `${line.d}ms` }" />
        <div class="absolute inset-0 flex flex-col items-center justify-center pb-[12%]">
            <div class="relative size-[170px] md:size-[140px]">
                <img v-for="g in GHOSTS" :key="g.n" :src="item.imageUrl" alt="" class="sticker-ghost absolute inset-0 size-full object-contain" :style="{ '--ghost-y': `${g.y}%`, '--ghost-o': String(g.o), animationDelay: `${g.d}ms` }" />
                <img :src="item.imageUrl" alt="" class="sticker-main relative size-full object-contain drop-shadow-[0_8px_18px_rgba(0,0,0,0.22)]" />
                <span v-if="item.qty >= 2" class="sticker-qty absolute -bottom-1 -right-4 text-[44px] font-black italic leading-none text-amber-300 [paint-order:stroke_fill] [-webkit-text-stroke:3px_#9a3412] md:text-[36px]">x{{ item.qty }}</span>
            </div>
            <p class="sticker-pill m-0 mt-2 inline-flex max-w-[90%] items-center whitespace-nowrap rounded-full bg-[rgba(17,24,39,0.82)] px-3 py-1 text-xs font-bold leading-none text-white shadow-md">
                <span class="chip-label truncate"><b class="text-amber-300">{{ item.nickname }}</b>{{ t('stock.chatSticker.burstBy', { sticker: label }) }}</span>
            </p>
        </div>
    </div>
</template>

<script setup lang="ts">
import type { StockChatStickerBurstItem } from '~/composables/stock/useStockChatStickers.types';
import UtilStockChatSticker from '~/utils/util-stock-chat-sticker';

interface Props {
    /** 지금 터뜨릴 스티커 — 바뀌면 부르는 쪽이 `key` 로 새로 그린다 */
    item: StockChatStickerBurstItem;
}

const props = withDefaults(defineProps<Props>(), {});
const emit = defineEmits<{ done: [] }>();

const { t } = useI18n();

/** 잔상 3개 — 큰 스티커 아래로 늘어서 점점 옅게 */
const GHOSTS = [
    { n: 1, y: 30, o: 0.45, d: 60 },
    { n: 2, y: 60, o: 0.28, d: 120 },
    { n: 3, y: 90, o: 0.14, d: 180 },
] as const;
/** 노란 세로 줄 — 자리(%) · 길이(px) · 늦춤(ms) */
const LINES = [
    { x: 8, h: 70, d: 0 },
    { x: 17, h: 46, d: 260 },
    { x: 26, h: 90, d: 120 },
    { x: 37, h: 54, d: 420 },
    { x: 63, h: 64, d: 200 },
    { x: 72, h: 96, d: 60 },
    { x: 81, h: 50, d: 340 },
    { x: 91, h: 78, d: 160 },
] as const;

const label = computed(() => UtilStockChatSticker.label(props.item.name, props.item.qty));
/** 움직임 줄이기(운영체제 설정) — 처음 그릴 때 한 번 본다 */
const reduced = import.meta.client && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

let timer: ReturnType<typeof setTimeout> | undefined;
onMounted(() => {
    timer = setTimeout(() => emit('done'), reduced ? UtilStockChatSticker.BURST_REDUCED_MS : UtilStockChatSticker.BURST_MS);
});
onBeforeUnmount(() => clearTimeout(timer));
</script>

<style scoped>
/* 전체 2.5초(`UtilStockChatSticker.BURST_MS`) — 솟구침 0~0.75초 · 머묾 · 마지막 0.45초에 사라짐 */
.sticker-dim {
    animation: sticker-dim 2.5s ease-out forwards;
}
.sticker-main {
    animation: sticker-rise 2.5s cubic-bezier(0.2, 0.9, 0.3, 1.2) forwards;
}
.sticker-ghost {
    opacity: 0;
    animation: sticker-ghost 2.5s ease-out forwards;
}
.sticker-qty {
    opacity: 0;
    animation: sticker-qty 2.5s ease-out forwards;
}
.sticker-pill {
    opacity: 0;
    animation: sticker-pill 2.5s ease-out forwards;
}
.sticker-line {
    opacity: 0;
    background: linear-gradient(to top, rgba(252, 211, 77, 0), rgba(252, 211, 77, 0.85) 45%, rgba(254, 240, 138, 0));
    animation: sticker-line 1.5s ease-out forwards;
}

@keyframes sticker-dim {
    0% {
        opacity: 0;
    }
    10%,
    84% {
        opacity: 1;
    }
    100% {
        opacity: 0;
    }
}
@keyframes sticker-rise {
    0% {
        opacity: 0;
        transform: translateY(120%) scale(0.7);
    }
    22% {
        opacity: 1;
        transform: translateY(-6%) scale(1.06);
    }
    30%,
    82% {
        opacity: 1;
        transform: translateY(0) scale(1);
    }
    100% {
        opacity: 0;
        transform: translateY(-12%) scale(0.96);
    }
}
@keyframes sticker-ghost {
    0% {
        opacity: 0;
        transform: translateY(calc(120% + var(--ghost-y)));
    }
    16% {
        opacity: var(--ghost-o);
    }
    30% {
        opacity: var(--ghost-o);
        transform: translateY(var(--ghost-y));
    }
    56%,
    100% {
        opacity: 0;
        transform: translateY(var(--ghost-y));
    }
}
@keyframes sticker-qty {
    0%,
    24% {
        opacity: 0;
        transform: scale(0.2) rotate(-8deg);
    }
    32% {
        opacity: 1;
        transform: scale(1.25) rotate(-8deg);
    }
    40%,
    82% {
        opacity: 1;
        transform: scale(1) rotate(-8deg);
    }
    100% {
        opacity: 0;
        transform: scale(1) rotate(-8deg);
    }
}
@keyframes sticker-pill {
    0%,
    26% {
        opacity: 0;
        transform: translateY(6px);
    }
    36%,
    84% {
        opacity: 1;
        transform: translateY(0);
    }
    100% {
        opacity: 0;
        transform: translateY(0);
    }
}
@keyframes sticker-line {
    0% {
        opacity: 0;
        transform: translateY(40%);
    }
    20% {
        opacity: 1;
    }
    100% {
        opacity: 0;
        transform: translateY(-260%);
    }
}

/* 움직임 줄이기 — 움직임 없이 그대로 보였다가(0.8초) 사라진다. 잔상 · 줄은 그리지 않는다 */
.sticker-burst--still .sticker-dim,
.sticker-burst--still .sticker-main,
.sticker-burst--still .sticker-qty,
.sticker-burst--still .sticker-pill {
    opacity: 1;
    animation: none;
}
.sticker-burst--still .sticker-qty {
    transform: rotate(-8deg);
}
.sticker-burst--still .sticker-ghost,
.sticker-burst--still .sticker-line {
    display: none;
}
@media (prefers-reduced-motion: reduce) {
    .sticker-dim,
    .sticker-main,
    .sticker-qty,
    .sticker-pill {
        opacity: 1;
        animation: none;
    }
    .sticker-ghost,
    .sticker-line {
        display: none;
    }
}
</style>
