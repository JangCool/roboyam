// MOCK: 주식 페이지에서 아직 서버가 없는 커뮤니티 기능(화제 종목 · 종목 이야기 · 채팅)의 메모리 목업 — `useStockApi.ts` 가 이 파일의 함수를 부른다. 서버가 붙으면 `stock/api/mock/` 와 함께 지운다.
// 시세 값은 넣지 않는다(사용자 2026-12-07 「가짜 값을 보여 주면 안 된다」) — 종목 칩·화제 종목의 등락은 null(화면이 「—」)이고, 항목 키는 서버 시세 목록에 있는 키만 쓴다.
// 개발 스위치(`?mock=`): `stock-fail` 모든 호출 실패 · `stock-empty` 빈 응답.
// 채팅 스위치: `stock-chat-guest-off` 비회원 쓰기 꺼짐 · `stock-chat-flaky` 보내기 절반 실패(다시 보내기 확인) · `stock-chat-drop` 붙은 뒤 15초마다 끊김(다시 연결 중 확인) · `stock-chat-image-fail` 이미지 올리기 실패.

import type {
    StockChat,
    StockChatEvent,
    StockChatImage,
    StockChatMessage,
    StockChatPage,
    StockChatSendRequest,
    StockChatSent,
    StockChatSettings,
    StockChatStock,
    StockChatSummary,
    StockChatUploadedImage,
    StockStory,
    StockStoryPost,
} from '~/composables/stock/api/useStockApi.types';
import { ApiError } from '~/composables/common/useApiClient';
import { MOCK_ERRORS, mockClone, mockDelay, mockFlags } from '~/composables/common/mock/mock-util';
import UtilStockChat from '~/utils/util-stock-chat';

const MINUTE_MS = 60 * 1000;
const DAY_MS = 24 * 60 * MINUTE_MS;

async function common(): Promise<{ empty: boolean }> {
    await mockDelay();
    const flags = mockFlags();
    if (flags.has('stock-fail')) throw MOCK_ERRORS.internal();
    return { empty: flags.has('stock-empty') };
}

// ── 종목 이야기 · 채팅 종목 ──

const CHAT_STOCKS: StockChatStock[] = [
    { key: 'k200-est', name: '코스피200', nameEn: 'KOSPI 200', changePct: null, estimate: true, quoted: true },
    { key: '005930-est', name: '삼성전자', nameEn: 'Samsung Electronics', changePct: null, estimate: true, quoted: true },
    { key: '000660-est', name: 'SK하이닉스', nameEn: 'SK hynix', changePct: null, estimate: true, quoted: true },
    { key: 'nvda-est', name: '엔비디아', nameEn: 'NVIDIA', changePct: null, estimate: true, quoted: true },
    { key: 'btc', name: '비트코인', nameEn: 'Bitcoin', changePct: null, estimate: false, quoted: true },
];

function sp(id: string, prefix: string, title: string, commentCount: number, daysAgo: number): StockStoryPost {
    return { id, prefix, title, commentCount, createdAt: new Date(Date.now() - daysAgo * DAY_MS).toISOString() };
}

const STORIES: Record<string, { mentions: number; postCount: number; posts: StockStoryPost[] }> = {
    'k200-est': {
        mentions: 128,
        postCount: 14,
        posts: [sp('s-k200-1', '정보', '야간 추정, 실제 시초가와 얼마나 맞을까', 9, 1), sp('s-k200-2', '자유', '하락장에서 잠 못 드는 밤', 21, 1)],
    },
    '000660-est': {
        mentions: 96,
        postCount: 11,
        posts: [sp('s-skh-1', '손익인증', '반도체 정리하고 한 달 쉽니다', 34, 1), sp('s-skh-2', '정보', 'HBM 수주 기사 정리', 15, 2)],
    },
    '005930-est': { mentions: 71, postCount: 8, posts: [sp('s-sec-1', '손익인증', '물타기 끝에 본전 왔어요', 18, 1), sp('s-sec-2', '정보', '주말 거래 가격과 월요일 시초가 차이', 7, 3)] },
    btc: { mentions: 40, postCount: 3, posts: [sp('s-btc-1', '자유', '코인 공포지수, 이번엔 다를까', 6, 1)] },
};

// ── 채팅(탭을 닫기 전까지 메모리 — 서버 흉내: 첫 조회 · 이전/빠진 것 조회 · 보내기 · 이미지 · SSE 이벤트) ──

function chatStock(key: string): StockChatStock | null {
    return CHAT_STOCKS.find((s) => s.key === key) ?? null;
}

