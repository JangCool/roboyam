import type {
    StockChat,
    StockChatDeleted,
    StockChatEvent,
    StockChatHiddenBy,
    StockChatKickMinutes,
    StockChatMessage,
    StockChatQuote,
    StockChatRestrictResult,
    StockChatRestriction,
    StockChatRestrictionKind,
    StockChatSendRequest,
    StockChatSettings,
    StockChatStock,
    StockChatSubscription,
} from '~/composables/stock/api/useStockApi.types';
import type { StockChatAttachment, StockChatConnection, StockChatLine } from '~/composables/stock/useStockChat.types';
import { ApiError } from '~/composables/common/useApiClient';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilPostMessages from '~/utils/util-post-messages';
import UtilStock from '~/utils/util-stock';
import UtilStockChat from '~/utils/util-stock-chat';
import UtilStockMessages from '~/utils/util-stock-messages';

/** 입력 줄 아래 안내가 보이는 시간(ms) */
const NOTICE_MS = 4000;

type ImageProblem = 'FORMAT' | 'SIZE' | 'DIMENSION' | 'DECODE';
type PreparedImage = { ok: true; blob: Blob; width: number; height: number } | { ok: false; reason: ImageProblem };

/**
 * 붙여 넣은 이미지를 올릴 수 있게 손본다 — 형식(첫 바이트 서명: PNG·JPEG·WebP) · 5MB · 디코드해 가로·세로 8,000px · 2,500만 화소를 보고,
 * 긴 변이 2,048px 를 넘으면 canvas 로 줄인다(형식 유지 — 브라우저가 그 형식으로 못 만들면 브라우저가 고른 형식).
 * @param {Blob} file - 클립보드 파일.
 * @returns {Promise<PreparedImage>} 올릴 그림과 크기, 또는 막은 까닭.
 */
async function prepareImage(file: Blob): Promise<PreparedImage> {
    if (file.size > UtilStock.CHAT_IMAGE_MAX_BYTES) return { ok: false, reason: 'SIZE' };
    const mime = UtilStockChat.imageMime(new Uint8Array(await file.slice(0, 16).arrayBuffer()));
    if (!mime) return { ok: false, reason: 'FORMAT' };
    const url = URL.createObjectURL(file);
    try {
        const img = new Image();
        img.src = url;
        try {
            await img.decode();
        } catch {
            return { ok: false, reason: 'DECODE' };
        }
        const width = img.naturalWidth;
        const height = img.naturalHeight;
        if (!UtilStockChat.withinPixels(width, height, UtilStock.CHAT_IMAGE_MAX_SIDE, UtilStock.CHAT_IMAGE_MAX_PIXELS)) return { ok: false, reason: 'DIMENSION' };
        const fit = UtilStockChat.fit(width, height, UtilStock.CHAT_IMAGE_RESIZE_SIDE);
        if (fit.width === width && fit.height === height) return { ok: true, blob: file, width, height };
        const canvas = document.createElement('canvas');
        canvas.width = fit.width;
        canvas.height = fit.height;
        const ctx = canvas.getContext('2d');
        if (!ctx) return { ok: false, reason: 'DECODE' };
        ctx.imageSmoothingQuality = 'high';
        ctx.drawImage(img, 0, 0, fit.width, fit.height);
        const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, mime, mime === 'image/png' ? undefined : 0.9));
        if (!blob) return { ok: false, reason: 'DECODE' };
        return { ok: true, blob, width: fit.width, height: fit.height };
    } finally {
        URL.revokeObjectURL(url);
    }
}

/** setTimeout 이 한 번에 기다릴 수 있는 가장 긴 시간(ms, 약 24.8일) — 넘으면 그때 다시 잰다 */
const TIMER_MAX_MS = 2_147_000_000;

/**
 * 보내기 · 이미지 403 `CHAT_RESTRICTED` 의 오류 본문 최상위 `chatRestriction`(`{kind, until}`) — 모양이 틀리면 null.
 * @param {ApiError} e - 서버 오류.
 * @returns {StockChatRestriction | null} 걸린 제한.
 */
function restrictionOf(e: ApiError): StockChatRestriction | null {
    const raw = e.extras?.chatRestriction;
    if (!raw || typeof raw !== 'object') return null;
    const { kind, until } = raw as { kind?: unknown; until?: unknown };
    if (kind !== 'KICK' && kind !== 'BAN') return null;
    return { kind, until: typeof until === 'string' ? until : null };
}

/** 비회원 브라우저 ID — 12자 [a-z0-9] */
function randomGuestId(): string {
    const chars = 'abcdefghijklmnopqrstuvwxyz0123456789';
    const bytes = new Uint8Array(12);
    crypto.getRandomValues(bytes);
    return Array.from(bytes, (b) => chars[b % chars.length]).join('');
}

