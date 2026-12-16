<template>
    <!--
        채팅방 머리 「● n명」 단추 + 지금 참여 중 목록(사용자 2026-12-16 시안 확정 — design/chat-online-list-mockup, stock-page-contract `GET /api/stock/chat/online`).
        · 단추: 닫혀 있으면 지금처럼(올리면 옅은 바탕), 펼친 동안 회색 바탕 + 작은 위쪽 화살표. 연결 중(초록)일 때만 그린다(부르는 쪽 `v-if`).
        · PC(md 이상): 숫자 바로 아래 오른쪽 끝에 맞춘 떠 있는 목록(272px) — 바깥 누르기 · Esc 로 닫힘, 채팅은 뒤에 그대로 보인다.
        · 모바일: 어두운 막 + 아래에서 올라오는 시트(PrimeVue Dialog — `AppSheet` · `IrobitTalkSheet` 와 같은 방식) — 막 · ✕ · Esc · 휴대폰 뒤로 가기로 닫힘
          (뒤로 가기는 열 때 history 에 한 칸을 얹는다 — `StockChatImageViewer` 와 같은 방식).
        · 열 때 읽고, 열린 동안 15초마다 · 접속 수(SSE `online`)가 바뀌면 잠깐 모아 다시 읽는다. 다시 읽다 실패하면 보던 목록을 그대로 둔다.
        · 내가 차단한 회원(채팅 설정 `blocked` — 이 브라우저 localStorage)은 목록에서만 뺀다(수는 그대로).
        · 이름을 누르면 `mention`(부르는 쪽이 답글처럼 입력 칸에 `@닉네임 `) 하고 닫는다.
    -->
    <span ref="rootEl" class="relative inline-flex shrink-0">
        <button
            ref="buttonEl"
            type="button"
            class="-mr-1 inline-flex shrink-0 cursor-pointer items-center gap-1.5 rounded-lg px-2 py-1 text-xs font-semibold tabular-nums text-green-700 focus-visible:outline-2 focus-visible:outline-primary max-md:py-1.5 dark:text-green-400"
            :class="open ? 'bg-surface-100 dark:bg-surface-800' : 'hover:bg-surface-50 dark:hover:bg-surface-800/60'"
            aria-haspopup="dialog"
            :aria-expanded="open"
            :aria-controls="open && desktop ? panelId : undefined"
            data-testid="stock-chat-online"
            @click="toggle"
        >
            <span class="size-[7px] rounded-full bg-green-500" aria-hidden="true" />
            <span aria-hidden="true">{{ t('stock.chatOnline', { n: online.toLocaleString('en-US') }) }}</span>
            <i v-if="open" class="pi pi-chevron-up -ml-0.5 text-[9px]" aria-hidden="true" />
            <span class="sr-only">{{ t('stock.chatOnlineLabel', { n: online.toLocaleString('en-US') }) }}</span>
        </button>

        <!-- PC — 숫자 아래 오른쪽 끝에 맞춘 떠 있는 목록 -->
        <div
            v-if="open && desktop"
            :id="panelId"
            class="absolute right-[-4px] top-[calc(100%+6px)] z-40 w-[272px] overflow-hidden rounded-[14px] border border-hairline bg-surface-0 shadow-[0_12px_32px_-8px_rgba(15,23,42,0.22),0_2px_6px_rgba(15,23,42,0.06)] dark:bg-surface-900 dark:shadow-[0_12px_32px_-8px_rgba(0,0,0,0.6)]"
            role="dialog"
            :aria-labelledby="titleId"
        >
            <StockChatOnlinePanel :data="data" :status="status" :members="members" :total="total" :can-mention="canMention" :title-id="titleId" @mention="pick" @retry="load" @close="close" />
        </div>

        <!-- 모바일 — 아래에서 올라오는 시트 -->
        <Dialog
            v-if="!desktop"
            :visible="open"
            modal
            :closable="false"
            :draggable="false"
            dismissable-mask
            position="bottom"
            :aria-labelledby="titleId"
            :style="{ width: '100%', maxWidth: '100%', margin: '0', maxHeight: '88dvh' }"
            :pt="{ root: { class: 'overflow-hidden rounded-t-[18px]! rounded-b-none! border-x-0! border-b-0!' } }"
            @update:visible="onVisible"
            @after-hide="afterHide"
        >
            <template #container>
                <div class="flex max-h-[88dvh] min-h-0 flex-col pb-[env(safe-area-inset-bottom)]" data-testid="stock-chat-online-sheet">
                    <div class="mx-auto mb-1 mt-2 h-1 w-[38px] shrink-0 rounded-full bg-surface-300 dark:bg-surface-600" aria-hidden="true" />
                    <StockChatOnlinePanel sheet :data="data" :status="status" :members="members" :total="total" :can-mention="canMention" :title-id="titleId" @mention="pick" @retry="load" @close="close" />
                </div>
            </template>
        </Dialog>
    </span>
</template>

<script setup lang="ts">
import type { StockChatOnline } from '~/composables/stock/api/useStockApi.types';
import UtilStockChatPrefs from '~/utils/util-stock-chat-prefs';

interface Props {
    /** 채팅 접속 수(SSE `online`) — 단추 숫자, 바뀌면(열려 있을 때) 목록을 다시 읽는다 */
    online: number;
    /** 이름을 누르면 부를 수 있다(내가 쓸 수 있을 때) */
    canMention?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
    canMention: false,
});