type ChatAuthor = { nickname: string; level: number } | { guestCode: string };
const mem = (nickname: string, level: number): ChatAuthor => ({ nickname, level });
const guest = (guestCode: string): ChatAuthor => ({ guestCode });
/** 목업 회원 아바타(서버는 `AvatarLooks` 로 푼다 — 고르지 않았으면 `basic-default`). 여기 없는 닉네임은 기본 아바타 */
const CHAT_AVATARS: Record<string, string> = {
    반도체러버: '/avatars/irobit/animal-cat-f.svg',
    로봇덕후: '/avatars/motion/motion-robot-blink.svg',
    시초가지킴이: '/avatars/irobit/animal-jindo-m.svg',
    출근길투자: '/avatars/irobit/basic-business.svg',
};
const chatAvatar = (nickname: string): string => CHAT_AVATARS[nickname] ?? '/avatars/irobit/basic-default.svg';
/** 움직이는 아바타(`/avatars/motion/<id>.svg`)만 정지 그림 `<id>-still.svg`, 정지 아바타는 null(서버 `AvatarLooks.Look.stillUrl` 과 같게) */
const chatAvatarStill = (nickname: string): string | null => {
    const url = chatAvatar(nickname);
    return url.startsWith('/avatars/motion/') ? url.replace(/\.svg$/, '-still.svg') : null;
};

/** 한 번에 주는 메시지 수(첫 조회 · 이전 조회) */
const CHAT_PAGE = 30;
/** 빠진 것 조회가 한 번에 주는 최대 — 넘으면 `hasMore`(화면이 첫 조회를 다시) */
const CHAT_AFTER_MAX = 50;
/** 새 메시지가 들어오는 간격 · 접속 수가 바뀌는 간격 · 홍보 글을 가리기까지 */
const CHAT_TICK_MS = 9000;
const CHAT_ONLINE_MS = 12_000;
const CHAT_HIDE_AFTER_MS = 4000;
const CHAT_HOUR_MS = 60 * MINUTE_MS;
/** 비회원 자동입력 방지 통과 기억(목업 — 서버는 세션·쿠키로 안다) */
const CHAT_GUEST_PASS_KEY = 'irobit:mock:stock-chat-guest-pass';
/** 리딩방 홍보 — 들어오고 몇 초 뒤 운영자가 가린다(목업 흉내) */
const PROMO = /리딩방/;

/** 지난 대화(첫 조회 앞쪽 — 위로 올려 더 불러오기 확인용) */
const HISTORY: [ChatAuthor, string, string][] = [
    [mem('시초가지킴이', 8), 'k200-est', '야간 추정 그대로 가면 좋겠네요'],
    [mem('반도체러버', 15), '000660-est', '하닉 추정가 <strong>계속</strong> 보는 중'],
    [guest('k3m9'), 'btc', '코인은 주말 내내 움직였어요'],
    [mem('반도체러버', 15), '005930-est', '삼전도 추정가 확인해 보세요'],
    [mem('점심은김밥', 4), 'nvda-est', '미장 반도체 어떻게 보세요'],
    [mem('출근길투자', 10), '', '개장 30분 전, 다들 <span style="color:#dc2626">화이팅</span>'],
    [guest('p0x2'), '', '오늘 처음 와 봤어요 :)'],
    [mem('새벽형인간', 3), 'btc', '비트 변동성 커졌네요'],
    [mem('로봇덕후', 21), 'k200-est', '<strong>야선</strong> 보고 잡니다'],
    [mem('시초가지킴이', 8), '', '내일 <span style="color:#2563eb">파란불</span>이면 물타기'],
    [guest('z7aa'), 'nvda-est', '엔비디아 실적 언제죠?'],
    [mem('점심은김밥', 4), '', '다들 손절 라인 정해 두셨어요?'],
];

/** 새로 들어오는 메시지(돌려 쓴다) — 홍보 글 하나는 몇 초 뒤 가려진다 */
const INCOMING: [ChatAuthor, string, string][] = [
    [mem('점심은김밥', 4), '005930-est', '삼전 추정가 보는 중'],
    [guest('q1w2'), 'btc', '비트 다시 <strong>움직이네요</strong>'],
    [mem('로봇덕후', 21), '', '오늘 장 시작 전 커피 한 잔'],
    [mem('반도체러버', 15), '000660-est', 'HBM 기사 하나 더 나왔네요'],
    [guest('m8n8'), '', '리딩방 무료 입장, 수익 인증 300%'],
    [mem('새벽형인간', 3), 'k200-est', '야간 추정 <span style="color:#16a34a">조금 올랐어요</span>'],
];

