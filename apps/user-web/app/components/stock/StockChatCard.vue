<template>
    <!--
        실시간 채팅(stock-page-contract, 시안 오른쪽 아래 · 모바일 「채팅」 탭) — 머리(아이콘 · 제목 · 초록 점 + 접속 수) → 종목 거르기 칩(전체 + 채팅 종목) → 메시지 줄 → 입력 줄.
        메시지 한 줄: 닉네임(닉네임마다 같은 색) · Lv · 종목 칩(이름 · 「추정」 · 등락률 — 오름 빨강·내림 파랑) · 시각(「방금」·「3분 전」) / 내용. 내가 보낸 줄은 옅은 주 색상 바탕.
        새 메시지가 오면 맨 아래를 보고 있을 때만 따라 내려간다(위로 올려 읽는 중이면 그대로). 메시지 줄은 `role="log"` 라 화면 읽기 프로그램이 새 줄을 읽는다.
        입력 줄: 회원 — 종목 고르기(종목 없음 + 채팅 종목) · 「한마디 남기기」(200자) · 보내기(Enter 도, 한글 조합 중 Enter 는 빼고). 비회원 — 입력 대신 로그인 안내 + [로그인](돌아오면 채팅 탭).
        아래 한 줄은 규칙(로그인 회원만 · 3초에 한 번 · 리딩방 홍보는 가려져요) — 안내(`notice` — 너무 빠름 등)가 있으면 그 자리에 바꿔 보인다.
        넓은 자리(md 이상 — 가운데 폭)에서는 시각을 종목 칩 바로 뒤에 붙인다(오른쪽 끝으로 멀리 떨어지지 않게). 높이는 부르는 쪽이 준다(PC 약 560px · 모바일 화면 높이에 맞춤) — 메시지 줄이 남는 높이를 채우고 안에서 스크롤한다.
    -->
    <section class="gadget-card flex min-h-0 flex-col p-0!" :aria-labelledby="headingId" data-testid="stock-chat">
        <div class="flex h-11 shrink-0 items-center gap-1.5 border-b border-hairline px-[var(--gadget-card-pad-x)] md:h-12">
            <i class="pi pi-comments text-sm text-primary" aria-hidden="true" />
            <h2 :id="headingId" class="m-0 truncate text-base font-bold">{{ t('stock.chatTitle') }}</h2>
            <span class="flex-1" />
            <span v-if="status === 'ready'" class="inline-flex shrink-0 items-center gap-1.5 text-xs font-semibold tabular-nums text-green-700 dark:text-green-400" data-testid="stock-chat-online">
                <span class="size-[7px] rounded-full bg-green-500" aria-hidden="true" />
                <span aria-hidden="true">{{ t('stock.chatOnline', { n: online.toLocaleString('en-US') }) }}</span>
                <span class="sr-only">{{ t('stock.chatOnlineLabel', { n: online.toLocaleString('en-US') }) }}</span>
            </span>
        </div>

        <div
            v-if="status === 'ready' && stocks.length"
            class="flex shrink-0 gap-1.5 overflow-x-auto border-b border-hairline px-[var(--gadget-card-pad-x)] py-2 [scrollbar-width:none]"
            role="group"
            :aria-label="t('stock.chatFilterLabel')"
            data-testid="stock-chat-filter"
        >
            <button
                v-for="chip in chips"
                :key="chip.key"
                type="button"
                class="inline-flex min-h-7 shrink-0 cursor-pointer items-center whitespace-nowrap rounded-full px-2.5 text-xs font-semibold leading-none focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                :class="chip.key === filter ? 'bg-surface-800 text-surface-0 dark:bg-surface-100 dark:text-surface-900' : 'bg-surface-100 text-muted-color hover:text-color dark:bg-surface-800'"
                :aria-pressed="chip.key === filter"
                @click="filter = chip.key"
            >
                {{ chip.label }}
            </button>
        </div>

        <div v-if="status === 'loading'" role="status" :aria-label="t('stock.chatLoading')" class="min-h-0 flex-1 px-[var(--gadget-card-pad-x)]">
            <div v-for="n in 6" :key="n" class="border-b border-hairline py-2.5" aria-hidden="true">
                <div class="h-3 w-1/3 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                <div class="mt-2 h-3.5 animate-pulse rounded bg-surface-100 dark:bg-surface-800" :class="n % 2 ? 'w-10/12' : 'w-2/3'" />
            </div>
        </div>
        <div v-else-if="status === 'error'" class="grid min-h-0 flex-1 place-items-center px-[var(--gadget-card-pad-x)]">
            <ErrorState :title="t('stock.chatLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
        </div>
        <div
            v-else
            ref="logEl"
            class="min-h-0 flex-1 overflow-y-auto overflow-x-hidden overscroll-contain px-[var(--gadget-card-pad-x)]"
            role="log"
            aria-live="polite"
            :aria-label="t('stock.chatLog')"
            tabindex="0"
            data-testid="stock-chat-log"
            @scroll="onScroll"
        >
            <p v-if="shown.length === 0" class="m-0 py-6 text-center text-[0.8125rem] text-muted-color">{{ filter ? t('stock.chatFilterEmpty') : t('stock.chatEmpty') }}</p>
            <div v-for="m in shown" :key="m.id" class="-mx-1.5 border-b border-hairline px-1.5 py-2" :class="m.mine ? 'bg-primary/5' : ''" data-testid="stock-chat-message">
                <div class="flex min-w-0 items-center gap-1.5 text-xs">
                    <span class="whitespace-nowrap font-bold" :class="UtilStock.nickClass(m.nickname)">{{ m.nickname }}</span>
                    <span class="shrink-0 rounded border border-hairline-strong px-1 text-[0.625rem] leading-4 text-muted-color">{{ t('stock.chatLevel', { n: m.level }) }}</span>
                    <span v-if="m.stock" class="min-w-0 truncate font-semibold tabular-nums" :class="UtilStock.toneClass(m.stock.changePct)">
                        {{ UtilStockMessages.chatStock(t, m.stock, localizedName(m.stock.name, m.stock.nameEn)) }}
                    </span>
                    <span v-if="m.mine" class="sr-only">({{ t('stock.chatMine') }})</span>
                    <time :datetime="m.createdAt" class="ml-auto shrink-0 whitespace-nowrap text-muted-color md:ml-1">{{ time.ago(m.createdAt, now) }}</time>
                </div>
                <p class="m-0 mt-0.5 text-[0.8125rem] leading-[1.45] [overflow-wrap:anywhere] max-md:text-sm">{{ m.text }}</p>
            </div>
        </div>

        <div class="shrink-0 border-t border-hairline px-3 py-2.5">
            <form v-if="member" class="flex gap-1.5" data-testid="stock-chat-form" @submit.prevent="submit">
                <label :for="stockId" class="sr-only">{{ t('stock.chatStockPick') }}</label>
                <select
                    :id="stockId"
                    v-model="stockKey"
                    class="h-9 w-[5.5rem] shrink-0 cursor-pointer truncate rounded-lg border border-hairline-strong bg-surface-50 px-1.5 text-xs text-color focus-visible:outline-2 focus-visible:outline-primary max-md:h-11 dark:bg-surface-800"
                    data-testid="stock-chat-stock"
                >
                    <option value="">{{ t('stock.chatNoStock') }}</option>
                    <option v-for="s in stocks" :key="s.key" :value="s.key">{{ localizedName(s.name, s.nameEn) }}</option>
                </select>
                <label :for="inputId" class="sr-only">{{ t('stock.chatInput') }}</label>
                <input
                    :id="inputId"
                    v-model="draft"
                    type="text"
                    :maxlength="UtilStock.CHAT_MAX"
                    :placeholder="t('stock.chatPlaceholder')"
                    autocomplete="off"
                    enterkeyhint="send"
                    class="h-9 min-w-0 flex-1 rounded-lg border border-hairline-strong bg-surface-50 px-2.5 text-[0.8125rem] text-color placeholder:text-muted-color focus-visible:outline-2 focus-visible:outline-primary max-md:h-11 max-md:text-sm dark:bg-surface-800"
                    :aria-describedby="noteId"
                    data-testid="stock-chat-input"
                    @keydown.enter="onEnter"
                />
                <button
                    type="submit"
                    class="grid size-9 shrink-0 cursor-pointer place-items-center rounded-lg bg-primary text-primary-contrast hover:bg-primary-emphasis focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:cursor-default disabled:opacity-50 max-md:size-11"
                    :aria-label="t('stock.chatSend')"
                    :disabled="sending || !draft.trim()"
                    data-testid="stock-chat-send"
                >
                    <i class="pi pi-send text-sm" aria-hidden="true" />
                </button>
            </form>
            <div v-else class="flex items-center gap-2" data-testid="stock-chat-login">
                <span class="min-w-0 flex-1 text-[0.8125rem] text-muted-color">{{ t('stock.chatLoginText') }}</span>
                <Button as="router-link" :to="loginTo" :label="t('stock.chatLogin')" size="small" />
            </div>
            <p :id="noteId" class="m-0 mt-1.5 text-[0.6875rem]" :class="notice ? 'font-semibold text-color' : 'text-muted-color'" aria-live="polite" data-testid="stock-chat-note">
                {{ notice || t('stock.chatRule') }}
            </p>
        </div>
    </section>