/**
 * 주식 페이지 실시간 채팅 상태(stock-page-contract 3차) — 이 화면만 쓴다(공유 상태 아님). 방은 하나뿐이다.
 * - 첫 조회(`load`) 뒤 실시간 구독(`start` — 서버 SSE 후보, 지금은 목업이 타이머로 흉내). 끊기면 「다시 연결 중」으로 두고 잠시 뒤 다시 붙는다.
 *   창이 가려지면 구독을 끊고, 돌아오면 다시 붙어 마지막 ID 뒤의 빠진 것을 받는다(`chatAfter` — ID 로 중복을 거른다). 화면을 떠나면 저절로 멈춘다.
 * - 위로 끝까지 올리면 이전 한 쪽(`loadOlder` — 가장 오래된 ID 앞, `before`).
 * - 보내기(`send`): 보이는 글자 200자 · 링크 금지 · 회원 3초 / 비회원 10초에 한 번 — 화면이 먼저 막고(`notice`) 서버가 다시 막는다.
 *   보낸 줄은 바로 「보내는 중」으로 붙고, 실패하면 그 줄에 「실패 · 다시 보내기」(`resend`). 비회원은 처음 한 번 자동입력 방지 토큰을 싣는다(통과하면 1시간 묻지 않음).
 * - 이미지(회원만): 붙여 넣으면 검사·줄이기 뒤 올리고(`attachImage`) 입력 줄 위 미리 보기로 붙었다가 보낼 때 함께 간다. 한도는 채팅 설정(`imageLimit`).
 * - 가린 메시지(`hidden` 이벤트 · `after` 의 `hiddenIds`)는 그 줄을 가린 줄로 바꾼다 — `hiddenBy` AUTHOR 「삭제된 메시지」 · STAFF(또는 없음) 「운영자가 가린 메시지」.
 * - 메시지 삭제(stock-page-contract 「채팅 메시지 삭제」 — `remove`): 성공하면 그 줄을 바로 가린다(SSE 를 기다리지 않음). 확인 · 오류 알림은 카드가 한다.
 * - 강퇴 · 차단(stock-page-contract 「채팅 강퇴·차단」): 첫 조회 `me` · SSE `restricted`·`unrestricted` · 보내기 · 이미지 403 `CHAT_RESTRICTED` 로 내 제한을 알고,
 *   강퇴는 끝 시각이 지나면 스스로 푼다(SSE 가 오지 않는다). 막혀 있으면 보내기 · 이미지를 화면이 먼저 막는다. 제한 걸기(`restrict`)와 함께 채팅 카드에 문맥으로 넘긴다.
 * - 채팅 스티커(stock-chat-sticker-contract — `createStockChatStickers`): 첫 조회 때 상품 · 위 띠를 받고, SSE 로 막 온 스티커 메시지는 띠 + 팡, 빠진 것 받기는 띠만,
 *   가린 메시지는 띠 · 팡에서 뺀다. 보내기 · 순위는 채팅 카드가 문맥(`useStockChatStickers`)으로 부른다.
 * @returns 채팅 상태와 동작.
 */