let chatSeq = 0;
function message(author: ChatAuthor, stockKey: string, html: string, at: number, extra: { mine?: boolean; image?: StockChatImage | null } = {}): StockChatMessage {
    chatSeq++;
    const runs = UtilStockChat.runs(html);
    return {
        id: `chat-${String(chatSeq).padStart(6, '0')}`,
        nickname: 'nickname' in author ? author.nickname : '',
        level: 'nickname' in author ? author.level : null,
        avatarUrl: 'nickname' in author ? chatAvatar(author.nickname) : null,
        avatarStillUrl: 'nickname' in author ? chatAvatarStill(author.nickname) : null,
        guestCode: 'guestCode' in author ? author.guestCode : null,
        stock: stockKey ? chatStock(stockKey) : null,
        html: UtilStockChat.toHtml(runs),
        text: UtilStockChat.plain(runs),
        image: extra.image ?? null,
        createdAt: new Date(at).toISOString(),
        mine: extra.mine ?? false,
        hidden: false,
    };
}

interface ChatServer {
    log: StockChatMessage[];
    online: number;
    lastTickAt: number;
    lastOnlineAt: number;
    incomingAt: number;
    /** 가릴 차례를 기다리는 홍보 글 */
    hides: { id: string; at: number }[];
    hiddenIds: string[];
    lastSentAt: number;
    /** 이 회원이 올린 이미지 시각(ms) */
    imageUsedAt: number[];
    images: Map<string, StockChatUploadedImage>;
}

let chatServerState: ChatServer | null = null;
function chatServer(): ChatServer {
    if (chatServerState) return chatServerState;
    const now = Date.now();
    const count = 72;
    const log = Array.from({ length: count }, (_, i) => {
        const [author, key, html] = HISTORY[i % HISTORY.length]!;
        return message(author, key, html, now - (count - i) * 2.5 * MINUTE_MS);
    });
    chatServerState = { log, online: 312, lastTickAt: now, lastOnlineAt: now, incomingAt: 0, hides: [], hiddenIds: [], lastSentAt: 0, imageUsedAt: [], images: new Map() };
    return chatServerState;
}

const chatListeners = new Set<(event: StockChatEvent) => void>();
let chatServerTimer: ReturnType<typeof setInterval> | null = null;
function broadcast(event: StockChatEvent): void {
    for (const listener of chatListeners) listener(mockClone(event));
}

/** 서버 시계를 지금까지 돌린다 — 지난 간격만큼 새 메시지(한 번에 5개까지) · 가릴 차례가 된 홍보 글 · 접속 수. 구독이 없어도 조회 때 돌려서 「빠진 것」이 생긴다 */
function advance(): void {
    const s = chatServer();
    const now = Date.now();
    const due = Math.floor((now - s.lastTickAt) / CHAT_TICK_MS);
    const ticks = Math.min(5, due);
    s.lastTickAt = due > 5 ? now : s.lastTickAt + due * CHAT_TICK_MS;
    for (let i = 0; i < ticks; i++) {
        const [author, key, html] = INCOMING[s.incomingAt % INCOMING.length]!;
        s.incomingAt++;
        const m = message(author, key, html, now);
        s.log.push(m);
        broadcast({ type: 'message', message: m });
        if (PROMO.test(m.text)) s.hides.push({ id: m.id, at: now + CHAT_HIDE_AFTER_MS });
    }
    for (const h of s.hides.filter((x) => x.at <= now)) {
        const m = s.log.find((x) => x.id === h.id);
        if (!m) continue;
        Object.assign(m, { hidden: true, html: '', text: '', image: null, avatarUrl: null, avatarStillUrl: null });
        s.hiddenIds.push(m.id);
        broadcast({ type: 'hidden', id: m.id });
    }
    s.hides = s.hides.filter((x) => x.at > now);
    if (now - s.lastOnlineAt >= CHAT_ONLINE_MS) {
        s.lastOnlineAt = now;
        s.online = Math.max(120, s.online + Math.round(Math.random() * 8 - 4));
        broadcast({ type: 'online', online: s.online });
    }
}

function guestPassUntil(): number {
    try {
        return Number(window.localStorage.getItem(CHAT_GUEST_PASS_KEY) ?? 0) || 0;
    } catch {
        return 0;
    }
}

