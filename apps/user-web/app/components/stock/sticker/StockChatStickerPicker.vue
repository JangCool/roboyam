<template>
    <!--
        스티커 고르기 창(stock-chat-sticker-contract 「보내기」, 시안 m-flow ①) — 입력 도구 줄 🎁 단추(회원만)를 누르면 입력 상자 위에 뜬다(자리는 부르는 카드가 잡는다).
        「스티커 보내기」 + 「지금은 무료」 칩 · ✕ → 4열 상품 격자(그림 44px · 상품명 · 가격 0 이면 「무료」, 아니면 「1,000P」) → 수량(1 · 3 · 5 · 10)
        → 함께 보낼 한 마디(선택 · 30자) + 「보내기」 → 안내 「보내면 … 팡 터져요 · {N}초에 한 번」. 막힌 까닭(간격 · 제한 · 금칙어 등)은 안내 위에 빨간 한 줄.
        Esc · ✕ · 창 밖 누르기로 닫는다. 보내기는 부르는 쪽(`send`)이 서버에 보내고, 성공하면 창을 닫는다.
    -->
    <form ref="rootEl" class="rounded-[14px] border border-hairline bg-surface-0 px-2.5 pb-3 pt-2.5 shadow-[0_10px_30px_rgba(0,0,0,0.14)] dark:bg-surface-900" role="dialog" :aria-labelledby="titleId" data-testid="stock-chat-sticker-picker" novalidate @submit.prevent="submit" @keydown.esc.stop.prevent="emit('close')">
        <div class="mb-2 flex items-center gap-1.5">
            <h3 :id="titleId" class="m-0 text-[13px] font-bold">{{ t('stock.chatSticker.title') }}</h3>
            <span v-if="allFree" class="inline-flex items-center rounded px-1.5 py-[3px] text-[10px] font-bold leading-none text-green-700 bg-green-100 dark:bg-green-950 dark:text-green-300"><span class="chip-label">{{ t('stock.chatSticker.nowFree') }}</span></span>
            <button
                type="button"
                class="ml-auto grid size-7 shrink-0 cursor-pointer place-items-center rounded-md text-muted-color hover:bg-surface-100 hover:text-color focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800"
                :aria-label="t('common.close')"
                :title="t('common.close')"
                data-testid="stock-chat-sticker-close"
                @click="emit('close')"
            >
                <i class="pi pi-times text-xs" aria-hidden="true" />
            </button>
        </div>

        <div class="grid max-h-[13.75rem] grid-cols-4 gap-1.5 overflow-y-auto overscroll-contain" role="group" :aria-label="t('stock.chatSticker.items')">
            <button
                v-for="item in items"
                :key="item.id"
                type="button"
                class="flex min-w-0 cursor-pointer flex-col items-center gap-0.5 rounded-[10px] border px-0.5 pb-[5px] pt-1.5 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                :class="item.id === pickedId ? 'border-amber-500 bg-amber-50 shadow-[0_0_0_2px_rgba(245,158,11,0.25)] dark:bg-amber-950/40' : 'border-transparent bg-surface-50 hover:bg-surface-100 dark:bg-surface-800 dark:hover:bg-surface-700'"
                :aria-pressed="item.id === pickedId"
                :data-testid="`stock-chat-sticker-item-${item.id}`"
                @click="pickedId = item.id"
            >
                <img :src="item.imageUrl" alt="" class="size-11 shrink-0 object-contain" loading="lazy" decoding="async" />
                <span class="w-full truncate text-center text-[11px] font-semibold text-color">{{ item.name }}</span>
                <span class="text-[10px] font-bold leading-4" :class="item.pricePoints > 0 ? 'text-amber-700 dark:text-amber-300' : 'text-green-700 dark:text-green-400'">{{ UtilStockChatSticker.price(t, item.pricePoints) }}</span>
            </button>
        </div>

        <div class="mt-2 flex items-center gap-2">
            <span :id="`${titleId}-qty`" class="shrink-0 text-[11px] font-semibold text-muted-color">{{ t('stock.chatSticker.qtyLabel') }}</span>
            <div class="flex gap-1" role="group" :aria-labelledby="`${titleId}-qty`">
                <button
                    v-for="q in UtilStockChatSticker.QTYS"
                    :key="q"
                    type="button"
                    class="inline-flex h-7 min-w-10 cursor-pointer items-center justify-center rounded-lg px-2 text-xs font-bold leading-none tabular-nums focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                    :class="q === qty ? 'bg-amber-500 text-white' : 'bg-surface-100 text-muted-color hover:text-color dark:bg-surface-800'"
                    :aria-pressed="q === qty"
                    :data-testid="`stock-chat-sticker-qty-${q}`"
                    @click="qty = q"
                >
                    {{ t('stock.chatSticker.qty', { n: q }) }}
                </button>
            </div>
        </div>

        <div class="mt-2 flex gap-1.5">
            <InputText
                v-model="message"
                :maxlength="UtilStockChatSticker.MESSAGE_MAX"
                :placeholder="t('stock.chatSticker.messagePlaceholder')"
                :aria-label="t('stock.chatSticker.messageLabel')"
                :aria-describedby="noteId"
                autocomplete="off"
                size="small"
                class="min-w-0 flex-1 rounded-[9px]! text-xs!"
                data-testid="stock-chat-sticker-message"
            />
            <button
                type="submit"
                class="inline-flex shrink-0 cursor-pointer items-center justify-center rounded-[9px] bg-amber-500 px-3.5 text-xs font-extrabold text-white hover:bg-amber-600 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-amber-500 disabled:cursor-default disabled:opacity-60"
                :disabled="sending || !pickedId"
                data-testid="stock-chat-sticker-send"
            >
                <i v-if="sending" class="pi pi-spin pi-spinner mr-1 text-[10px]" aria-hidden="true" />{{ t('stock.chatSticker.send') }}
            </button>
        </div>
        <p v-if="error" class="m-0 mt-1.5 text-[11px] font-semibold text-red-600 dark:text-red-400" role="alert" data-testid="stock-chat-sticker-error">{{ error }}</p>
        <p :id="noteId" class="m-0 mt-1.5 text-[10.5px] text-muted-color">{{ t('stock.chatSticker.note', { sec: intervalSec }) }}</p>
    </form>