export function useStockChat() {
    const api = useStockApi();
    const { t } = useI18n();
    const { user } = useAuth();

    const messages = ref<StockChatLine[]>([]);
    const stocks = ref<StockChatStock[]>([]);
    const online = ref(0);
    /** 속보·외신 글이 막 올라온 횟수(SSE `breaking`) — 화면이 지켜보다 속보 목록을 바로 다시 받는다(사용자 2026-12-16 「즉시 뜨게」) */
    const breakingSignal = ref(0);
    const status = ref<'loading' | 'ready' | 'error'>('loading');
    const errorMessage = ref('');
    const connection = ref<StockChatConnection>('reconnecting');
    /** 더 이전 메시지가 있다 */
    const hasMore = ref(false);
    const loadingOlder = ref(false);
    const settings = ref<StockChatSettings | null>(null);
    const sending = ref(false);
    /** 입력 줄 아래 안내(너무 빠름 · 링크 · 보내기 실패 · 이미지) — 몇 초 뒤 지운다 */
    const notice = ref('');
    /** 입력 줄 위에 붙은 이미지 */
    const attachment = ref<StockChatAttachment | null>(null);
    /** 입력 줄 위에 붙은 인용(「채팅에 인용」 — 글 · 공시 하나). 보내면 비운다 */
    const quote = ref<StockChatQuote | null>(null);
    /** 붙인 인용의 참조 글자 그대로(`post:…` · `event:…` · `night` …) — 보낼 때 이것을 서버에 다시 준다(인용의 `ref` 칸은 종류마다 꼴이 달라 되만들 수 없다) */
    let quoteRef: string | null = null;
    /** 비회원 자동입력 방지 통과 끝 시각(ms) */
    const guestVerifiedUntil = ref(0);
    /** 비회원 브라우저 ID(localStorage) */
    const guestId = ref('');
    /** 지금 걸린 내 쓰기 제한(강퇴 · 차단) — 없으면 null. 강퇴는 끝 시각에 저절로 null */
    const restriction = ref<StockChatRestriction | null>(null);
    /** 강퇴할 수 있다(운영진 · 주식 게시판 스텝) · 영구 차단할 수 있다(운영진만) */
    const canKick = ref(false);
    const canBan = ref(false);
    /** 남의 메시지도 시간과 상관없이 지울 수 있다(운영진) */
    const canDeleteAny = ref(false);
    let restrictionTimer: ReturnType<typeof setTimeout> | null = null;
    /** 채팅 스티커(stock-chat-sticker-contract) — 상품 · 위 띠 · 팡 · 보내기. 아래 채팅 카드에 문맥으로 넘긴다 */
    const stickers = createStockChatStickers({
        insert: (message) => upsert([message]),
        restricted: () => !!restriction.value,
        onRestricted: (e) => {
            const r = restrictionOf(e);
            if (r) applyRestriction(r);
        },
    });

    /** 비회원도 쓸 수 있다(채팅 설정) */
    const guestWrite = computed(() => settings.value?.guestWriteEnabled ?? false);
    /** 비회원 표시 4자 */
    const guestCode = computed(() => UtilStockChat.guestCode(guestId.value));
    /** 서버 조회·실시간 연결에 넘길 비회원 ID — 회원이면 null(서버는 세션으로 `mine` 을 안다) */
    function guestQuery(): string | null {
        return user.value ? null : guestId.value || null;
    }
    /** 비회원 — 보내기 전에 자동입력 방지를 (다시) 거쳐야 한다. 끝 시각은 받은 값이 바뀔 때 다시 보고, 그사이 지나면 서버가 `CAPTCHA_REQUIRED` 로 알려 준다 */
    const needCaptcha = computed(() => !user.value && guestVerifiedUntil.value <= Date.now());

    let lastSentAt = 0;
    /** 이 화면에서 아는 내 이미지 올린 시각(ms) — 채팅 설정의 `imageUsedAt` + 이번에 올린 것 */
    let imageUsedAt: number[] = [];
    /** 남겨 두는 줄 수 — 이전 메시지를 불러오면 그만큼 늘린다(보던 것을 버리지 않게) */
    let keep = UtilStock.CHAT_KEEP;
    let localSeq = 0;
    let attachSeq = 0;
    /** 보내는 중·실패한 줄의 요청(다시 보내기) */
    const pending = new Map<string, StockChatSendRequest>();
    let subscription: StockChatSubscription | null = null;
    /** 채팅 창이 화면에 보이는지 — 보이는 동안만 접속 수에 든다(사용자 2026-12-12 「채팅방 참여할 때만 세야지」, 가젯 미리 보기는 받기만) */
    let active = false;
    /** `active` 의 반응형 짝 — 하단 「채팅」 탭 요약에 본 메시지를 알릴 때 본다 */
    const shown = ref(false);
    /**
     * 채팅 창에 들어올 때(보이기 시작할 때) 읽은 「마지막으로 본 메시지 ID」 — 목록의 「새 메시지」 빨간 선 기준(사용자 시안 확정 2026-12-12 Slack 느낌).
     * 들어온 뒤 「본 것」으로 바뀌는 저장 값과 따로 둬 선이 움직이지 않게 한다. 처음 방문(저장 값 없음)이면 null — 선 없음
     */
    const seenAtEntry = ref<string | null>(null);
    let reconnectTimer: ReturnType<typeof setTimeout> | null = null;
    let noticeTimer: ReturnType<typeof setTimeout> | null = null;
    let started = false;
    let catchingUp = false;
    let alive = true;

    function showNotice(text: string): void {
        notice.value = text;
        if (noticeTimer) clearTimeout(noticeTimer);
        noticeTimer = setTimeout(() => (notice.value = ''), NOTICE_MS);
    }

    function ensureGuestId(): void {
        if (guestId.value || !import.meta.client) return;
        try {
            const stored = window.localStorage.getItem(UtilStock.CHAT_GUEST_ID_KEY) ?? '';
            if (/^[a-z0-9]{12}$/.test(stored)) {
                guestId.value = stored;
                return;
            }
            const made = randomGuestId();
            window.localStorage.setItem(UtilStock.CHAT_GUEST_ID_KEY, made);
            guestId.value = made;
        } catch {
            // 저장이 막힌 브라우저 — 이 화면 동안만 같은 ID
            guestId.value = randomGuestId();
        }
    }

    /** 받은 메시지를 넣는다 — 같은 ID 는 새 값으로 바꾸고, 보내는 중·실패한 내 줄은 늘 맨 아래 */
    function upsert(items: StockChatMessage[]): void {
        if (!items.length) return;
        const next = [...messages.value];
        const index = new Map(next.map((m, i) => [m.id, i]));
        for (const item of items) {
            const at = index.get(item.id);
            if (at !== undefined) next[at] = item;
            else {
                index.set(item.id, next.length);
                next.push(item);
            }
        }
        let merged: StockChatLine[] = [...next.filter((m) => !m.state), ...next.filter((m) => m.state)];
        if (merged.length > keep) {
            merged = merged.slice(-keep);
            hasMore.value = true;
        }
        messages.value = merged;
    }

    /**
     * 줄을 가린다 — 가린 쪽은 `hiddenBy`(ID → AUTHOR · STAFF)에서 찾고, 없거나 모르는 값이면 STAFF(서버 버전이 섞였을 때).
     * 이미 가린 줄도 가린 쪽이 다르면 고친다(삭제 응답 · 알림이 늦게 와도 서버 값을 따른다).
     * @param {string[]} ids - 가릴 메시지 ID.
     * @param {Partial<Record<string, StockChatHiddenBy | null>>} hiddenBy - ID → 가린 쪽.
     */
    function hide(ids: string[], hiddenBy: Partial<Record<string, StockChatHiddenBy | null>> = {}): void {
        if (!ids.length) return;
        // 가린 스티커 메시지는 위 띠 · 팡 대기열에서 바로 뺀다
        stickers.drop(ids);
        const by = new Map<string, StockChatHiddenBy>(ids.map((id) => [id, hiddenBy[id] === 'AUTHOR' ? 'AUTHOR' : 'STAFF']));
        if (!messages.value.some((m) => by.has(m.id) && (!m.hidden || m.hiddenBy !== by.get(m.id)))) return;
        // 아바타도 비운다 — 서버가 가린 메시지의 `avatarUrl`·`avatarStillUrl` 을 null 로 주는 것과 같게
        messages.value = messages.value.map((m) => {
            const next = by.get(m.id);
            if (!next || m.state || (m.hidden && m.hiddenBy === next)) return m;
            return { ...m, hidden: true, hiddenBy: next, html: '', text: '', image: null, quote: null, avatarUrl: null, avatarStillUrl: null };
        });
    }

    function setState(localId: string, state: 'sending' | 'failed'): void {
        messages.value = messages.value.map((m) => (m.id === localId ? { ...m, state } : m));
    }

    /** 보낸 줄을 서버 메시지로 — 실시간 이벤트로 먼저 왔으면 내 줄만 뺀다 */
    function settle(localId: string, sent: StockChatMessage): void {
        const arrived = messages.value.some((m) => m.id === sent.id);
        messages.value = arrived ? messages.value.filter((m) => m.id !== localId) : messages.value.map((m) => (m.id === localId ? sent : m));
    }

    /** 서버에서 받은 줄 중 마지막 ID */
    function lastServerId(): string | null {
        for (let i = messages.value.length - 1; i >= 0; i--) if (!messages.value[i]!.state) return messages.value[i]!.id;
        return null;
    }

    function applySettings(s: StockChatSettings): void {
        settings.value = s;
        guestVerifiedUntil.value = s.guestVerifiedUntil ? Date.parse(s.guestVerifiedUntil) : 0;
        imageUsedAt = s.imageUsedAt.map((at) => Date.parse(at));
    }

    /**
     * 내 쓰기 제한을 바꾼다 — 강퇴는 끝 시각이 이미 지났으면 바로 풀고, 아니면 그때 스스로 푼다(기간이 지나 풀릴 때는 SSE 가 오지 않는다).
     * 영구 차단 · 끝 시각을 못 읽는 값은 다음 알림(SSE · 첫 조회)까지 그대로 둔다.
     * @param {StockChatRestriction | null} next - 새 제한(없으면 null).
     */
    function applyRestriction(next: StockChatRestriction | null): void {
        if (restrictionTimer) clearTimeout(restrictionTimer);
        restrictionTimer = null;
        const until = next?.kind === 'KICK' && next.until ? Date.parse(next.until) : Number.NaN;
        if (Number.isFinite(until)) {
            const left = until - Date.now();
            if (left <= 0) {
                restriction.value = null;
                return;
            }
            if (import.meta.client) restrictionTimer = setTimeout(() => alive && applyRestriction(restriction.value), Math.min(left + 250, TIMER_MAX_MS));
        }
        restriction.value = next;
    }

    function applyFirst(res: StockChat): void {
        messages.value = [...res.items, ...messages.value.filter((m) => m.state)];
        keep = UtilStock.CHAT_KEEP;
        stocks.value = res.stocks;
        online.value = res.online;
        hasMore.value = res.hasMore;
        applySettings(res.settings);
        canKick.value = res.me?.canKick ?? false;
        canBan.value = res.me?.canBan ?? false;
        canDeleteAny.value = res.me?.canDeleteAny ?? false;
        applyRestriction(res.me?.restriction ?? null);
    }

    async function load(): Promise<void> {
        status.value = 'loading';
        ensureGuestId();
        // 스티커 상품 · 위 띠는 따로 받는다(실패해도 채팅은 그대로 — 단추 · 띠만 숨는다)
        void stickers.load();
        try {
            const res = await api.chat(guestQuery());
            if (!alive) return;
            applyFirst(res);
            status.value = 'ready';
        } catch (e) {
            if (!alive) return;
            errorMessage.value = UtilBoardMessages.of(t, e);
            status.value = 'error';
        }
    }

    /** 이전 메시지 한 쪽 — 위로 끝까지 올렸을 때(보던 위치는 카드가 지킨다) */
    async function loadOlder(): Promise<void> {
        const first = messages.value.find((m) => !m.state);
        if (loadingOlder.value || !hasMore.value || !first || status.value !== 'ready') return;
        loadingOlder.value = true;
        try {
            const res = await api.chatBefore(first.id, guestQuery());
            if (!alive) return;
            const have = new Set(messages.value.map((m) => m.id));
            const older = res.items.filter((m) => !have.has(m.id));
            keep += older.length;
            messages.value = [...older, ...messages.value];
            hasMore.value = res.hasMore;
        } catch (e) {
            if (alive) showNotice(UtilBoardMessages.of(t, e));
        } finally {
            loadingOlder.value = false;
        }
    }

    // ── 실시간(SSE 흉내) ──

    /** 다시 붙었을 때 빠진 것 — 너무 많으면 첫 조회를 다시 */
    async function catchUp(): Promise<void> {
        const last = lastServerId();
        if (!last || status.value !== 'ready' || catchingUp) return;
        catchingUp = true;
        try {
            const res = await api.chatAfter(last, guestQuery());
            if (!alive) return;
            if (res.hasMore) {
                const first = await api.chat(guestQuery());
                if (alive) {
                    applyFirst(first);
                    void stickers.loadPinned();
                }
                return;
            }
            upsert(res.items);
            // 끊긴 동안 온 스티커 — 위 띠에만(팡은 실시간으로 막 온 것에만)
            for (const m of res.items) stickers.arrived(m, false);
            hide(res.hiddenIds, res.hiddenBy);
        } catch {
            // 다음에 붙을 때 다시 받는다
        } finally {
            catchingUp = false;
        }
    }

    function onEvent(event: StockChatEvent): void {
        if (!alive) return;
        switch (event.type) {
            case 'message':
                upsert([event.message]);
                // 스티커 메시지 — 위 띠 앞에 더하고 팡(같은 ID 는 한 번)
                stickers.arrived(event.message, true);
                break;
            case 'hidden':
                hide([event.id], { [event.id]: event.hiddenBy });
                break;
            case 'online':
                online.value = event.online;
                break;
            case 'restricted':
                applyRestriction(event.restriction ?? null);
                break;
            case 'unrestricted':
                applyRestriction(null);
                break;
            case 'breaking':
                breakingSignal.value++;
                break;
        }
    }

    function disconnect(): void {
        if (reconnectTimer) clearTimeout(reconnectTimer);
        reconnectTimer = null;
        subscription?.close();
        subscription = null;
    }

    function connect(): void {
        disconnect();
        if (!started || !alive || document.hidden) return;
        connection.value = 'reconnecting';
        subscription = api.chatSubscribe({
            open: () => {
                void catchUp().then(() => {
                    if (alive && subscription) connection.value = 'connected';
                });
            },
            event: onEvent,
            error: () => {
                if (!alive) return;
                connection.value = 'reconnecting';
                subscription?.close();
                subscription = null;
                if (reconnectTimer) clearTimeout(reconnectTimer);
                reconnectTimer = setTimeout(connect, UtilStock.CHAT_RECONNECT_MS);
            },
        }, guestQuery(), active);
    }

    /** 채팅 창이 보이기 시작함(참여) · 가려짐(받기만) — 연결은 그대로 두고 접속 수에만 넣고 뺀다 */
    function setActive(value: boolean): void {
        if (active === value) return;
        active = value;
        // 「본 것」 저장(아래 watch — 다음 틱)보다 먼저 읽는다 — 들어오기 전의 기준
        if (value) seenAtEntry.value = chatSummary.seenId();
        shown.value = value;
        subscription?.setActive(value);
    }

    /**
     * 하단 「채팅」 탭(모바일) 새 메시지 배지의 기준 — 채팅 창이 보이는 동안 목록의 마지막 메시지 ID 를 「본 것」으로 저장하고(이 브라우저 localStorage),
     * 실시간으로 받은 참여자 수도 탭 숫자에 맞춘다. 가젯 미리 보기(받기만)는 본 것으로 치지 않는다
     */
    const chatSummary = useStockChatSummary();
    watch(
        [shown, () => lastServerId(), () => (connection.value === 'connected' ? online.value : null)],
        ([on, last, count]) => {
            if (!on) return;
            if (last) chatSummary.markSeen(last);
            if (count !== null) chatSummary.noteOnline(count);
        },
    );

    /** 창이 가려지면 끊고, 돌아오면 다시 붙어 빠진 것을 받는다 */
    function onVisibility(): void {
        if (document.hidden) disconnect();
        else if (started) connect();
    }

    function start(): void {
        if (started || !import.meta.client) return;
        started = true;
        document.addEventListener('visibilitychange', onVisibility);
        connect();
    }

    function stop(): void {
        started = false;
        if (import.meta.client) document.removeEventListener('visibilitychange', onVisibility);
        disconnect();
    }

    // ── 보내기 ──

    function gapMs(): number {
        return user.value ? UtilStock.CHAT_GAP_MS : UtilStock.CHAT_GUEST_GAP_MS;
    }

    function tooFast(): boolean {
        const gap = gapMs();
        if (Date.now() - lastSentAt >= gap) return false;
        showNotice(t('stock.chatTooFast', { sec: gap / 1000 }));
        return true;
    }

    async function deliver(localId: string): Promise<void> {
        const request = pending.get(localId);
        if (!request) return;
        sending.value = true;
        setState(localId, 'sending');
        try {
            const res = await api.chatSend({ ...request });
            if (!alive) return;
            lastSentAt = Date.now();
            pending.delete(localId);
            if (res.guestVerifiedUntil) guestVerifiedUntil.value = Date.parse(res.guestVerifiedUntil);
            settle(localId, res.message);
        } catch (e) {
            if (!alive) return;
            if (e instanceof ApiError && e.code === 'CAPTCHA_REQUIRED') guestVerifiedUntil.value = 0;
            if (e instanceof ApiError && e.code === 'CHAT_RESTRICTED') {
                const r = restrictionOf(e);
                if (r) applyRestriction(r);
            }
            setState(localId, 'failed');
            showNotice(e instanceof ApiError && e.code === 'CHAT_TOO_FAST' ? t('stock.chatTooFast', { sec: gapMs() / 1000 }) : UtilBoardMessages.of(t, e));
        } finally {
            sending.value = false;
        }
    }

    /**
     * 보내기 — 화면 규칙을 통과하면 「보내는 중」 줄을 붙이고 true(부르는 쪽이 입력을 비운다). 막히면 안내를 띄우고 false.
     * @param {string} html - 입력 칸 HTML(여기서 허용 목록으로 다시 정리한다).
     * @param {string} stockKey - 종목 태그 키(없으면 빈 글자).
     * @param {string} captchaToken - 비회원 자동입력 방지 토큰(필요 없으면 빈 글자).
     * @param {StockChatStock | null} picked - 고른 종목(보내는 중 줄의 칩 — 지금 태그 목록에 없는 종목일 때). 서버 응답이 오면 그 값으로 바뀐다.
     * @returns {Promise<boolean>} 보내기 시작했는가.
     */
    async function send(html: string, stockKey: string, captchaToken: string, picked: StockChatStock | null = null): Promise<boolean> {
        if (sending.value || status.value !== 'ready' || restriction.value) return false;
        const me = user.value;
        if (!me && !guestWrite.value) return false;
        const runs = UtilStockChat.runs(html);
        const text = UtilStockChat.plain(runs);
        const att = attachment.value;
        if (att?.state === 'uploading') {
            showNotice(t('stock.chatImageUploading'));
            return false;
        }
        const image = att?.state === 'ready' ? att.image : null;
        const q = quote.value;
        if (!text && !image && !q) return false;
        if (UtilStockChat.length(text) > UtilStock.CHAT_MAX) {
            showNotice(t('stock.chatTooLong', { max: UtilStock.CHAT_MAX }));
            return false;
        }
        if (UtilStockChat.hasLink(text)) {
            showNotice(t('stock.chatLink'));
            return false;
        }
        if (tooFast()) return false;
        const askCaptcha = !me && needCaptcha.value;
        if (askCaptcha && !captchaToken) {
            showNotice(UtilPostMessages.guestCaptcha(t, 'PENDING'));
            return false;
        }
        const request: StockChatSendRequest = {
            html: UtilStockChat.toHtml(runs),
            stockKey: stockKey || null,
            imageId: image?.id ?? null,
            guestId: me ? null : guestId.value,
            captchaToken: askCaptcha ? captchaToken : null,
            quote: q ? quoteRef : null,
        };
        localSeq++;
        const localId = `local-${localSeq}`;
        // 보내는 동안 이름 줄 아바타 — 서버가 준 내 지난 메시지의 것(없으면 서버 값이 올 때까지 비운다)
        const myLast = me ? messages.value.findLast((m) => m.mine && !m.state && !m.hidden && !!m.avatarUrl) : undefined;
        const line: StockChatLine = {
            id: localId,
            nickname: me?.nickname ?? '',
            level: me ? (me.level ?? 1) : null,
            guestCode: me ? null : guestCode.value,
            avatarUrl: myLast?.avatarUrl ?? null,
            avatarStillUrl: myLast?.avatarStillUrl ?? null,
            stock: stockKey ? (stocks.value.find((s) => s.key === stockKey) ?? (picked?.key === stockKey ? picked : null)) : null,
            html: request.html,
            text,
            image: image ? { url: image.url, width: image.width, height: image.height } : null,
            createdAt: new Date().toISOString(),
            mine: true,
            hidden: false,
            quote: q,
            state: 'sending',
        };
        messages.value = [...messages.value, line];
        pending.set(localId, request);
        if (att) {
            URL.revokeObjectURL(att.previewUrl);
            attachment.value = null;
        }
        quote.value = null;
        void deliver(localId);
        return true;
    }

    /**
     * 실패한 줄 다시 보내기 — 비회원 자동입력 방지가 다시 필요하면 새 토큰을 싣는다.
     * @param {string} localId - 그 줄 ID.
     * @param {string} captchaToken - 새 토큰(필요 없으면 빈 글자).
     */
    async function resend(localId: string, captchaToken: string): Promise<void> {
        const request = pending.get(localId);
        if (!request || sending.value || restriction.value || tooFast()) return;
        if (!user.value && needCaptcha.value) {
            if (!captchaToken) {
                showNotice(UtilPostMessages.guestCaptcha(t, 'PENDING'));
                return;
            }
            request.captchaToken = captchaToken;
        } else request.captchaToken = null;
        await deliver(localId);
    }

    // ── 이미지(회원) ──

    function imageProblem(reason: ImageProblem): string {
        if (reason === 'FORMAT') return t('stock.chatImageFormat');
        if (reason === 'SIZE') return t('stock.chatImageTooBig', { mb: UtilStock.CHAT_IMAGE_MAX_BYTES / 1024 / 1024 });
        if (reason === 'DIMENSION') return t('stock.chatImageTooLarge', { side: UtilStock.CHAT_IMAGE_MAX_SIDE.toLocaleString('en-US'), mp: (UtilStock.CHAT_IMAGE_MAX_PIXELS / 10_000).toLocaleString('en-US'), megapixels: UtilStock.CHAT_IMAGE_MAX_PIXELS / 1_000_000 });
        return t('stock.chatImageBroken');
    }

    /**
     * 붙여 넣은 이미지 올리기 — 검사 · 줄이기 · 한도 확인 뒤 올려 입력 줄 위에 붙인다.
     * @param {File} file - 클립보드 파일.
     */
    async function attachImage(file: File): Promise<void> {
        if (!user.value) {
            showNotice(t('stock.chatImageLogin'));
            return;
        }
        if (restriction.value) return;
        if (attachment.value) {
            showNotice(t('stock.chatImageOne'));
            return;
        }
        const limit = settings.value?.imageLimit;
        const wait = limit ? UtilStockChat.imageWaitMs(imageUsedAt, limit, Date.now()) : 0;
        if (limit && wait > 0) {
            showNotice(UtilStockMessages.chatImageLimit(t, limit.windowMinutes, limit.count, wait));
            return;
        }
        attachSeq++;
        const my = attachSeq;
        const prepared = await prepareImage(file);
        if (!alive || my !== attachSeq) return;
        if (!prepared.ok) {
            showNotice(imageProblem(prepared.reason));
            return;
        }
        const previewUrl = URL.createObjectURL(prepared.blob);
        attachment.value = { state: 'uploading', previewUrl };
        try {
            const image = await api.chatImage(prepared.blob);
            if (!alive || my !== attachSeq) return;
            imageUsedAt.push(Date.now());
            attachment.value = { state: 'ready', previewUrl, image };
        } catch (e) {
            if (!alive || my !== attachSeq) return;
            URL.revokeObjectURL(previewUrl);
            attachment.value = null;
            const restricted = e instanceof ApiError && e.code === 'CHAT_RESTRICTED' ? restrictionOf(e) : null;
            if (restricted) {
                applyRestriction(restricted);
                showNotice(UtilBoardMessages.of(t, e));
            } else if (e instanceof ApiError && e.code === 'CHAT_IMAGE_LIMIT' && limit) showNotice(UtilStockMessages.chatImageLimit(t, limit.windowMinutes, limit.count, (e.retryAfterSeconds ?? 60) * 1000));
            else showNotice(t('stock.chatImageFailed'));
        }
    }

    /**
     * 「채팅에 인용」 — 참조(`post:글ID` · `dart:접수번호`)를 서버에서 확인해 입력 줄 위에 붙인다. 못 찾으면 안내만.
     * @param {string} ref - 인용 참조.
     * @returns {Promise<boolean>} 붙였는가.
     */
    async function attachQuote(ref: string): Promise<boolean> {
        try {
            const q = await api.chatQuote(ref);
            if (!alive) return false;
            quote.value = q;
            quoteRef = ref.trim();
            return true;
        } catch (e) {
            if (alive) showNotice(UtilBoardMessages.of(t, e));
            return false;
        }
    }

    /** 인용 빼기 */
    function removeQuote(): void {
        quote.value = null;
        quoteRef = null;
    }

    /** 붙인 이미지 빼기(올리는 중이면 그 결과도 버린다) */
    function removeImage(): void {
        attachSeq++;
        const att = attachment.value;
        if (att) URL.revokeObjectURL(att.previewUrl);
        attachment.value = null;
    }

    // ── 강퇴 · 차단(운영진 · 주식 게시판 스텝) ──

    /**
     * 그 메시지를 쓴 사람의 채팅 쓰기를 막는다 — 강퇴(`minutes`) · 영구 차단(`minutes` null, 운영진만). 확인 · 결과 알림은 부르는 카드가 한다.
     * @param {string} messageId - 근거 메시지 ID.
     * @param {StockChatRestrictionKind} kind - `KICK` · `BAN`.
     * @param {StockChatKickMinutes | null} minutes - 강퇴 기간(BAN 이면 null).
     * @returns {Promise<StockChatRestrictResult>} 지금 걸린 제한 · 이번에 바뀌었나.
     */
    function restrict(messageId: string, kind: StockChatRestrictionKind, minutes: StockChatKickMinutes | null): Promise<StockChatRestrictResult> {
        return api.chatRestrict(messageId, { kind, minutes: kind === 'KICK' ? minutes : null });
    }

    // ── 메시지 삭제(본인 1시간 안 · 운영진은 언제든) ──

    /**
     * 메시지를 지운다 — 성공하면 그 줄을 바로 가린 줄로(`hiddenBy` 는 서버 답). 확인 · 결과 알림은 부르는 카드가 한다.
     * @param {string} messageId - 지울 메시지 ID.
     * @returns {Promise<StockChatDeleted>} 지운 ID · 가린 쪽.
     */
    async function remove(messageId: string): Promise<StockChatDeleted> {
        const res = await api.chatDelete(messageId, guestQuery());
        if (alive) hide([messageId], { [messageId]: res.hiddenBy });
        return res;
    }

    provideStockChatModeration({ restriction, canKick, canBan, canDeleteAny, restrict, remove });
    // 머리 「● n명」 지금 참여 중 목록 — 다른 채팅 API 처럼 비회원 ID 를 붙인다
    provideStockChatOnline((signal) => api.chatOnline(guestQuery(), signal));

    onBeforeUnmount(() => {
        alive = false;
        stop();
        if (noticeTimer) clearTimeout(noticeTimer);
        if (restrictionTimer) clearTimeout(restrictionTimer);
        const att = attachment.value;
        if (att) URL.revokeObjectURL(att.previewUrl);
    });

    return {
        messages,
        stocks,
        online,
        breakingSignal,
        status,
        errorMessage,
        connection,
        hasMore,
        loadingOlder,
        seenAtEntry,
        settings,
        guestWrite,
        guestCode,
        needCaptcha,
        sending,
        notice,
        attachment,
        quote,
        restriction,
        canKick,
        canBan,
        canDeleteAny,
        restrict,
        remove,
        load,
        loadOlder,
        start,
        stop,
        setActive,
        send,
        resend,
        attachImage,
        removeImage,
        attachQuote,
        removeQuote,
        showNotice,
    };
}