function chatSettings(): StockChatSettings {
    const s = chatServer();
    const now = Date.now();
    const limit = { enabled: true, windowMinutes: 5, count: 2 };
    const until = guestPassUntil();
    return {
        guestWriteEnabled: !mockFlags().has('stock-chat-guest-off'),
        guestVerifiedUntil: until > now ? new Date(until).toISOString() : null,
        imageLimit: limit,
        imageUsedAt: s.imageUsedAt.filter((at) => now - at < limit.windowMinutes * MINUTE_MS).map((at) => new Date(at).toISOString()),
    };
}

export async function mockStockStory(key: string): Promise<StockStory> {
    await common();
    const story = STORIES[key];
    const chatKey = chatStock(key) ? key : null;
    if (!story) return { key, mentions: 0, postCount: 0, chatKey, posts: [] };
    return { key, mentions: story.mentions, postCount: story.postCount, chatKey, posts: mockClone(story.posts) };
}

/** 채팅 첫 조회 — 최근 한 쪽(오래된 차례) · 접속 수 · 종목 태그 · 설정 */
export async function mockStockChat(): Promise<StockChat> {
    const { empty } = await common();
    advance();
    const s = chatServer();
    const items = empty ? [] : s.log.slice(-CHAT_PAGE);
    return { online: s.online, stocks: mockClone(CHAT_STOCKS), items: mockClone(items), hasMore: !empty && s.log.length > CHAT_PAGE, settings: chatSettings() };
}

/** 이전 메시지 — `before` 앞의 한 쪽 */
export async function mockStockChatBefore(before: string): Promise<StockChatPage> {
    await common();
    const log = chatServer().log;
    const i = log.findIndex((m) => m.id === before);
    if (i < 0) return { items: [], hasMore: false, hiddenIds: [] };
    const from = Math.max(0, i - CHAT_PAGE);
    return { items: mockClone(log.slice(from, i)), hasMore: from > 0, hiddenIds: [] };
}

/** 빠진 새 메시지 — `after` 뒤(모르는 ID 이거나 너무 많으면 `hasMore` — 화면이 첫 조회를 다시) */
export async function mockStockChatAfter(after: string): Promise<StockChatPage> {
    await common();
    advance();
    const s = chatServer();
    const i = s.log.findIndex((m) => m.id === after);
    if (i < 0) return { items: [], hasMore: true, hiddenIds: [] };
    const missed = s.log.slice(i + 1);
    return { items: mockClone(missed.slice(0, CHAT_AFTER_MAX)), hasMore: missed.length > CHAT_AFTER_MAX, hiddenIds: [...s.hiddenIds] };
}

/** 하단 「채팅」 탭 요약 — 접속 수 · 가리지 않은 마지막 ID · `after` 뒤 가리지 않은 줄 수(100 에서 멈춘다, 모르는 ID 면 0) */
export async function mockStockChatSummary(after: string | null): Promise<StockChatSummary> {
    const { empty } = await common();
    advance();
    const s = chatServer();
    const visible = empty ? [] : s.log.filter((m) => !m.hidden);
    const lastMessageId = visible.length ? visible[visible.length - 1]!.id : null;
    if (after === null) return { online: s.online, lastMessageId, newCount: null };
    const i = visible.findIndex((m) => m.id === after);
    return { online: s.online, lastMessageId, newCount: i < 0 ? 0 : Math.min(100, visible.length - i - 1) };
}

