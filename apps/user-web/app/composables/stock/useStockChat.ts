import type { StockChatMessage, StockChatStock } from '~/composables/stock/api/useStockApi.types';
import { ApiError } from '~/composables/common/useApiClient';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilStock from '~/utils/util-stock';

/**
 * 주식 페이지 실시간 채팅 상태(stock-page-contract) — 이 화면만 쓴다(공유 상태 아님).
 * - 처음 목록을 받고(`load`), 몇 초마다 마지막 ID 뒤의 새 메시지를 묻는다(`start` — 화면 단계의 흉내, 서버는 SSE 후보). 창이 가려져 있으면 묻지 않는다.
 * - 화면을 떠나면 묻기를 멈춘다(부른 컴포넌트가 사라질 때 저절로).
 * - 보내기(`send`): 회원만 · 200자 · 3초에 한 번 — 화면이 먼저 막고(`notice` 에 안내) 서버가 다시 막는다(`429 CHAT_TOO_FAST`). 보낸 것은 목록 끝에 붙인다.
 * @returns 채팅 상태와 동작.
 */
export function useStockChat() {
    const api = useStockApi();
    const { t } = useI18n();
    const { user } = useAuth();

    const messages = ref<StockChatMessage[]>([]);
    const stocks = ref<StockChatStock[]>([]);
    const online = ref(0);
    const status = ref<'loading' | 'ready' | 'error'>('loading');
    const errorMessage = ref('');
    const sending = ref(false);
    /** 입력 줄 아래 안내(너무 빠름 · 보내기 실패) — 몇 초 뒤 지운다 */
    const notice = ref('');

    let lastSentAt = 0;
    let pollTimer: ReturnType<typeof setInterval> | null = null;
    let noticeTimer: ReturnType<typeof setTimeout> | null = null;
    let polling = false;
    let alive = true;

    function append(items: StockChatMessage[]): void {
        if (!items.length) return;
        const seen = new Set(messages.value.map((m) => m.id));
        const fresh = items.filter((m) => !seen.has(m.id));
        if (!fresh.length) return;
        messages.value = [...messages.value, ...fresh].slice(-UtilStock.CHAT_KEEP);
    }

    function showNotice(text: string): void {
        notice.value = text;
        if (noticeTimer) clearTimeout(noticeTimer);
        noticeTimer = setTimeout(() => (notice.value = ''), UtilStock.CHAT_GAP_MS);
    }

    async function load(): Promise<void> {
        status.value = 'loading';
        try {
            const res = await api.chat(null);
            if (!alive) return;
            messages.value = res.items.slice(-UtilStock.CHAT_KEEP);
            stocks.value = res.stocks;
            online.value = res.online;
            status.value = 'ready';
        } catch (e) {
            if (!alive) return;
            errorMessage.value = UtilBoardMessages.of(t, e);
            status.value = 'error';
        }
    }

    async function poll(): Promise<void> {
        if (polling || status.value !== 'ready' || document.hidden) return;
        polling = true;
        try {
            const res = await api.chat(messages.value.at(-1)?.id ?? null);
            if (!alive) return;
            stocks.value = res.stocks;
            online.value = res.online;
            append(res.items);
        } catch {
            // 묻기 실패는 다음 차례에 다시 묻는다(목록은 그대로 둔다)
        } finally {
            polling = false;
        }
    }

    function start(): void {
        stop();
        pollTimer = setInterval(() => void poll(), UtilStock.CHAT_POLL_MS);
    }

    function stop(): void {
        if (pollTimer) clearInterval(pollTimer);
        pollTimer = null;
    }

    /**
     * 보내기 — 성공하면 true(부르는 쪽이 입력을 비운다)
     * @param {string} text - 내용.
     * @param {string} stockKey - 종목 태그 키(없으면 빈 글자).
     * @returns {Promise<boolean>} 보냈는가.
     */
    async function send(text: string, stockKey: string): Promise<boolean> {
        const me = user.value;
        const body = text.trim();
        if (!me || !body || sending.value) return false;
        if (Date.now() - lastSentAt < UtilStock.CHAT_GAP_MS) {
            showNotice(t('stock.chatTooFast'));
            return false;
        }
        sending.value = true;
        try {
            const sent = await api.chatSend({ text: body.slice(0, UtilStock.CHAT_MAX), stockKey: stockKey || null }, { nickname: me.nickname, level: me.level ?? 1 });
            lastSentAt = Date.now();
            append([sent]);
            return true;
        } catch (e) {
            showNotice(e instanceof ApiError && e.code === 'CHAT_TOO_FAST' ? t('stock.chatTooFast') : UtilBoardMessages.of(t, e));
            return false;
        } finally {
            sending.value = false;
        }
    }

    onBeforeUnmount(() => {
        alive = false;
        stop();
        if (noticeTimer) clearTimeout(noticeTimer);
    });

    return { messages, stocks, online, status, errorMessage, sending, notice, load, start, stop, send };
}
