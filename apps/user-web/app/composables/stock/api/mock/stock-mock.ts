// MOCK: 주식 페이지에서 아직 서버가 없는 커뮤니티 기능(화제 종목 · 종목 이야기 · 채팅)의 메모리 목업 — `useStockApi.ts` 가 이 파일의 함수를 부른다. 서버가 붙으면 `stock/api/mock/` 와 함께 지운다.
// 시세 값은 넣지 않는다(사용자 2026-12-07 「가짜 값을 보여 주면 안 된다」) — 종목 칩·화제 종목의 등락은 null(화면이 「—」)이고, 항목 키는 서버 시세 목록에 있는 키만 쓴다.
// 개발 스위치(`?mock=`): `stock-fail` 모든 호출 실패 · `stock-empty` 빈 응답.

import type { StockBuzz, StockChat, StockChatMessage, StockChatSendRequest, StockChatStock, StockStory, StockStoryPost } from '~/composables/stock/api/useStockApi.types';
import { ApiError } from '~/composables/common/useApiClient';
import { MOCK_ERRORS, mockClone, mockDelay, mockFlags } from '~/composables/common/mock/mock-util';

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
    { key: 'k200-est', name: '코스피200', nameEn: 'KOSPI 200', changePct: null, estimate: true },
    { key: '005930-est', name: '삼성전자', nameEn: 'Samsung Electronics', changePct: null, estimate: true },
    { key: '000660-est', name: 'SK하이닉스', nameEn: 'SK hynix', changePct: null, estimate: true },
    { key: 'nvda-est', name: '엔비디아', nameEn: 'NVIDIA', changePct: null, estimate: true },
    { key: 'btc', name: '비트코인', nameEn: 'Bitcoin', changePct: null, estimate: false },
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

// ── 채팅(탭을 닫기 전까지 메모리) ──

function chatStock(key: string): StockChatStock | null {
    return CHAT_STOCKS.find((s) => s.key === key) ?? null;
}

let chatSeq = 0;
function message(nickname: string, level: number, stockKey: string, text: string, minutesAgo: number, mine = false): StockChatMessage {
    chatSeq++;
    return { id: `chat-${chatSeq}`, nickname, level, stock: stockKey ? chatStock(stockKey) : null, text, createdAt: new Date(Date.now() - minutesAgo * MINUTE_MS).toISOString(), mine };
}

let chatLog: StockChatMessage[] | null = null;
function log(): StockChatMessage[] {
    chatLog ??= [
        message('시초가지킴이', 8, 'k200-est', '야간 추정 그대로 가면 좋겠네요', 6),
        message('반도체러버', 15, '000660-est', '하닉 추정가 계속 보는 중', 5),
        message('새벽형인간', 3, 'btc', '코인은 주말 내내 움직였어요', 5),
        message('반도체러버', 15, '005930-est', '삼전도 추정가 확인해 보세요', 3),
        message('점심은김밥', 4, 'nvda-est', '미장 반도체 어떻게 보세요', 2),
        message('출근길투자', 10, '', '개장 30분 전, 다들 화이팅', 1),
    ];
    return chatLog;
}

/** 몇 초마다 하나씩 들어오는 목업 메시지(다 쓰면 더 오지 않는다) */
const INCOMING: [string, number, string, string][] = [
    ['점심은김밥', 4, '005930-est', '삼전 추정가 보는 중'],
    ['새벽형인간', 3, 'btc', '비트 다시 움직이네요'],
    ['로봇덕후', 21, '', '오늘 장 시작 전 커피 한 잔'],
    ['반도체러버', 15, '000660-est', 'HBM 기사 하나 더 나왔네요'],
];
let incomingAt = 0;
let lastSentAt = 0;
const SEND_GAP_MS = 3000;

export async function mockStockBuzz(): Promise<StockBuzz> {
    const { empty } = await common();
    if (empty) return { items: [] };
    return {
        items: [
            { key: '000660-est', name: 'SK하이닉스', nameEn: 'SK hynix', mentions: 96, changePct: null },
            { key: '005930-est', name: '삼성전자', nameEn: 'Samsung Electronics', mentions: 71, changePct: null },
            { key: 'k200-est', name: '코스피200', nameEn: 'KOSPI 200', mentions: 33, changePct: null },
            { key: 'nvda-est', name: '엔비디아', nameEn: 'NVIDIA', mentions: 18, changePct: null },
            { key: 'btc', name: '비트코인', nameEn: 'Bitcoin', mentions: 9, changePct: null },
        ],
    };
}

export async function mockStockStory(key: string): Promise<StockStory> {
    await common();
    const story = STORIES[key];
    const chatKey = chatStock(key) ? key : null;
    if (!story) return { key, mentions: 0, postCount: 0, chatKey, posts: [] };
    return { key, mentions: story.mentions, postCount: story.postCount, chatKey, posts: mockClone(story.posts) };
}

/** 채팅 — `after` 가 없으면 최근 목록 전체, 있으면 그 뒤 새 메시지(목업은 부를 때마다 준비한 것을 하나씩 흘린다) */
export async function mockStockChat(after: string | null): Promise<StockChat> {
    await common();
    const all = log();
    if (after) {
        const next = INCOMING[incomingAt];
        if (next) {
            incomingAt++;
            all.push(message(next[0], next[1], next[2], next[3], 0));
        }
        const i = all.findIndex((m) => m.id === after);
        return { online: 312 + incomingAt, stocks: mockClone(CHAT_STOCKS), items: mockClone(i >= 0 ? all.slice(i + 1) : []) };
    }
    return { online: 312 + incomingAt, stocks: mockClone(CHAT_STOCKS), items: mockClone(all) };
}

export async function mockStockChatSend(request: StockChatSendRequest, nickname: string, level: number): Promise<StockChatMessage> {
    await common();
    const now = Date.now();
    if (now - lastSentAt < SEND_GAP_MS) throw new ApiError({ status: 429, code: 'CHAT_TOO_FAST', message: '3초에 한 번 보낼 수 있어요.' });
    const text = request.text.trim();
    if (!text) throw MOCK_ERRORS.validation({ text: '내용을 입력해 주세요.' });
    if (text.length > 200) throw MOCK_ERRORS.validation({ text: '200자까지 쓸 수 있어요.' });
    lastSentAt = now;
    const sent = message(nickname, level, request.stockKey ?? '', text, 0, true);
    log().push(sent);
    return mockClone(sent);
}
