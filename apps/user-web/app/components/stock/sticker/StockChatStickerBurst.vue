<template>
    <!--
        스티커 팡(아프리카형 — stock-chat-sticker-contract 「팡」, 시안 m/p-product-name-mixed ① · m-strip-avatar-name ① 로 확정).
        채팅 목록 위를 살짝 어둡게(남색 12%), 큰 스티커(모바일 170px · PC 카드 140px)가 아래에서 잔상 3개를 남기며 솟구치고, 노란 세로 줄이 오르며,
        그 아래 알약 「닉네임님 · 상품명」.
        수량 2 이상은 연속 팡(사용자 2026-12-15 「x10 은 연속으로 보여야지」) — 솟구친 뒤 수량만큼 큰 스티커가 통통 튀고, 「x2 → x3 …」 글자가 하나씩 오르며,
        튈 때마다 작은 스티커가 아래에서 날아오른다. 길이 = 2초(x1) · 2초(x3) · 3초(x5) · 4초(x10) — 기다리는 팡이 있어도 줄이지 않는다. 끝나면 `done`(부르는 쪽이 다음 것을 띄운다).
        채팅 목록 칸(PC 카드 · 모바일 전체 화면) 안에만 덮는다 — 다른 가젯을 가리지 않는다. 누르기는 막지 않는다(pointer-events: none).
        `prefers-reduced-motion` 이면 움직임 없이 「x10」 그대로 0.8초 보여 주고 사라진다. 화면 읽기는 채팅 목록의 기록 카드가 맡아 이 장식은 숨긴다.
    -->
    <div
        class="sticker-burst pointer-events-none absolute inset-0 z-20 overflow-hidden"
        :class="reduced ? 'sticker-burst--still' : ''"
        :style="{ '--burst-ms': `${total}ms` }"
        aria-hidden="true"
        data-testid="stock-chat-sticker-burst"
    >
        <div class="sticker-dim absolute inset-0 bg-[rgba(23,37,84,0.12)]" />
        <span v-for="(line, i) in LINES" :key="i" class="sticker-line absolute bottom-0 w-[2px] rounded-full" :style="{ left: `${line.x}%`, height: `${line.h}px`, animationDelay: `${line.d}ms` }" />
        <!-- 연속 팡 — 튈 때마다 아래에서 날아오르는 작은 스티커 -->
        <img
            v-for="s in sprites"
            :key="s.id"
            :src="item.imageUrl"
            alt=""
            class="sticker-sprite absolute bottom-0 size-14 object-contain md:size-12"
            :style="{ left: `${s.x}%`, '--sprite-r': `${s.r}deg`, '--sprite-dx': `${s.dx}px` }"
            data-testid="stock-chat-sticker-sprite"
        />
        <div class="absolute inset-0 flex flex-col items-center justify-center pb-[12%]">
            <div class="relative size-[170px] md:size-[140px]">
                <img v-for="g in GHOSTS" :key="g.n" :src="item.imageUrl" alt="" class="sticker-ghost absolute inset-0 size-full object-contain" :style="{ '--ghost-y': `${g.y}%`, '--ghost-o': String(g.o), animationDelay: `${g.d}ms` }" />
                <div ref="popEl" class="relative size-full">
                    <img :src="item.imageUrl" alt="" class="sticker-main relative size-full object-contain drop-shadow-[0_8px_18px_rgba(0,0,0,0.22)]" />
                </div>
                <span
                    v-if="item.qty >= 2 && count >= 2"
                    ref="qtyEl"
                    class="sticker-qty absolute -bottom-1 -right-4 rotate-[-8deg] text-[44px] font-black italic leading-none text-amber-300 tabular-nums [paint-order:stroke_fill] [-webkit-text-stroke:3px_#9a3412] md:text-[36px]"
                    data-testid="stock-chat-sticker-count"
                    >x{{ count }}</span
                >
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
/** 솟구침이 끝나는 때(ms) — 여기서부터 연속 팡을 센다 */
const RISE_MS = 750;
/** 수량별 전체 길이(ms) — 딱 떨어지는 초로(사용자 2026-12-16 「x3 은 3초, x5 는 4초, x10 은 6초」 → x10 은 5초로 「x10 는 5초로 하자」 → 2026-12-17 「각 하위 xN 0.5초씩 줄여」 x3 2.5초 · x5 3.5초 → 「더 줄이자」 x3 2초 · x5 3초 · x10 4초). 표에 없는 수량은 한 번에 0.45초씩 */
const COMBO_MS: Readonly<Record<number, number>> = { 3: 2000, 5: 3000, 10: 4000 };
const STEP_FALLBACK_MS = 450;
/** 마지막 팡 뒤 머무는 시간(ms, 사라짐 0.45초 포함) — 2초 안에 x3 이 세 번 튀도록 1.3 → 0.9초 */
const TAIL_MS = 900;

const label = computed(() => UtilStockChatSticker.label(props.item.name, props.item.qty));
/** 움직임 줄이기(운영체제 설정) — 처음 그릴 때 한 번 본다 */
const reduced = import.meta.client && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
/** 전체 길이(ms) — x1 2초 · x3 2초 · x5 3초 · x10 4초 */
const qty = props.item.qty;
const total = reduced
    ? UtilStockChatSticker.BURST_REDUCED_MS
    : qty < 2
      ? UtilStockChatSticker.BURST_MS
      : (COMBO_MS[qty] ?? Math.max(UtilStockChatSticker.BURST_MS, RISE_MS + (qty - 1) * STEP_FALLBACK_MS + TAIL_MS));