</template>

<script setup lang="ts">
import type { RouteLocationRaw } from 'vue-router';
import type { StockChatMessage, StockChatStock } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';
import UtilStockMessages from '~/utils/util-stock-messages';

interface Props {
    messages: StockChatMessage[];
    stocks: StockChatStock[];
    online: number;
    status: 'loading' | 'ready' | 'error';
    errorMessage?: string;
    /** 로그인했는가 — 아니면 입력 대신 로그인 안내 */
    member?: boolean;
    sending?: boolean;
    /** 입력 줄 아래 안내 — 비면 규칙 한 줄 */
    notice?: string;
    /** 「n분 전」의 기준 시각(ms) — 부르는 쪽이 주기적으로 바꿔 글자를 새로 그린다 */
    now?: number;
    /** [로그인] 주소(돌아오면 채팅) */
    loginTo: RouteLocationRaw;
}

const props = withDefaults(defineProps<Props>(), { errorMessage: '', member: false, sending: false, notice: '', now: () => Date.now() });

/** 거르는 종목 키(빈 글자 = 전체) */
const filter = defineModel<string>('filter', { default: '' });
/** 입력 중인 글 */
const draft = defineModel<string>('draft', { default: '' });
/** 입력 줄에서 고른 종목 키(빈 글자 = 종목 없음) */
const stockKey = defineModel<string>('stockKey', { default: '' });