const emit = defineEmits<{
    /** 이름을 눌렀다 — 부르는 쪽이 입력 칸에 `@닉네임 ` (목록은 닫힌 뒤) */
    mention: [nickname: string];
}>();

/** 열린 동안 다시 읽는 간격(ms) */
const REFRESH_MS = 15_000;
/** 접속 수가 바뀐 뒤 모아 읽기까지(ms) */
const DEBOUNCE_MS = 1_000;
/** history 에 얹은 칸 표시 */
const STATE_KEY = 'stockChatOnline';

const { t } = useI18n();
const desktop = useIsDesktop();
const loadOnline = useStockChatOnline();
const { prefs } = useStockChatPrefs();
const panelId = useId();
const titleId = useId();

const rootEl = ref<HTMLElement | null>(null);
const buttonEl = ref<HTMLButtonElement | null>(null);
const open = ref(false);
const data = ref<StockChatOnline | null>(null);
const status = ref<'loading' | 'ready' | 'error'>('loading');

/** 보여 줄 회원 — 내가 차단한 회원은 뺀다(채팅 설정의 작성자 키 `m:닉네임`, 수는 그대로) */
const members = computed(() => {
    const list = data.value?.members ?? [];
    const blocked = new Set(prefs.value.blocked.map((b) => b.key));
    return blocked.size ? list.filter((m) => m.me || !blocked.has(UtilStockChatPrefs.who({ nickname: m.nickname, guestCode: null }))) : list;
});
const total = computed(() => data.value?.total ?? props.online);

let abort: AbortController | null = null;
let refreshTimer: ReturnType<typeof setInterval> | undefined;
let debounceTimer: ReturnType<typeof setTimeout> | undefined;
/** 모바일 시트가 history 에 칸을 얹었다 */
let pushed = false;
/** 시트가 다 닫힌 뒤 부를 닉네임(시트의 초점 돌려주기가 입력 칸 초점을 가져가지 않게) */
let pendingMention: string | null = null;

async function load(): Promise<void> {
    abort?.abort();
    const ctrl = new AbortController();
    abort = ctrl;
    if (!data.value) status.value = 'loading';
    try {
        const res = await loadOnline(ctrl.signal);
        if (ctrl.signal.aborted) return;
        data.value = res;
        status.value = 'ready';
    } catch {
        if (ctrl.signal.aborted) return;
        // 다시 읽다 실패하면 보던 목록을 그대로 둔다
        if (!data.value) status.value = 'error';
    }
}

function toggle(): void {
    if (open.value) close();
    else show();
}

function show(): void {
    open.value = true;
    void load();
    refreshTimer = setInterval(() => void load(), REFRESH_MS);
    if (desktop.value) {
        document.addEventListener('pointerdown', onOutside);
        document.addEventListener('keydown', onKeydown);
    } else {
        // 라우터의 history 값은 그대로 두고 표시만 더해 같은 주소로 한 칸 — 뒤로 가기는 이 칸만 걷는다
        history.pushState({ ...(history.state as Record<string, unknown> | null), [STATE_KEY]: true }, '');
        pushed = true;
        window.addEventListener('popstate', onPopState);
    }
}

/** 닫기 — 뒤로 가기가 아니면 얹은 칸을 걷는다 */
function close(): void {
    if (!open.value) return;
    if (pushed && (history.state as Record<string, unknown> | null)?.[STATE_KEY]) {
        pushed = false;
        history.back();
    }
    closed();
}

/** 닫힌 뒤 정리 — 타이머 · 요청 · 듣기를 멈추고 다음에 열 때 새로 읽는다 */
function closed(): void {
    open.value = false;
    pushed = false;
    clearInterval(refreshTimer);
    clearTimeout(debounceTimer);
    abort?.abort();
    abort = null;
    data.value = null;
    status.value = 'loading';
    document.removeEventListener('pointerdown', onOutside);
    document.removeEventListener('keydown', onKeydown);
    window.removeEventListener('popstate', onPopState);
}

function onOutside(e: PointerEvent): void {
    const target = e.target as Node | null;
    if (target && rootEl.value?.contains(target)) return;
    close();
}

function onKeydown(e: KeyboardEvent): void {
    if (e.key !== 'Escape') return;
    e.preventDefault();
    close();
    buttonEl.value?.focus();
}

function onPopState(): void {
    if (!pushed) return;
    pushed = false;
    closed();
}

/** 시트가 막 · Esc 로 닫혔다 */
function onVisible(visible: boolean): void {
    if (!visible) close();
}

/** 이름을 눌렀다 — PC 는 바로, 모바일은 시트가 다 닫힌 뒤 부른다 */
function pick(nickname: string): void {
    if (desktop.value) {
        close();
        emit('mention', nickname);
        return;
    }
    pendingMention = nickname;
    close();
}

function afterHide(): void {
    const nickname = pendingMention;
    pendingMention = null;
    if (nickname) emit('mention', nickname);
}

// 열려 있을 때 접속 수(SSE `online`)가 바뀌면 잠깐 모아 다시 읽는다
watch(
    () => props.online,
    () => {
        if (!open.value) return;
        clearTimeout(debounceTimer);
        debounceTimer = setTimeout(() => void load(), DEBOUNCE_MS);
    },
);

onBeforeUnmount(() => {
    // 연결이 끊겨 단추가 사라지면 닫는다 — 화면을 떠나는 중이면(얹은 칸이 이미 지나갔으면) history 는 건드리지 않는다
    close();
});
</script>
