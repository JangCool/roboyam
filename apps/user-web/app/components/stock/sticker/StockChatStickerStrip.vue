<template>
    <!--
        채팅 위 띠(슈퍼챗형 — stock-chat-sticker-contract 「위 띠」, 시안 m-strip-avatar-name · m/p-product-name-mixed 로 확정).
        채팅 머리 아래 한 줄(높이 31px): 지금 머무는 스티커 메시지를 새것부터 칩으로 — 칩 = 회원 아바타 18px + 상품명(+ x수량), 높이 22px · 글자 10.5px,
        바탕 = 가격 0 이면 보라 → 분홍(유료 땐 가격대 색), 아래 2px 남은 시간 막대, 방금 온 칩은 분홍 테두리. 넘치면 옆으로 밀어 본다(끝 흐림).
        오른쪽 끝 🏆 = 순위 창. 머무는 스티커가 없으면 띠 자체를 그리지 않는다(🏆 도). 칩을 누르면 기록 속 그 메시지로(`jump` — 부르는 카드가 옮겨 가 잠깐 빛낸다).
    -->
    <div v-if="chips.length" class="flex h-[31px] shrink-0 items-center gap-1 border-b border-hairline pl-[var(--gadget-card-pad-x)] pr-1.5" role="region" :aria-label="t('stock.chatSticker.stripLabel')" data-testid="stock-chat-sticker-strip">
        <ul class="m-0 flex min-w-0 flex-1 list-none items-center gap-1 overflow-x-auto px-0 py-[3px] [mask-image:linear-gradient(90deg,#000_calc(100%-20px),transparent)] [scrollbar-width:none] [&::-webkit-scrollbar]:hidden">
            <li v-for="c in chips" :key="c.messageId" class="shrink-0">
                <button
                    type="button"
                    class="relative inline-flex h-[22px] max-w-[11rem] cursor-pointer items-center gap-1 overflow-hidden rounded-full py-0 pl-[2px] pr-2 text-[10.5px] font-bold leading-none text-white focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                    :class="c.fresh ? 'ring-[1.5px] ring-pink-300 dark:ring-pink-400' : ''"
                    :style="{ background: UtilStockChatSticker.tone(c.sticker.points) }"
                    :aria-label="t('stock.chatSticker.chipJump', { name: c.nickname, sticker: labelOf(c) })"
                    :title="t('stock.chatSticker.chipJump', { name: c.nickname, sticker: labelOf(c) })"
                    data-testid="stock-chat-sticker-chip"
                    @click="emit('jump', c.messageId)"
                >
                    <img :src="avatarOf(c)" alt="" class="size-[18px] shrink-0 rounded-full bg-white object-cover" loading="lazy" decoding="async" />
                    <span class="chip-label truncate whitespace-nowrap">{{ labelOf(c) }}</span>
                    <!-- 남은 시간 막대(2px) — 넣을 때의 남은 비율에서 끝 시각까지 줄어든다 -->
                    <span class="absolute inset-x-0 bottom-0 h-[2px] bg-white/20" aria-hidden="true">
                        <span class="sticker-bar block h-full origin-left bg-white/85" :style="barStyle(c)" />
                    </span>
                </button>
            </li>
        </ul>
        <button
            type="button"
            class="grid size-[22px] shrink-0 cursor-pointer place-items-center rounded-md bg-amber-100 text-[12px] leading-none hover:bg-amber-200 focus-visible:outline-2 focus-visible:outline-primary dark:bg-amber-900/50 dark:hover:bg-amber-900"
            :aria-label="t('stock.chatSticker.rankOpen')"
            :title="t('stock.chatSticker.rankOpen')"
            data-testid="stock-chat-sticker-rank-open"
            @click="emit('rank')"
        >
            <span aria-hidden="true">🏆</span>
        </button>
    </div>
</template>

<script setup lang="ts">
import type { StockChatStickerChip } from '~/composables/stock/useStockChatStickers.types';
import UtilAvatar from '~/utils/util-avatar';
import UtilStockChatSticker from '~/utils/util-stock-chat-sticker';

interface Props {
    /** 머무는 스티커(새것부터) — 끝 시각이 지난 것은 부르는 쪽이 이미 뺐다 */
    chips: StockChatStickerChip[];
    /** 머무는 시간(초) — 막대의 기준 */
    pinSec: number;
}

const props = withDefaults(defineProps<Props>(), {});
const emit = defineEmits<{ jump: [id: string]; rank: [] }>();

const { t } = useI18n();

function labelOf(c: StockChatStickerChip): string {
    return UtilStockChatSticker.label(c.sticker.name, c.sticker.qty);
}

/** 칩 아바타 — 움직이는 아바타는 정지 그림(채팅 이름 줄과 같은 규칙) */
function avatarOf(c: StockChatStickerChip): string {
    return c.avatarStillUrl ?? c.avatarUrl ?? UtilAvatar.FALLBACK_URL;
}

/**
 * 막대 움직임 — 칩이 처음 그려질 때의 남은 비율 · 남은 시간을 칩마다 한 번 잡아 둔다(다른 칩이 들어와 다시 그려도 막대가 처음부터 다시 줄지 않게).
 */
const bars = new Map<string, Record<string, string>>();
function barStyle(c: StockChatStickerChip): Record<string, string> {
    let style = bars.get(c.messageId);
    if (!style) {
        const now = Date.now();
        const left = Math.max(0, Date.parse(c.sticker.pinnedUntil) - now);
        style = { '--sticker-from': String(UtilStockChatSticker.remaining(c.sticker.pinnedUntil, now, props.pinSec)), animationDuration: `${left}ms` };
        bars.set(c.messageId, style);
    }
    return style;
}
// 빠진 칩의 막대 값은 버린다
watch(
    () => props.chips.map((c) => c.messageId).join(','),
    () => {
        const live = new Set(props.chips.map((c) => c.messageId));
        for (const id of bars.keys()) if (!live.has(id)) bars.delete(id);
    },
);
</script>

<style scoped>
.sticker-bar {
    transform: scaleX(var(--sticker-from, 1));
    animation-name: sticker-bar;
    animation-timing-function: linear;
    animation-fill-mode: forwards;
}
@keyframes sticker-bar {
    from {
        transform: scaleX(var(--sticker-from, 1));
    }
    to {
        transform: scaleX(0);
    }
}
</style>