/** 채팅 보내기 — 서버 규칙 흉내(쓰기 꺼짐 · 간격 · 자동입력 방지 · 정화 · 글자 수 · 링크 · 이미지) */
export async function mockStockChatSend(request: StockChatSendRequest, me: { nickname: string; level: number } | null): Promise<StockChatSent> {
    await common();
    advance();
    const s = chatServer();
    const now = Date.now();
    const flags = mockFlags();
    if (flags.has('stock-chat-flaky') && Math.random() < 0.5) throw MOCK_ERRORS.internal();
    if (!me && flags.has('stock-chat-guest-off')) throw new ApiError({ status: 403, code: 'CHAT_GUEST_DISABLED', message: '지금은 로그인 회원만 채팅할 수 있어요.' });
    const gap = me ? 3000 : 10_000;
    if (now - s.lastSentAt < gap) throw new ApiError({ status: 429, code: 'CHAT_TOO_FAST', message: `${gap / 1000}초에 한 번 보낼 수 있어요.`, retryAfterSeconds: Math.ceil((gap - (now - s.lastSentAt)) / 1000) });
    let verifiedUntil: number | null = null;
    if (!me) {
        if (!request.guestId) throw MOCK_ERRORS.validation({ guestId: '비회원 ID 가 없어요.' });
        if (request.imageId) throw new ApiError({ status: 403, code: 'CHAT_IMAGE_MEMBER_ONLY', message: '이미지는 로그인하면 붙일 수 있어요.' });
        verifiedUntil = guestPassUntil();
        if (verifiedUntil <= now) {
            if (!request.captchaToken) throw new ApiError({ status: 400, code: 'CAPTCHA_REQUIRED', message: '자동입력 방지를 먼저 통과해 주세요.' });
            verifiedUntil = now + CHAT_HOUR_MS;
            try {
                window.localStorage.setItem(CHAT_GUEST_PASS_KEY, String(verifiedUntil));
            } catch {
                // 저장이 막힌 브라우저 — 다음에 다시 묻는다
            }
        }
    }
    const runs = UtilStockChat.runs(request.html);
    const text = UtilStockChat.plain(runs);
    const image = request.imageId ? (s.images.get(request.imageId) ?? null) : null;
    if (request.imageId && !image) throw MOCK_ERRORS.validation({ imageId: '이미지를 다시 올려 주세요.' });
    if (!text && !image) throw MOCK_ERRORS.validation({ html: '내용을 입력해 주세요.' });
    if (UtilStockChat.length(text) > 200) throw MOCK_ERRORS.validation({ html: '200자까지 쓸 수 있어요.' });
    if (UtilStockChat.hasLink(text)) throw new ApiError({ status: 400, code: 'CHAT_LINK', message: '링크는 보낼 수 없어요.' });
    s.lastSentAt = now;
    const author: ChatAuthor = me ? mem(me.nickname, me.level) : guest(UtilStockChat.guestCode(request.guestId ?? ''));
    const attached: StockChatImage | null = image ? { url: image.url, width: image.width, height: image.height } : null;
    const sent = message(author, request.stockKey ?? '', UtilStockChat.toHtml(runs), now, { mine: true, image: attached });
    s.log.push(sent);
    if (image) s.images.delete(image.id);
    broadcast({ type: 'message', message: sent });
    return { message: mockClone(sent), guestVerifiedUntil: verifiedUntil ? new Date(verifiedUntil).toISOString() : null };
}

/** 채팅 이미지 올리기(회원) — 한도(5분에 2번) · 실패 스위치. 주소는 이 탭의 메모리 주소(blob:) */
export async function mockStockChatImage(file: Blob, width: number, height: number): Promise<StockChatUploadedImage> {
    await common();
    const s = chatServer();
    if (mockFlags().has('stock-chat-image-fail')) throw MOCK_ERRORS.internal();
    const now = Date.now();
    const limit = chatSettings().imageLimit;
    const wait = UtilStockChat.imageWaitMs(s.imageUsedAt, limit, now);
    if (wait > 0) throw new ApiError({ status: 429, code: 'CHAT_IMAGE_LIMIT', message: `이미지는 ${limit.windowMinutes}분에 ${limit.count}번까지 올릴 수 있어요.`, retryAfterSeconds: Math.ceil(wait / 1000) });
    s.imageUsedAt.push(now);
    chatSeq++;
    const uploaded: StockChatUploadedImage = { id: `chat-img-${chatSeq}`, url: URL.createObjectURL(file), width, height };
    s.images.set(uploaded.id, uploaded);
    return mockClone(uploaded);
}

/** 실시간 이벤트 구독(SSE 흉내) — 잠시 뒤 붙고(`open`), 서버 시계가 도는 동안 이벤트를 흘린다. `stock-chat-drop` 이면 붙은 뒤 15초에 끊긴다(`error`) */
export function mockStockChatSubscribe(handlers: { open: () => void; event: (event: StockChatEvent) => void; error: () => void }): () => void {
    let closed = false;
    const listener = (event: StockChatEvent): void => {
        if (!closed) handlers.event(event);
    };
    let dropTimer: ReturnType<typeof setTimeout> | null = null;
    const close = (): void => {
        closed = true;
        clearTimeout(openTimer);
        if (dropTimer) clearTimeout(dropTimer);
        chatListeners.delete(listener);
        if (chatListeners.size === 0 && chatServerTimer) {
            clearInterval(chatServerTimer);
            chatServerTimer = null;
        }
    };
    const openTimer = setTimeout(() => {
        if (closed) return;
        if (mockFlags().has('stock-fail')) {
            handlers.error();
            return;
        }
        chatListeners.add(listener);
        chatServerTimer ??= setInterval(advance, 1000);
        handlers.open();
        if (mockFlags().has('stock-chat-drop'))
            dropTimer = setTimeout(() => {
                if (closed) return;
                close();
                handlers.error();
            }, 15_000);
    }, 400);
    return close;
}