const emit = defineEmits<{ send: []; retry: [] }>();

const { t } = useI18n();
const time = useDisplayTime();
const { localizedName } = useLocalizedName();
const headingId = useId();
const stockId = useId();
const inputId = useId();
const noteId = useId();

const chips = computed(() => [{ key: '', label: t('stock.chatAll') }, ...props.stocks.map((s) => ({ key: s.key, label: localizedName(s.name, s.nameEn) }))]);
const shown = computed(() => (filter.value ? props.messages.filter((m) => m.stock?.key === filter.value) : props.messages));

function submit(): void {
    if (!draft.value.trim() || props.sending) return;
    emit('send');
}
/** Enter 로 보내기 — 한글 조합 중 Enter(조합 끝내기)는 빼고 */
function onEnter(e: KeyboardEvent): void {
    if (e.isComposing) e.preventDefault();
}

// ── 맨 아래 따라가기 ──
const logEl = ref<HTMLElement | null>(null);
let atBottom = true;
function onScroll(): void {
    const el = logEl.value;
    if (el) atBottom = el.scrollHeight - el.scrollTop - el.clientHeight < 48;
}
function toBottom(): void {
    const el = logEl.value;
    if (el) el.scrollTop = el.scrollHeight;
}
watch(
    () => [shown.value.length, shown.value.at(-1)?.id, props.status] as const,
    async (_cur, prev) => {
        const mineLast = shown.value.at(-1)?.mine === true;
        if (!(atBottom || mineLast || prev?.[2] !== 'ready')) return;
        await nextTick();
        toBottom();
        atBottom = true;
    },
);
watch(filter, async () => {
    await nextTick();
    toBottom();
    atBottom = true;
});
onMounted(() => toBottom());
</script>
