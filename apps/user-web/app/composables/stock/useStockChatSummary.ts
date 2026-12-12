import type { StockChatSummary } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';

/**
 * 모바일 하단 「채팅」 탭의 참여자 수 · 새 메시지 배지(사용자 시안 2026-12-12 「소모임 자리를 채팅으로」, stock-page-contract 「모바일 하단 채팅 탭 요약」) — **공유 상태**(`useState`).
 * 하단 탭(`AppBottomTabs`)이 주기 조회를 시작하고(`start`), 채팅 화면(`useStockChat`)이 본 메시지를 알린다(`markSeen` · `noteOnline`).
 *
 * - 「마지막으로 본 메시지 ID」는 이 브라우저의 localStorage(`UtilStock.CHAT_LAST_SEEN_KEY`)에 문자열 그대로 둔다(큰 수라 숫자로 바꾸지 않는다).
 *   채팅 창이 보이는 동안 채팅 화면이 목록의 마지막 메시지 ID 로 바꾼다.
 * - 처음 방문(저장 값 없음)이면 배지를 숨기고 지금 마지막 메시지 ID 를 기준으로 저장한다 — 들어와 본 적 없는 사람에게 「+99」가 뜨지 않게.
 *   저장 값의 꼴이 틀려 서버가 `newCount: null` 을 주면 같은 식으로 기준을 다시 잡는다.
 * - 주기 조회: 하단 탭이 보이는 모바일 폭(`max-width: 47.99rem`)이고 창이 보일 때만 45초마다. 창이 다시 보이거나 모바일 폭으로 돌아오면 바로 한 번.
 *   여러 곳이 불러도 타이머·요청은 하나(나간 요청이 있으면 그것을 기다린다).
 * - 실패하면 숫자 · 배지만 뺀다(`summary` null · 배지 0) — 탭은 그대로.
 */

/** 모듈 안에 둔다 — 여러 곳이 불러도 같은 순번 · 같은 요청 · 같은 시작 표시를 본다 */
let seq = 0;
let started = false;
let inflight: Promise<void> | null = null;
/** 마지막으로 응답을 받은 시각(ms) — 창 전환이 잦을 때 겹쳐 부르지 않게(서버도 5초 메모리) */
let lastAt = 0;
/** 이 간격 안에 받았으면 「돌아와서 한 번」을 건너뛴다(ms) */
const FRESH_MS = 5000;
const MOBILE_QUERY = '(max-width: 47.99rem)';

function readSeen(): string | null {
    try {
        return window.localStorage.getItem(UtilStock.CHAT_LAST_SEEN_KEY) || null;
    } catch {
        return null;
    }
}

function writeSeen(id: string): void {
    try {
        if (window.localStorage.getItem(UtilStock.CHAT_LAST_SEEN_KEY) !== id) window.localStorage.setItem(UtilStock.CHAT_LAST_SEEN_KEY, id);
    } catch {
        // 저장이 막힌 브라우저 — 배지 기준을 남기지 못할 뿐이다
    }
}

export function useStockChatSummary() {
    const api = useStockApi();

    /** 마지막 요약 — 아직 모르거나 실패했으면 null(숫자 줄을 숨긴다) */
    const summary = useState<StockChatSummary | null>('stock-chat-summary', () => null);
    /** 마지막으로 본 뒤 새 메시지 수(서버 상한 100) — 0 이면 배지를 숨긴다 */
    const unread = useState<number>('stock-chat-unread', () => 0);

    /** 참여자 수 — 모르면 null */
    const online = computed(() => summary.value?.online ?? null);
    /** 배지 글자의 숫자 — 99 를 넘으면 99(화면이 「+99」), 0 이면 배지 없음 */
    const badge = computed(() => Math.min(unread.value, UtilStock.CHAT_BADGE_MAX));
    /** 새 메시지가 99 개를 넘는다(스크린리더 「99+」) */
    const badgeOver = computed(() => unread.value > UtilStock.CHAT_BADGE_MAX);

    /** 요약을 묻는다 — 나간 요청이 있으면 그것을 기다린다. 묻는 사이 채팅 화면이 본 것을 알렸으면(`markSeen`) 늦은 응답의 새 메시지 수는 버린다 */
    function refresh(): Promise<void> {
        if (inflight) return inflight;
        const mine = ++seq;
        const seen = readSeen();
        inflight = (async () => {
            try {
                const res = await api.chatSummary(seen);
                lastAt = Date.now();
                summary.value = res;
                if (mine !== seq) return;
                if (seen === null || res.newCount === null) {
                    // 처음 방문이거나 저장 값이 틀림 — 지금 마지막 메시지를 기준으로 두고 배지는 숨긴다
                    if (res.lastMessageId) writeSeen(res.lastMessageId);
                    unread.value = 0;
                } else {
                    unread.value = res.lastMessageId === null ? 0 : res.newCount;
                }
            } catch {
                summary.value = null;
                if (mine === seq) unread.value = 0;
            } finally {
                inflight = null;
            }
        })();
        return inflight;
    }

    /** 채팅 창에서 이 메시지까지 봤다 — 기준을 옮기고 배지를 지운다(이미 나간 조회의 새 메시지 수도 버린다) */
    function markSeen(id: string): void {
        writeSeen(id);
        seq++;
        unread.value = 0;
    }

    /** 이 브라우저가 마지막으로 본 메시지 ID(저장 값 그대로) — 없으면 null. 채팅 화면이 들어올 때 「새 메시지」 선의 기준으로 한 번 읽는다 */
    function seenId(): string | null {
        return readSeen();
    }

    /** 채팅 창이 실시간으로 받은 참여자 수 — 요약을 이미 받았을 때만 숫자를 맞춘다 */
    function noteOnline(count: number): void {
        if (summary.value && summary.value.online !== count) summary.value = { ...summary.value, online: count };
    }

    /**
     * 주기 조회를 시작한다 — 하단 탭이 뜰 때 한 번 부른다(이미 시작돼 있으면 아무 일도 하지 않는다). 부른 쪽이 사라지면 스스로 멈춘다.
     * @param {() => boolean} enabled - 채팅 탭이 있는가(지금은 늘 있음 — 사용자 2026-12-12 「기본으로 보이게」).
     */
    function start(enabled: () => boolean): void {
        if (started || typeof document === 'undefined') return;
        started = true;

        const mobile = window.matchMedia(MOBILE_QUERY);
        let timer: ReturnType<typeof setInterval> | null = null;
        const stop = (): void => {
            if (timer !== null) clearInterval(timer);
            timer = null;
        };
        /** 하단 탭이 보이는 모바일 폭 · 창이 보임 · 채팅 탭 있음 — 이때만 묻는다 */
        const shown = (): boolean => enabled() && mobile.matches && document.visibilityState === 'visible';
        const run = (): void => {
            stop();
            if (!shown()) return;
            if (Date.now() - lastAt >= FRESH_MS) void refresh();
            timer = setInterval(() => {
                if (shown()) void refresh();
            }, UtilStock.CHAT_SUMMARY_POLL_MS);
        };

        document.addEventListener('visibilitychange', run);
        mobile.addEventListener('change', run);
        const unwatch = watch(enabled, run, { immediate: true });

        onScopeDispose(() => {
            stop();
            unwatch();
            document.removeEventListener('visibilitychange', run);
            mobile.removeEventListener('change', run);
            started = false;
        });
    }

    return { online, badge, badgeOver, refresh, markSeen, seenId, noteOnline, start };
}
