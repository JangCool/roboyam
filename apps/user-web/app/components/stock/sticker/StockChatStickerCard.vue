<template>
    <!--
        채팅 기록의 스티커 메시지 카드(stock-chat-sticker-contract 「기록 카드」 — 시안 m-card-icon-size 가운데 「스티커 44px」로 확정).
        같은 분 말풍선 묶음과 따로 한 장: 머리 띠(보라 → 분홍, 유료 땐 가격대 색) = 아바타 22px · 닉네임 · 「· 상품명 x3」 · 오른쪽 「무료」 / 「1,000P」,
        몸 = 스티커 44px + 한 마디(없으면 생략) + 시:분. 누르면 팡 다시 보기(`replay` — 사용자 2026-12-15 「지나치면 못 봐서 아쉽다」). 메뉴(⋯ · 길게 누르기)와 가린 줄은 부르는 채팅 카드가 보통 메시지와 같게 맡는다.
    -->
    <article
        role="button"
        tabindex="0"
        :title="t('stock.chatSticker.replay')"
        class="cursor-pointer overflow-hidden rounded-[10px] transition-transform active:scale-[0.98] focus-visible:outline-2 focus-visible:outline-primary border border-[#f1d5f6] bg-[linear-gradient(100deg,#faf5ff,#fdf2f8)] dark:border-[#4a2b57] dark:bg-[linear-gradient(100deg,#221a33,#2b1a2d)]" :aria-label="t('stock.chatSticker.cardLabel', { name, sticker: label })" data-testid="stock-chat-sticker-card"
        @click="emit('replay')"
        @keydown.enter.prevent="emit('replay')"
        @keydown.space.prevent="emit('replay')"
    >
        <div class="flex h-[30px] min-w-0 items-center gap-1.5 px-2 text-white" :style="{ background: tone }">
            <img v-if="avatar" :src="avatar" alt="" class="size-[22px] shrink-0 rounded-full bg-white object-cover" loading="lazy" decoding="async" />
            <span v-else class="size-[22px] shrink-0 rounded-full bg-white/40" aria-hidden="true" />
            <span class="min-w-0 max-w-[45%] shrink-0 truncate text-[11.5px] font-extrabold">{{ name }}</span>
            <span class="min-w-0 truncate text-[11.5px] font-bold">· {{ label }}</span>
            <span class="ml-auto inline-flex h-4 shrink-0 items-center rounded-[4px] bg-white/25 px-1.5 text-[10px] font-bold leading-none" data-testid="stock-chat-sticker-price"><span class="chip-label">{{ price }}</span></span>
        </div>
        <div class="flex min-w-0 items-center gap-2 px-2 py-1.5">
            <img :src="sticker.imageUrl" alt="" class="size-11 shrink-0 object-contain" loading="lazy" decoding="async" data-testid="stock-chat-sticker-image" />
            <div class="min-w-0 flex-1">
                <p v-if="note" class="m-0 text-[calc(0.8125rem*var(--chat-fs,1))] leading-[1.45] text-color [overflow-wrap:anywhere]"><EmoticonText :text="note" /></p>
                <time :datetime="createdAt" :title="time.full(createdAt)" class="block text-[10px] leading-4 tabular-nums text-[#94a3b8] dark:text-surface-400">{{ time.clock(createdAt) }}</time>
            </div>
        </div>
    </article>
</template>

<script setup lang="ts">
import type { StockChatSticker } from '~/composables/stock/api/useStockChatStickerApi.types';
import UtilStockChatSticker from '~/utils/util-stock-chat-sticker';

interface Props {
    /** 보낸 사람 이름(닉네임) */
    name: string;
    /** 보낸 사람 아바타 — 없으면 회색 동그라미 */
    avatar?: string | null;
    sticker: StockChatSticker;
    /** 함께 보낸 한 마디(비속어 가림까지 한 글자) — 없으면 빈 글자 */
    note?: string;
    createdAt: string;
}

const props = withDefaults(defineProps<Props>(), { avatar: null, note: '' });
const emit = defineEmits<{ replay: [] }>();

const { t } = useI18n();
const time = useDisplayTime();

const label = computed(() => UtilStockChatSticker.label(props.sticker.name, props.sticker.qty));
const price = computed(() => UtilStockChatSticker.price(t, props.sticker.points));
const tone = computed(() => UtilStockChatSticker.tone(props.sticker.points));
</script>
