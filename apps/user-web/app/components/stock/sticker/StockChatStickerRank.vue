<template>
    <!--
        스티커 응원 순위 창(🏆 — stock-chat-sticker-contract 「순위 창」). 채팅 목록 칸을 덮는 판(채팅 설정 판과 같은 자리 · 입력 줄은 그대로).
        「오늘의 응원 · N명」 + 「지금은 무료」 → 탭 오늘 · 이번 주 · 이번 달(한국 시각 자정 · 월요일 · 1일 시작 — 서버가 자른다)
        → 1~10위 줄(순번 · 아바타 · 닉네임 · 많이 보낸 상품 그림 · 이름 · 합계, 내 줄은 옅은 호박색) → 나(로그인)가 10위 밖이면 아래 따로 한 줄 → 「💛 {차이} 더 보내면 1위」(서버 `toFirst` — 내가 1위면 없음).
        합계는 서버가 정한 기준(`basis` — 지금은 보낸 개수, 유료 뒤엔 포인트). 탭을 바꿀 때마다 그 기간을 다시 받는다. Esc · ✕ 로 닫는다.
    -->
    <div class="absolute inset-0 z-30 flex min-h-0 flex-col bg-surface-0 dark:bg-surface-900" role="dialog" :aria-labelledby="titleId" data-testid="stock-chat-sticker-rank" @keydown.esc.stop.prevent="emit('close')">
        <div class="flex shrink-0 items-center gap-1.5 border-b border-hairline px-[var(--gadget-card-pad-x)] py-1.5">
            <h3 :id="titleId" class="m-0 flex min-w-0 items-baseline gap-1 text-sm font-bold">
                <span class="truncate">{{ t(`stock.chatSticker.rankTitle.${period}`) }}</span>
                <span v-if="data" class="shrink-0 text-xs font-semibold tabular-nums text-muted-color">· {{ t('stock.chatSticker.rankPeople', { n: data.total.toLocaleString('en-US') }) }}</span>
            </h3>
            <span v-if="allFree" class="inline-flex shrink-0 items-center rounded px-1.5 py-[3px] text-[10px] font-bold leading-none text-green-700 bg-green-100 dark:bg-green-950 dark:text-green-300"><span class="chip-label">{{ t('stock.chatSticker.nowFree') }}</span></span>
            <button
                ref="closeRef"
                type="button"
                class="ml-auto grid size-9 shrink-0 cursor-pointer place-items-center rounded-lg text-muted-color hover:bg-surface-100 hover:text-color focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800"
                :aria-label="t('stock.chatSticker.rankClose')"
                :title="t('stock.chatSticker.rankClose')"
                data-testid="stock-chat-sticker-rank-close"
                @click="emit('close')"
            >
                <i class="pi pi-times text-sm" aria-hidden="true" />
            </button>
        </div>
        <div class="flex shrink-0 gap-1 border-b border-hairline px-[var(--gadget-card-pad-x)] py-1.5" role="tablist" :aria-label="t('stock.chatSticker.rankOpen')">
            <button
                v-for="p in PERIODS"
                :id="`${titleId}-tab-${p}`"
                :key="p"
                type="button"
                role="tab"
                class="min-h-8 cursor-pointer rounded-full px-3 text-xs font-semibold focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                :class="p === period ? 'bg-surface-800 text-surface-0 dark:bg-surface-100 dark:text-surface-900' : 'bg-surface-100 text-muted-color hover:text-color dark:bg-surface-800'"
                :aria-selected="p === period"
                :aria-controls="`${titleId}-panel`"
                :data-testid="`stock-chat-sticker-rank-tab-${p}`"
                @click="period = p"
            >
                {{ t(`stock.chatSticker.period.${p}`) }}
            </button>
        </div>

        <div :id="`${titleId}-panel`" class="min-h-0 flex-1 overflow-y-auto overscroll-contain px-[var(--gadget-card-pad-x)] py-1" role="tabpanel" :aria-labelledby="`${titleId}-tab-${period}`">
            <div v-if="status === 'loading'" role="status" :aria-label="t('stock.chatSticker.rankLoading')">
                <div v-for="n in 6" :key="n" class="flex items-center gap-2 py-2" aria-hidden="true">
                    <div class="h-3 w-4 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                    <div class="size-[22px] animate-pulse rounded-full bg-surface-100 dark:bg-surface-800" />
                    <div class="h-3 flex-1 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                </div>
            </div>
            <div v-else-if="status === 'error'" class="grid place-items-center py-6">
                <ErrorState :title="t('stock.chatSticker.rankFailed')" :description="errorMessage" retry @retry="load" />
            </div>
            <template v-else-if="data">
                <p v-if="!data.members.length" class="m-0 py-8 text-center text-[0.8125rem] text-muted-color">{{ t('stock.chatSticker.rankEmpty') }}</p>
                <ol v-else class="m-0 list-none p-0">
                    <li
                        v-for="m in data.members"
                        :key="m.userId"
                        class="flex min-w-0 items-center gap-2 border-b border-hairline py-2 last:border-b-0"
                        :class="data.me && data.me.userId === m.userId ? '-mx-1.5 rounded-md bg-amber-50 px-1.5 dark:bg-amber-950/30' : ''"
                        data-testid="stock-chat-sticker-rank-row"
                    >
                        <span class="w-5 shrink-0 text-center text-xs font-black tabular-nums" :class="medal(m.rank)">{{ m.rank }}</span>
                        <img :src="avatarOf(m)" alt="" class="size-[22px] shrink-0 rounded-full bg-surface-100 object-cover dark:bg-surface-800" loading="lazy" decoding="async" />
                        <span class="min-w-0 flex-1 truncate text-[0.8125rem] font-bold">{{ m.nickname }}</span>
                        <span v-if="m.favorite" class="flex min-w-0 max-w-[38%] shrink items-center gap-1 text-[11px] text-muted-color" :title="t('stock.chatSticker.rankTop')">
                            <img :src="m.favorite.imageUrl" alt="" class="size-5 shrink-0 object-contain" loading="lazy" decoding="async" />
                            <span class="truncate">{{ m.favorite.name }}</span>
                        </span>
                        <span class="shrink-0 text-xs font-bold tabular-nums">{{ UtilStockChatSticker.scoreText(t, data.basis, UtilStockChatSticker.score(data.basis, m)) }}</span>
                    </li>
                </ol>
                <!-- 나 — 10위 밖(또는 아직 없음)이면 따로 한 줄 -->
                <div v-if="meOutside && data.me" class="mt-1 flex min-w-0 items-center gap-2 rounded-md border border-dashed border-hairline-strong px-1.5 py-2" data-testid="stock-chat-sticker-rank-me">
                    <span class="w-5 shrink-0 text-center text-xs font-black tabular-nums text-muted-color">{{ data.me.rank }}</span>
                    <img :src="avatarOf(data.me)" alt="" class="size-[22px] shrink-0 rounded-full bg-surface-100 object-cover dark:bg-surface-800" loading="lazy" decoding="async" />
                    <span class="min-w-0 flex-1 truncate text-[0.8125rem] font-bold">
                        {{ t('stock.chatSticker.rankMe') }}<span v-if="data.me.nickname" class="ml-1 font-semibold text-muted-color">{{ data.me.nickname }}</span>
                    </span>
                    <span class="shrink-0 text-xs font-bold tabular-nums">{{ UtilStockChatSticker.scoreText(t, data.basis, UtilStockChatSticker.score(data.basis, data.me)) }}</span>
                </div>
                <p v-if="gap !== null" class="m-0 mt-2 rounded-lg bg-amber-50 px-2.5 py-2 text-center text-xs font-bold text-amber-800 dark:bg-amber-950/40 dark:text-amber-200" data-testid="stock-chat-sticker-rank-gap">
                    {{ data.basis === 'POINTS' ? t('stock.chatSticker.rankGapPoints', { n: gap.toLocaleString('en-US') }) : t('stock.chatSticker.rankGapCount', { n: gap.toLocaleString('en-US') }) }}
                </p>
            </template>
        </div>
    </div>
