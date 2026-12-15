import type { InjectionKey } from 'vue';
import type { StockChatMessage } from '~/composables/stock/api/useStockApi.types';
import type { StockChatSticker, StockChatStickerItem, StockChatStickerPinned, StockChatStickerQty, StockChatStickerRankPeriod } from '~/composables/stock/api/useStockChatStickerApi.types';
import type { StockChatStickerBurstItem, StockChatStickerChip, StockChatStickerDeps, StockChatStickers } from '~/composables/stock/useStockChatStickers.types';
import { ApiError } from '~/composables/common/useApiClient';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilStockChatPrefs from '~/utils/util-stock-chat-prefs';
import UtilStockChatSticker from '~/utils/util-stock-chat-sticker';

/**
 * 채팅 스티커 문맥 — 채팅 상태(`useStockChat`)에서 채팅 카드(`StockChatCard`)와 스티커 부품으로 넘긴다(카드 속성을 늘리지 않는다 — 강퇴 · 차단 문맥과 같은 길).
 * ⚠ setup 에서 부른다(`await` 뒤에는 provide/inject 문맥이 없다).
 */
const KEY: InjectionKey<StockChatStickers> = Symbol('stock-chat-stickers');

/** 문맥이 없을 때(채팅 상태 밖) — 상품 없음 · 띠 없음 · 보내기 없음 */
const NONE: StockChatStickers = {
    ready: shallowRef(false),
    items: shallowRef([]),
    allFree: shallowRef(true),
    sendIntervalSec: shallowRef(UtilStockChatSticker.DEFAULT_INTERVAL_SEC),
    pinSec: shallowRef(UtilStockChatSticker.DEFAULT_PIN_SEC),
    chips: shallowRef([]),
    bursts: shallowRef([]),
    sending: shallowRef(false),
    send: () => Promise.resolve(null),
    nextBurst: () => undefined,
    replay: () => undefined,
    rank: () => Promise.reject(new Error('stock chat stickers are not provided')),
};

/** 팡을 이미 띄운 메시지 ID 를 기억하는 수(실시간 이벤트 · 보내기 응답이 같은 메시지를 두 번 알려 준다) */
const BURST_SEEN_MAX = 200;

/**
 * 채팅 스티커 상태(docs/features/stock-chat-sticker-contract.md) — 채팅 상태가 부르고, 아래 채팅 카드가 받을 문맥을 놓는다.
 * - 상품 목록(`catalog` — 🎁 고르기 창)과 위 띠(`pinned`)는 처음 한 번(`load`). 받지 못하면 조용히 띠 · 단추를 숨긴다.
 * - 실시간으로 도착한 스티커 메시지(`arrived(m, true)` — SSE · 내가 보낸 응답)는 위 띠 앞에 더하고 팡 대기열에 넣는다(최대 5개 대기 · 같은 ID 는 한 번).
 *   빠진 것 받기 · 지난 기록(`arrived(m, false)`)은 띠에만. 스티커 효과를 끄거나 차단한 사람이면 팡은 없다.
 * - 끝 시각(`pinnedUntil`)이 지나면 띠에서 저절로 빠지고, 메시지가 가려지면(`drop`) 띠 · 대기열에서 바로 뺀다.
 * - 보내기(`send` — 회원): 화면이 간격(`sendIntervalSec`)을 먼저 막고 서버가 다시 막는다(`429`).
 * @param {StockChatStickerDeps} deps - 채팅 상태가 넘겨 주는 목록 넣기 · 제한 확인.
 * @returns 스티커 상태(채팅 상태가 쓰는 `load` · `arrived` · `drop` 포함).
 */