/** 연속 팡 한 번의 간격(ms) — 솟구침 뒤부터 마지막 머묾 앞까지를 수량만큼 고르게 나눈다(x3 0.175초 · x5 약 0.34초 · x10 약 0.26초) */
const STEP_MS = qty < 2 ? 0 : (total - RISE_MS - TAIL_MS) / (qty - 1);

/** 지금까지 튄 수 — 「x2 → x3 …」 */
const count = ref(reduced ? props.item.qty : 1);
const sprites = ref<{ id: number; x: number; r: number; dx: number }[]>([]);
const popEl = ref<HTMLElement | null>(null);
const qtyEl = ref<HTMLElement | null>(null);

const timers: ReturnType<typeof setTimeout>[] = [];
function later(ms: number, fn: () => void): void {
    timers.push(setTimeout(fn, ms));
}

/** 한 번 튐 — 큰 스티커 통통 · 수량 글자 톡 · 작은 스티커 하나 날아오름 */
function pop(n: number): void {
    count.value = n;
    popEl.value?.animate([{ transform: 'scale(1)' }, { transform: 'scale(1.14)' }, { transform: 'scale(1)' }], { duration: 200, easing: 'ease-out' });
    void nextTick(() => {
        qtyEl.value?.animate([{ transform: 'scale(0.4) rotate(-8deg)' }, { transform: 'scale(1.3) rotate(-8deg)' }, { transform: 'scale(1) rotate(-8deg)' }], { duration: 200, easing: 'ease-out' });
    });
    const id = n;
    sprites.value = [...sprites.value, { id, x: 8 + Math.random() * 78, r: Math.round(Math.random() * 40 - 20), dx: Math.round(Math.random() * 60 - 30) }];
    later(950, () => {
        sprites.value = sprites.value.filter((s) => s.id !== id);
    });
}

onMounted(() => {
    if (!reduced) for (let n = 2; n <= props.item.qty; n += 1) later(RISE_MS + (n - 2) * STEP_MS, () => pop(n));
    later(total, () => emit('done'));
});
onBeforeUnmount(() => timers.forEach(clearTimeout));
</script>

<style scoped>
/* 들어옴은 늘 같은 빠르기, 사라짐(0.4~0.45초)은 전체 길이(--burst-ms) 끝에 맞춘다 — 연속 팡만큼 머묾이 길어진다 */
.sticker-dim {
    opacity: 0;
    animation:
        sticker-fade-in 0.25s ease-out forwards,
        sticker-fade-out 0.4s ease-in calc(var(--burst-ms) - 400ms) forwards;
}
.sticker-main {
    opacity: 0;
    animation:
        sticker-rise 0.75s cubic-bezier(0.2, 0.9, 0.3, 1.2) forwards,
        sticker-leave 0.45s ease-in calc(var(--burst-ms) - 450ms) forwards;
}
.sticker-ghost {
    opacity: 0;
    animation: sticker-ghost 2.5s ease-out forwards;
}
.sticker-qty {
    animation: sticker-fade-out 0.4s ease-in calc(var(--burst-ms) - 400ms) forwards;
}
.sticker-pill {
    opacity: 0;
    animation:
        sticker-pill 0.3s ease-out 0.65s forwards,
        sticker-fade-out 0.4s ease-in calc(var(--burst-ms) - 400ms) forwards;
}
.sticker-line {
    opacity: 0;
    background: linear-gradient(to top, rgba(252, 211, 77, 0), rgba(252, 211, 77, 0.85) 45%, rgba(254, 240, 138, 0));
    animation: sticker-line 1.5s ease-out forwards;
}
.sticker-sprite {
    opacity: 0;
    animation: sticker-sprite 0.9s ease-out forwards;
}

@keyframes sticker-fade-in {
    to {
        opacity: 1;
    }
}
@keyframes sticker-fade-out {
    from {
        opacity: 1;
    }
    to {
        opacity: 0;
    }
}
@keyframes sticker-rise {
    0% {
        opacity: 0;
        transform: translateY(120%) scale(0.7);
    }
    73% {
        opacity: 1;
        transform: translateY(-6%) scale(1.06);
    }
    100% {
        opacity: 1;
        transform: translateY(0) scale(1);
    }
}
@keyframes sticker-leave {
    from {
        opacity: 1;
        transform: translateY(0) scale(1);
    }
    to {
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
@keyframes sticker-pill {
    from {
        opacity: 0;
        transform: translateY(6px);
    }
    to {
        opacity: 1;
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
@keyframes sticker-sprite {
    0% {
        opacity: 0;
        transform: translate(0, 30%) rotate(0deg) scale(0.6);
    }
    20% {
        opacity: 0.95;
    }
    100% {
        opacity: 0;
        transform: translate(var(--sprite-dx), -340%) rotate(var(--sprite-r)) scale(1);
    }
}

/* 움직임 줄이기 — 움직임 없이 그대로 보였다가(0.8초) 사라진다. 잔상 · 줄 · 작은 스티커는 그리지 않는다 */
.sticker-burst--still .sticker-dim,
.sticker-burst--still .sticker-main,
.sticker-burst--still .sticker-qty,
.sticker-burst--still .sticker-pill {
    opacity: 1;
    animation: none;
}
.sticker-burst--still .sticker-ghost,
.sticker-burst--still .sticker-line,
.sticker-burst--still .sticker-sprite {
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
    .sticker-line,
    .sticker-sprite {
        display: none;
    }
}
</style>