</template>

<script setup lang="ts">
import type { StockChatStickerRank, StockChatStickerRankMember, StockChatStickerRankPeriod } from '~/composables/stock/api/useStockChatStickerApi.types';
import UtilAvatar from '~/utils/util-avatar';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilStockChatSticker from '~/utils/util-stock-chat-sticker';

const emit = defineEmits<{ close: [] }>();

const { t } = useI18n();
const titleId = useId();
const stickers = useStockChatStickers();
const allFree = stickers.allFree;

const PERIODS: readonly StockChatStickerRankPeriod[] = ['DAY', 'WEEK', 'MONTH'];
const period = ref<StockChatStickerRankPeriod>('DAY');
const status = ref<'loading' | 'ready' | 'error'>('loading');
const errorMessage = ref('');
const data = ref<StockChatStickerRank | null>(null);

/** 나 — 10위 밖(서버는 10위 안이어도 `me` 를 준다 · 보낸 적 없으면 null) */
const meOutside = computed(() => {
    const me = data.value?.me;
    return !!me && !data.value?.members.some((m) => m.userId === me.userId);
});
/** 1위까지 남은 양(서버 `toFirst` — 내가 1위이거나 보낸 적 없으면 없음) */
const gap = computed(() => {
    const n = data.value?.me?.toFirst;
    return typeof n === 'number' && n > 0 ? n : null;
});

function medal(rank: number): string {
    if (rank === 1) return 'text-amber-500';
    if (rank === 2) return 'text-slate-400';
    if (rank === 3) return 'text-orange-700 dark:text-orange-400';
    return 'text-muted-color';
}
function avatarOf(m: StockChatStickerRankMember): string {
    return m.avatarStillUrl ?? m.avatarUrl ?? UtilAvatar.FALLBACK_URL;
}

let abort: AbortController | null = null;
async function load(): Promise<void> {
    abort?.abort();
    const ctl = new AbortController();
    abort = ctl;
    status.value = 'loading';
    try {
        const res = await stickers.rank(period.value, ctl.signal);
        if (ctl.signal.aborted) return;
        data.value = res;
        status.value = 'ready';
    } catch (e) {
        if (ctl.signal.aborted) return;
        errorMessage.value = UtilBoardMessages.of(t, e);
        status.value = 'error';
    }
}
watch(period, () => void load());

const closeRef = ref<HTMLButtonElement | null>(null);
onMounted(() => {
    void load();
    closeRef.value?.focus();
});
onBeforeUnmount(() => abort?.abort());
</script>