export function createStockChatStickers(deps: StockChatStickerDeps) {
    const api = useStockChatStickerApi();
    const { t } = useI18n();
    const { user } = useAuth();
    const { prefs } = useStockChatPrefs();

    const items = ref<StockChatStickerItem[]>([]);
    const ready = computed(() => items.value.length > 0);
    const allFree = computed(() => items.value.every((i) => i.pricePoints <= 0));
    const sendIntervalSec = ref(UtilStockChatSticker.DEFAULT_INTERVAL_SEC);
    const pinSec = ref(UtilStockChatSticker.DEFAULT_PIN_SEC);
    const chips = ref<StockChatStickerChip[]>([]);
    const bursts = ref<StockChatStickerBurstItem[]>([]);
    const sending = ref(false);

    let alive = true;
    /** 다음에 보낼 수 있는 시각(ms) — 서버 `nextSendAt` · 보낸 뒤 간격 · 429 의 기다릴 초 */
    let nextSendAt = 0;
    let expiryTimer: ReturnType<typeof setTimeout> | null = null;
    const freshTimers = new Map<string, ReturnType<typeof setTimeout>>();
    const burstSeen = new Set<string>();

    /** 끝 시각이 지난 칩을 빼고, 다음으로 끝나는 칩 때 다시 본다 */
    function prune(): void {
        if (expiryTimer) clearTimeout(expiryTimer);
        expiryTimer = null;
        const now = Date.now();
        const live = chips.value.filter((c) => UtilStockChatSticker.pinned(c.sticker.pinnedUntil, now));
        if (live.length !== chips.value.length) chips.value = live;
        if (!import.meta.client || !live.length) return;
        const next = Math.min(...live.map((c) => Date.parse(c.sticker.pinnedUntil)));
        expiryTimer = setTimeout(() => alive && prune(), Math.max(250, next - now + 50));
    }

    /** 칩 넣기(같은 ID 는 새 값으로) — 새것부터, 최대 20 */
    function putChips(add: StockChatStickerPinned[], fresh: boolean): void {
        const now = Date.now();
        const incoming = add.filter((p) => UtilStockChatSticker.pinned(p.sticker.pinnedUntil, now));
        if (!incoming.length) return;
        const ids = new Set(incoming.map((p) => p.messageId));
        const kept = chips.value.filter((c) => !ids.has(c.messageId));
        const made: StockChatStickerChip[] = incoming.map((p) => ({ ...p, fresh }));
        chips.value = [...made, ...kept].sort((a, b) => Date.parse(b.sticker.pinnedUntil) - Date.parse(a.sticker.pinnedUntil)).slice(0, UtilStockChatSticker.PINNED_MAX);
        if (fresh && import.meta.client) {
            for (const p of incoming) {
                const old = freshTimers.get(p.messageId);
                if (old) clearTimeout(old);
                freshTimers.set(
                    p.messageId,
                    setTimeout(() => {
                        freshTimers.delete(p.messageId);
                        if (alive) chips.value = chips.value.map((c) => (c.messageId === p.messageId && c.fresh ? { ...c, fresh: false } : c));
                    }, UtilStockChatSticker.FRESH_MS),
                );
            }
        }
        prune();
    }

    /** 차단한 사람(채팅 설정) — 팡을 띄우지 않는다 */
    function blocked(nickname: string): boolean {
        const key = UtilStockChatPrefs.who({ nickname, guestCode: null });
        return prefs.value.blocked.some((b) => b.key === key);
    }

    /**
     * 받은 메시지 — 스티커 메시지면 위 띠에 넣고, 실시간 도착이면 팡 대기열에도.
     * @param {StockChatMessage} m - 받은 메시지.
     * @param {boolean} live - 실시간으로 막 도착했다(SSE · 내가 보낸 응답). 지난 기록 · 빠진 것 받기는 false.
     */
    function arrived(m: StockChatMessage, live: boolean): void {
        const sticker = m.sticker;
        if (!sticker || m.hidden) return;
        putChips([{ messageId: m.id, nickname: m.nickname, avatarUrl: m.avatarUrl ?? null, avatarStillUrl: m.avatarStillUrl ?? null, sticker, createdAt: m.createdAt }], live);
        if (!live || burstSeen.has(m.id)) return;
        burstSeen.add(m.id);
        if (burstSeen.size > BURST_SEEN_MAX) burstSeen.delete(burstSeen.values().next().value!);
        if (!prefs.value.stickerFx || (!m.mine && blocked(m.nickname))) return;
        // 지금 터지는 것 1 + 대기 5 — 넘치면 버린다
        if (bursts.value.length > UtilStockChatSticker.BURST_QUEUE_MAX) return;
        bursts.value = [...bursts.value, { id: m.id, nickname: m.nickname, name: sticker.name, imageUrl: sticker.imageUrl, qty: sticker.qty }];
    }

    /**
     * 가린 메시지 — 위 띠 · 팡 대기열에서 뺀다.
     * @param {string[]} ids - 가린 메시지 ID.
     */
    function drop(ids: string[]): void {
        if (!ids.length) return;
        const gone = new Set(ids);
        if (chips.value.some((c) => gone.has(c.messageId))) chips.value = chips.value.filter((c) => !gone.has(c.messageId));
        if (bursts.value.some((b) => gone.has(b.id))) bursts.value = bursts.value.filter((b) => !gone.has(b.id));
    }

    function nextBurst(): void {
        bursts.value = bursts.value.slice(1);
    }

    let replays = 0;
    function replay(src: { id: string; nickname: string; sticker: StockChatSticker }): void {
        const { name, imageUrl, qty } = src.sticker;
        replays += 1;
        bursts.value = [{ id: `replay-${src.id}-${replays}`, nickname: src.nickname, name, imageUrl, qty }, ...bursts.value.slice(1)];
    }

    // 스티커 효과를 끄면 기다리던 팡도 버린다(다시 켰을 때 지난 것이 터지지 않게)
    watch(
        () => prefs.value.stickerFx,
        (on) => {
            if (!on) bursts.value = [];
        },
    );

    /** 위 띠만 다시(채팅 첫 조회를 다시 받았을 때) — 실패하면 가진 것 그대로 */
    async function loadPinned(): Promise<void> {
        try {
            const res = await api.pinned();
            if (!alive) return;
            chips.value = [];
            putChips(res.items ?? [], false);
        } catch {
            // 띠는 덤 — 조용히 넘어간다
        }
    }

    /** 상품 목록 · 위 띠 — 받지 못하면 🎁 단추 · 띠를 숨긴 채로 둔다 */
    async function load(): Promise<void> {
        const catalog = api.catalog().then(
            (res) => {
                if (!alive) return;
                items.value = res.stickers ?? [];
                const next = res.nextSendAt ? Date.parse(res.nextSendAt) : Number.NaN;
                if (Number.isFinite(next)) nextSendAt = next;
                if (res.sendIntervalSec > 0) sendIntervalSec.value = res.sendIntervalSec;
                if (res.pinSec > 0) pinSec.value = res.pinSec;
            },
            () => {
                if (alive) items.value = [];
            },
        );
        await Promise.all([catalog, loadPinned()]);
    }

    /**
     * 스티커 보내기(회원) — 보낸 메시지는 채팅 목록에 넣고 바로 터뜨린다. 막히면 그 까닭.
     * @param {string} stickerId - 상품 ID.
     * @param {StockChatStickerQty} qty - 수량.
     * @param {string} message - 함께 보낼 한 마디(빈 글자면 없음).
     * @returns {Promise<string | null>} 막힌 까닭(보일 문구) — 보냈으면 null.
     */
    async function send(stickerId: string, qty: StockChatStickerQty, message: string): Promise<string | null> {
        if (!user.value || sending.value || deps.restricted()) return null;
        const wait = nextSendAt - Date.now();
        if (wait > 0) return t('stock.chatSticker.wait', { sec: Math.ceil(wait / 1000) });
        const note = message.trim().slice(0, UtilStockChatSticker.MESSAGE_MAX);
        sending.value = true;
        try {
            const sent = await api.send({ stickerId, qty, message: note || null });
            if (!alive) return null;
            nextSendAt = Date.now() + sendIntervalSec.value * 1000;
            deps.insert(sent);
            arrived(sent, true);
            return null;
        } catch (e) {
            if (!alive) return null;
            if (e instanceof ApiError && e.code === 'CHAT_RESTRICTED') deps.onRestricted(e);
            if (e instanceof ApiError && e.status === 429) {
                const sec = e.retryAfterSeconds ?? sendIntervalSec.value;
                nextSendAt = Date.now() + sec * 1000;
                return t('stock.chatSticker.wait', { sec });
            }
            return UtilBoardMessages.of(t, e);
        } finally {
            sending.value = false;
        }
    }

    function rank(period: StockChatStickerRankPeriod, signal?: AbortSignal) {
        return api.rank(period, signal);
    }

    provide(KEY, { ready, items, allFree, sendIntervalSec, pinSec, chips, bursts, sending, send, nextBurst, replay, rank });

    onBeforeUnmount(() => {
        alive = false;
        if (expiryTimer) clearTimeout(expiryTimer);
        for (const timer of freshTimers.values()) clearTimeout(timer);
        freshTimers.clear();
    });

    return { load, loadPinned, arrived, drop };
}

/**
 * 채팅 카드 · 스티커 부품이 부른다 — 위에서 놓은 스티커 문맥(없으면 상품 · 띠 없음).
 * @returns {StockChatStickers} 스티커 문맥.
 */
export function useStockChatStickers(): StockChatStickers {
    return inject(KEY, NONE);
}