</template>

<script setup lang="ts">
import type { StockChatStickerItem, StockChatStickerQty } from '~/composables/stock/api/useStockChatStickerApi.types';
import UtilStockChatSticker from '~/utils/util-stock-chat-sticker';

interface Props {
    items: StockChatStickerItem[];
    /** 모든 상품이 무료 — 「지금은 무료」 칩 */
    allFree?: boolean;
    /** 보내기 간격(초) — 안내 글 */
    intervalSec: number;
    sending?: boolean;
    /** 막힌 까닭(부르는 쪽이 보내기 뒤 준다) — 없으면 빈 글자 */
    error?: string;
}

const props = withDefaults(defineProps<Props>(), { allFree: true, sending: false, error: '' });
const emit = defineEmits<{
    send: [stickerId: string, qty: StockChatStickerQty, message: string];
    close: [];
}>();

const { t } = useI18n();
const titleId = useId();
const noteId = useId();

const pickedId = ref<string>(props.items[0]?.id ?? '');
const qty = ref<StockChatStickerQty>(1);
const message = ref('');

function submit(): void {
    if (props.sending || !pickedId.value) return;
    emit('send', pickedId.value, qty.value, message.value);
}

// ── 창 밖을 누르면 닫는다(🎁 단추는 부르는 쪽이 열고 닫는다) ──
const rootEl = ref<HTMLElement | null>(null);
function onOutside(e: PointerEvent): void {
    const target = e.target as Element | null;
    if (!target || rootEl.value?.contains(target) || target.closest('[data-sticker-toggle]')) return;
    emit('close');
}
onMounted(() => {
    document.addEventListener('pointerdown', onOutside);
    // 고른 칸에 초점(입력 칸에 주면 휴대폰 자판이 바로 올라온다)
    rootEl.value?.querySelector<HTMLElement>('[aria-pressed="true"]')?.focus({ preventScroll: true });
});
onBeforeUnmount(() => document.removeEventListener('pointerdown', onOutside));
</script>
