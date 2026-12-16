import type { LocationQuery, LocationQueryRaw } from 'vue-router';
import type { MenuNode } from '~/composables/menu/api/useMenuApi.types';
import type { StockBoard, StockBoardGroup, StockDay, StockNight, StockDisclosureKind, StockEventImportance, StockFearGreed, StockFearGreedTarget, StockSentiment, StockPeriod, StockQuote, StockRestAccess, StockVote, StockVoteHistoryDay } from '~/composables/stock/api/useStockApi.types';

/**
 * 주식 페이지(`/stock?tab=`)의 규칙 — 모바일 탭 쿼리, 숫자·등락 글자, 등락 방향, 트레이딩뷰 링크, 차트 축 날짜, 작은 선, 공포·탐욕 단계·계기판,
 * 개장까지 남은 시간, 채팅(닉네임 색 · 글자 수 · 보내기 간격), 투표 비율, 휴게소 잠금. 상태도 요청도 없다(stock-page-contract).
 * 문구가 낀 것은 `UtilStockMessages`.
 */

/** 모바일 탭 — `QUOTES` 시세(기본, 주소에서 뺀다) · `CHAT` 채팅(`?tab=chat`) (글 탭은 없앴다 — 예전 `?tab=posts` 는 시세로) */
export type StockTab = 'QUOTES' | 'CHAT';

/** 시세 목록 탭 — `NOW` 지금(기본 묶음) · `WATCH` 관심(회원별 저장) · `ALL` 전체(검색). 화면 상태(주소에 넣지 않는다 — 모바일 `?tab=` 과 겹친다) */
export type StockListTab = 'NOW' | 'WATCH' | 'ALL';

/** 시세 목록 한 줄 — 항목과 그 항목의 원래 묶음(보조 글의 기준일) */
export interface StockQuoteRow {
    quote: StockQuote;
    group: StockBoardGroup;
}

/** 시세 목록 한 덩어리 — `group` 이 있으면 그 묶음 머리, null 이면 「관심 종목」 머리 */
export interface StockQuoteSection {
    key: string;
    group: StockBoardGroup | null;
    rows: StockQuoteRow[];
}

/** 공포·탐욕 단계 — 0~24 극단적 공포 · 25~44 공포 · 45~55 중립 · 56~75 탐욕 · 76~100 극단적 탐욕(시안) */
export type StockFearGreedLevel = 'EXTREME_FEAR' | 'FEAR' | 'NEUTRAL' | 'GREED' | 'EXTREME_GREED';

/** 등락 방향 — 오름 빨강 · 내림 파랑(국내 관례) · 보합 */
export type StockDirection = 'UP' | 'DOWN' | 'FLAT';

/** 휴게소 잠금 — `NONE` 보임 · `LOGIN` 로그인 필요 · `IDENTITY` 본인인증(성인) 필요 */
export type StockRestLock = 'NONE' | 'LOGIN' | 'IDENTITY';

/** 트레이딩뷰 종목 화면(한국어) — `{거래소}-{기호}` 또는 기호만(사용자 2026-12-08 「네이버 주식 링크 대신 트레이딩 뷰」 — 네이버로 보내면 한국 회원을 뺏긴다) */
const TRADINGVIEW = 'https://kr.tradingview.com/symbols/';
/** 국내 지수 코드 → 트레이딩뷰 기호(KRX 거래소) */
const TV_KR_INDEX: Record<string, string> = { KPI200: 'KOSPI200', KOSPI: 'KOSPI', KOSDAQ: 'KOSDAQ' };
/** 미국 지수 `extCode`(로이터 기호) → 트레이딩뷰 주소 조각 */
const TV_US_INDEX: Record<string, string> = { '.INX': 'SPX', '.IXIC': 'NASDAQ-IXIC', '.NDX': 'NASDAQ-NDX', '.DJI': 'DJ-DJI' };
/** 미국 종목 `extCode` 꼬리(로이터) → 트레이딩뷰 거래소 */
const TV_US_EXCHANGE: Record<string, string> = { O: 'NASDAQ', OQ: 'NASDAQ', N: 'NYSE', A: 'AMEX', K: 'AMEX', P: 'AMEX' };
/** `extCode` 가 없는 미국 종목(ETF 등)의 거래소 */
const TV_US_CODE_EXCHANGE: Record<string, string> = { EWY: 'AMEX' };

/** 쉼표 숫자 — 언어와 상관없이 같은 모양(시세판 관례) */
const formatters = new Map<number, Intl.NumberFormat>();
function formatter(decimals: number): Intl.NumberFormat {
    let f = formatters.get(decimals);
    if (!f) {
        f = new Intl.NumberFormat('en-US', { minimumFractionDigits: decimals, maximumFractionDigits: decimals });
        formatters.set(decimals, f);
    }
    return f;
}

/** 채팅 닉네임 색 후보 */
const NICK_CLASSES = [
    'text-amber-700 dark:text-amber-400',
    'text-sky-700 dark:text-sky-400',
    'text-violet-700 dark:text-violet-400',
    'text-green-700 dark:text-green-400',
    'text-pink-700 dark:text-pink-400',
    'text-teal-700 dark:text-teal-400',
    'text-orange-700 dark:text-orange-400',
    'text-indigo-700 dark:text-indigo-400',
];

/** 닉네임 → 색 차례(닉네임마다 늘 같은 값) */
function nickIndex(nickname: string): number {
    let h = 0;
    for (const ch of nickname) h = (h * 31 + (ch.codePointAt(0) ?? 0)) >>> 0;
    return h % NICK_CLASSES.length;
}

/** 계기판 위의 점 — 200×112 칸, 가운데 (100, 100), 값 0 왼쪽 → 100 오른쪽 반원 */
function gaugePoint(value: number, radius: number): [string, string] {
    const a = Math.PI * (1 - value / 100);
    return [(100 + radius * Math.cos(a)).toFixed(1), (100 - radius * Math.sin(a)).toFixed(1)];
}

/** 검색 비교용 — 소문자, 띄어쓰기 뺌 */
function normalize(text: string): string {
    return text.toLowerCase().replace(/\s+/g, '');
}

function first(value: LocationQuery[string] | undefined): string {
    const v = Array.isArray(value) ? value[0] : value;
    return typeof v === 'string' ? v : '';
}

export default class UtilStock {
    /** 산업·주식(이야기) 게시판 — `GET /api/stock/boards` 의 `talk` 이 없을 때(꺼짐 · 받기 전) 「게시판 ›」이 가는 곳 */
    static readonly BOARD_SLUG = 'stock';
    static readonly PATH = '/stock';
    /** 경제 일정 전체(달력 타임라인) 화면 */
    static readonly EVENTS_PATH = '/stock/events';
    /** 경제 일정 전체 화면 제목 글자색 — 게시판 제목의 표시색처럼(색 프리셋, `UtilBoard.textStyle`, 연구소 대회·일정과 같은 머리) */
    static readonly EVENTS_COLOR = 'BLUE';
    /** 경제 일정 중요도 칩 색 — 높음 = 빨강 옅은 칩 · 보통 = 주 색상 옅은 칩 · 휴장 = 회색(늘 글자와 함께) */
    /** 채팅 인용 카드 색(왼쪽 줄 · 출처 글자) — 인용 `tone`(뱃지 색), 없으면 주 색 */
    static quoteTone(tone: string | null | undefined): { bar: string; text: string } {
        switch (tone) {
            case 'RED':
                return { bar: 'border-l-red-500', text: 'text-red-600 dark:text-red-400' };
            case 'AMBER':
                return { bar: 'border-l-amber-500', text: 'text-amber-700 dark:text-amber-300' };
            case 'BLUE':
                return { bar: 'border-l-blue-500', text: 'text-blue-600 dark:text-blue-400' };
            case 'GRAY':
                return { bar: 'border-l-surface-400 dark:border-l-surface-500', text: 'text-muted-color' };
            default:
                return { bar: 'border-l-primary', text: 'text-primary' };
        }
    }
    static readonly EVENT_CHIP: Readonly<Record<StockEventImportance, string>> = {
        HIGH: 'bg-red-100 text-red-800 dark:bg-red-950 dark:text-red-200',
        NORMAL: 'bg-primary/10 text-primary',
        HOLIDAY: 'bg-surface-100 text-muted-color dark:bg-surface-800',
    };
    /** 경제 일정 나라(전체 화면 거르기 차례) */
    static readonly EVENT_COUNTRIES = ['KR', 'US', 'EU', 'JP'] as const;
    /** 공시 소식 전체 목록 화면 */
    static readonly DISCLOSURES_PATH = '/stock/disclosures';
    /** 공시 소식 목록 한 번에 받는 줄 수 */
    static readonly DISCLOSURE_PAGE = 20;
    /** 공시 종류(목록 화면 거르기 차례) */
    static readonly DISCLOSURE_KINDS: readonly StockDisclosureKind[] = ['EARNINGS', 'ISSUE', 'BUYBACK', 'CONTRACT', 'ETC'];
    static readonly PERIODS: readonly StockPeriod[] = ['DAY', 'WEEK', 'MONTH'];
    /** 처음 고른 항목 — 코스피200 해외 추정가(시안), 없으면 첫 항목 */
    static readonly DEFAULT_KEY = 'k200-est';
    /** 등락 기준(스냅샷)이 아직 없을 때 등락 자리에 보이는 글자 */
    static readonly NO_CHANGE = '—';
    /** 인기글·최신글 줄 수 */
    static readonly POST_SIZE = 8;
    /** 주식 인기글 카드 줄 수(서버 최대 20) — 카드 높이도 이 줄 수에 맞춘다 */
    static readonly POPULAR_SIZE = 10;
    /** 공시 소식 · 정보 글 줄 수 — lg 이상 두 카드는 이 줄 수에 맞춘 높이로 고정한다 */
    static readonly FEED_SIZE = 6;
    /** 속보 가젯(라이브 뉴스) — 뉴스 게시판 slug · 속보 태그 · 받는 줄 수(게시판 첫 쪽 안) · 다시 받는 간격 */
    static readonly NEWS_SLUG = 'news';
    /** 최신글 카드 줄 수 — 라이브 뉴스 옆(lg 이상 26.5rem)에 맞춘다 */
    static readonly INFO_SIZE = 9;
    /** 최신글로 받아 두는 줄 수 — lg 이상은 카드 높이에 들어가는 만큼(라이브 뉴스 + 공시 소식 높이) 그린다 */
    static readonly INFO_FETCH = 20;
    static readonly BREAKING_TAG = '속보';
    /** 외신 속보 글 태그(ai-news-reporter-contract 「외신 속보」) — 라이브 뉴스 「외신」 탭 */
    static readonly WORLD_TAG = '외신';
    static readonly BREAKING_SIZE = 20;
    static readonly BREAKING_POLL_MS = 60_000;
    /** 주식 페이지를 열어 둔 동안 시세 목록·코스피200 추정 카드를 다시 읽는 간격 — 서버 수집 주기(`irobit.stock.live-poll-millis` 30초)와 같다(사용자 2026-12-16 「페이지에서도 움직여 보여야지」) */
    static readonly QUOTE_POLL_MS = 30_000;
    /** 채팅방 위 속보 알림 — 한 번에 최대 3개, 하나마다 30초(사용자 2026-12-14) */
    static readonly CHAT_BREAKING_MAX = 3;
    static readonly CHAT_BREAKING_LIFE_MS = 30_000;
    /** 이보다 오래된 글은 「새 속보」로 띄우지 않는다(늦게 잡힌 글·고친 글) */
    static readonly CHAT_BREAKING_FRESH_MS = 30 * 60_000;
    /** 투표 카드 안 지난 결과 줄 수 */
    static readonly VOTE_HISTORY_PREVIEW = 5;
    /** 지난 결과 창 한 번에 받는 줄 수 — 일별 · 주별/월별(서버 최대 60 · 24) */
    static readonly VOTE_HISTORY_DAY_PAGE = 20;
    static readonly VOTE_HISTORY_PERIOD_PAGE = 12;
    /** 금융감독원 전자공시시스템 */
    static readonly DART_HOME = 'https://dart.fss.or.kr';
    /** 채팅 한 줄 최대 글자 */
    static readonly CHAT_MAX = 200;
    /** 채팅 보내기 간격(ms) — 회원. 화면이 먼저 막고 서버가 다시 막는다(`429 CHAT_TOO_FAST`) */
    static readonly CHAT_GAP_MS = 3000;
    /** 채팅 보내기 간격(ms) — 비회원 */
    static readonly CHAT_GUEST_GAP_MS = 5000;
    /** 실시간 연결이 끊겼을 때 다시 붙기까지 기다리는 시간(ms) */
    static readonly CHAT_RECONNECT_MS = 3000;
    /** 화면에 남겨 두는 채팅 줄 수 — 새 메시지로 넘치면 오래된 것부터 버린다(위로 올려 더 불러온 것은 그대로 둔다) */
    static readonly CHAT_KEEP = 200;
    /** 비회원 브라우저 ID 를 두는 localStorage 키 — 앞 4자가 「손님-xxxx」 */
    static readonly CHAT_GUEST_ID_KEY = 'irobit:stock-chat:guest-id';
    /** 이 브라우저가 채팅 화면에서 마지막으로 본 메시지 ID 를 두는 localStorage 키 — 하단 「채팅」 탭 새 메시지 배지의 기준(문자열 그대로) */
    static readonly CHAT_LAST_SEEN_KEY = 'irobit:stock-chat:last-seen';
    /** 하단 「채팅」 탭 요약을 다시 부르는 간격(ms) — 30~60초 사이(사용자 시안 2026-12-12) */
    static readonly CHAT_SUMMARY_POLL_MS = 45_000;
    /** 하단 「채팅」 탭 새 메시지 배지 상한 — 넘으면 「+99」 */
    static readonly CHAT_BADGE_MAX = 99;
    /** 내 채팅 메시지를 지울 수 있는 시간(ms) — 보낸 지 1시간 안(stock-page-contract 「채팅 메시지 삭제」, 운영진은 상관없음). 화면은 메뉴만 정하고 막는 것은 서버다(`403 CHAT_DELETE_EXPIRED`) */
    static readonly CHAT_DELETE_MS = 60 * 60_000;
    /** 채팅 이미지 — 올릴 수 있는 크기(바이트) */
    static readonly CHAT_IMAGE_MAX_BYTES = 5 * 1024 * 1024;
    /** 채팅 이미지 — 가로·세로 각각 최대(px) */
    static readonly CHAT_IMAGE_MAX_SIDE = 8000;
    /** 채팅 이미지 — 총 화소 최대 */
    static readonly CHAT_IMAGE_MAX_PIXELS = 25_000_000;
    /** 채팅 이미지 — 올리기 전에 긴 변을 이 길이로 줄인다(px) */
    static readonly CHAT_IMAGE_RESIZE_SIDE = 2048;
    /** 시세 목록 탭 차례 */
    static readonly LIST_TABS: readonly StockListTab[] = ['NOW', 'WATCH', 'ALL'];
    /** 관심 항목 한도(서버가 다시 막는다 — `409 WATCHLIST_FULL`) */
    static readonly WATCH_LIMIT = 30;
    /** 공포·탐욕 대상 차례(사용자 2026-12-08 「코스피가 먼저」) — 받은 대상만 탭으로 보인다. 코스피 = 아이로빗 자체 산출(하이퍼리퀴드 코스피200 선물) · 코인 = alternative.me */
    static readonly FEAR_GREED_TARGETS: readonly StockFearGreedTarget[] = ['KR', 'COIN'];

    /**
     * 주소의 쿼리 → 모바일 탭(틀리면 시세)
     * @param {LocationQuery} query - 라우트 쿼리.
     * @returns {StockTab} 탭.
     */
    static parseTab(query: LocationQuery): StockTab {
        const v = first(query.tab);
        if (v === 'chat') return 'CHAT';
        return 'QUOTES';
    }

    /**
     * 경제 일정 카드의 기간 — 이번 주 월요일부터 다음 주 일요일까지(서비스 날짜 · 한 주는 월요일 시작)
     * @param {string} today - 오늘(서비스 날짜 `YYYY-MM-DD`).
     * @returns {{ from: string; to: string; nextFrom: string }} 기간(양끝 포함)과 다음 주 월요일.
     */
    static eventWeeks(today: string): { from: string; to: string; nextFrom: string } {
        const d = new Date(`${today}T00:00:00Z`);
        const back = (d.getUTCDay() + 6) % 7; // 월 0 · 일 6
        const day = (offset: number) => new Date(d.getTime() + (offset - back) * 86_400_000).toISOString().slice(0, 10);
        return { from: day(0), to: day(13), nextFrom: day(7) };
    }

    /**
     * 탭 → 주소 쿼리(기본 탭은 뺀다)
     * @param {StockTab} tab - 탭.
     * @returns {LocationQueryRaw} 쿼리.
     */
    static tabQuery(tab: StockTab): LocationQueryRaw {
        if (tab === 'CHAT') return { tab: 'chat' };
        return {};
    }

    /**
     * 등락 방향
     * @param {number | null} changePct - 등락률(%). 기준이 없으면 null(보합으로 본다).
     * @returns {StockDirection} 방향.
     */
    static direction(changePct: number | null): StockDirection {
        if (changePct === null) return 'FLAT';
        if (changePct > 0) return 'UP';
        if (changePct < 0) return 'DOWN';
        return 'FLAT';
    }

    /**
     * 등락 글자색 클래스(`main.css` 의 `price-up`·`price-down`)
     * @param {number | null} changePct - 등락률(%). null 이면 흐린 글자색.
     * @returns {string} 클래스.
     */
    static toneClass(changePct: number | null): string {
        const d = UtilStock.direction(changePct);
        return d === 'UP' ? 'price-up' : d === 'DOWN' ? 'price-down' : 'text-muted-color';
    }

    /**
     * 값 글자 — 쉼표 + 소수 자리
     * @param {number} value - 값.
     * @param {number} decimals - 소수 자리.
     * @returns {string} 글자.
     */
    static value(value: number, decimals: number): string {
        return formatter(decimals).format(value);
    }

    /**
     * 등락률 글자 — `+1.12%` · `-5.01%` · `0.00%` · 기준이 없으면 `—`
     * @param {number | null} changePct - 등락률(%).
     * @param {number} [decimals] - 소수 자리(기본 2 — 채팅 종목 칩은 1).
     * @returns {string} 글자.
     */
    static pct(changePct: number | null, decimals = 2): string {
        if (changePct === null) return UtilStock.NO_CHANGE;
        const sign = changePct > 0 ? '+' : changePct < 0 ? '-' : '';
        return `${sign}${formatter(decimals).format(Math.abs(changePct))}%`;
    }

    /**
     * 변화 화살표 글자 — `▲1.37` · `▼0.52` · `0.00`
     * @param {number} change - 변화(부호 포함).
     * @param {number} decimals - 소수 자리.
     * @returns {string} 글자.
     */
    static arrow(change: number, decimals: number): string {
        const mark = change > 0 ? '▲' : change < 0 ? '▼' : '';
        return `${mark}${formatter(decimals).format(Math.abs(change))}`;
    }

    /**
     * 부호 붙은 수 — `+1.37` · `-0.52` · `0.00` · 기준이 없으면 `—`
     * @param {number | null} value - 값.
     * @param {number} decimals - 소수 자리.
     * @returns {string} 글자.
     */
    static signed(value: number | null, decimals: number): string {
        if (value === null) return UtilStock.NO_CHANGE;
        const sign = value > 0 ? '+' : value < 0 ? '-' : '';
        return `${sign}${formatter(decimals).format(Math.abs(value))}`;
    }

    /**
     * 줄 옆 작은 선(SVG path) — 60×24 칸에 맞춘다
     * @param {number[]} values - 값(오래된 차례).
     * @returns {string} path. 두 칸이 안 되면 빈 글자.
     */
    static sparkPath(values: number[]): string {
        if (values.length < 2) return '';
        const lo = Math.min(...values);
        const range = Math.max(...values) - lo || 1;
        return values
            .map((v, i) => {
                const x = (i / (values.length - 1)) * 60;
                const y = 2 + (1 - (v - lo) / range) * 20;
                return `${i === 0 ? 'M' : 'L'}${x.toFixed(1)} ${y.toFixed(1)}`;
            })
            .join(' ');
    }

    /**
     * 공포·탐욕 카드 칸 — 코스피(서버 `kospi`)를 먼저, 그다음 코인(`fearGreed`). 받지 못한 것은 뺀다.
     * @param {StockSentiment | null} sentiment - `GET /api/stock/sentiment` 응답.
     * @returns {StockFearGreed[]} 칸(`FEAR_GREED_TARGETS` 차례).
     */
    static fearGreedItems(sentiment: StockSentiment | null): StockFearGreed[] {
        if (!sentiment) return [];
        const out: StockFearGreed[] = [];
        const k = sentiment.kospi;
        if (k) out.push({ target: 'KR', value: k.value, yesterday: k.previous, weekAgo: k.weekAgo, session: k.session });
        out.push(...sentiment.fearGreed.filter((i) => i.target !== 'KR'));
        return UtilStock.FEAR_GREED_TARGETS.flatMap((tg) => out.filter((i) => i.target === tg));
    }

    /**
     * 코스피200 추정의 주간·야간 중 지금 보일 쪽(불장연구소 카드 · 홈 주식 띠) — 진행 중인 쪽, 둘 다 쉬면 막 끝난 쪽(15:30~18:00 야간 기다림 = 주간 · 06:00~09:00 · 주말 = 야간).
     * @param {StockDay | null} day - 주간 추정.
     * @param {StockNight | null} night - 야간 추정.
     * @returns {'DAY' | 'NIGHT'} 보일 쪽.
     */
    static autoSession(day: StockDay | null, night: StockNight | null): 'DAY' | 'NIGHT' {
        if (day?.state === 'LIVE') return 'DAY';
        if (night?.state === 'LIVE') return 'NIGHT';
        if (!day) return 'NIGHT';
        if (!night || night.state === 'WAITING') return 'DAY';
        return 'NIGHT';
    }

    /**
     * 공포·탐욕 단계
     * @param {number} value - 0~100.
     * @returns {StockFearGreedLevel} 단계.
     */
    static fearGreedLevel(value: number): StockFearGreedLevel {
        if (value < 25) return 'EXTREME_FEAR';
        if (value < 45) return 'FEAR';
        if (value <= 55) return 'NEUTRAL';
        if (value <= 75) return 'GREED';
        return 'EXTREME_GREED';
    }

    /**
     * 공포·탐욕 단계 글자색 — 공포 파랑 · 탐욕 빨강 · 중립 흐림(시안)
     * @param {number} value - 0~100.
     * @returns {string} 클래스.
     */
    static fearGreedTone(value: number): string {
        const level = UtilStock.fearGreedLevel(value);
        if (level === 'NEUTRAL') return 'text-muted-color';
        return level === 'GREED' || level === 'EXTREME_GREED' ? 'price-up' : 'price-down';
    }

    /**
     * 계기판 띠 한 칸(SVG path, 200×112 칸 · 가운데 (100, 100) · 0 왼쪽 → 100 오른쪽 반원) — 칸 사이는 1만큼 띄운다
     * @param {number} from - 시작 값.
     * @param {number} to - 끝 값.
     * @returns {string} path.
     */
    static gaugeArc(from: number, to: number): string {
        const [sx, sy] = gaugePoint(from + 1, 80);
        const [ex, ey] = gaugePoint(to - 1, 80);
        return `M${sx} ${sy}A80 80 0 0 1 ${ex} ${ey}`;
    }

    /**
     * 계기판 바늘 끝
     * @param {number} value - 0~100.
     * @returns {{ x: string; y: string }} 좌표.
     */
    static gaugeNeedle(value: number): { x: string; y: string } {
        const [x, y] = gaugePoint(Math.min(100, Math.max(0, value)), 62);
        return { x, y };
    }

    /**
     * 남은 시간 → `HH:MM:SS`(지났으면 `00:00:00`)
     * @param {number} ms - 남은 밀리초.
     * @returns {string} 글자.
     */
    static countdown(ms: number): string {
        const total = Math.max(0, Math.floor(ms / 1000));
        const pad = (n: number) => String(n).padStart(2, '0');
        return `${pad(Math.floor(total / 3600))}:${pad(Math.floor((total % 3600) / 60))}:${pad(total % 60)}`;
    }

    /**
     * 채팅 닉네임 색 — 닉네임마다 같은 색(밝은·어두운 화면 둘 다 읽히는 색)
     * @param {string} nickname - 닉네임.
     * @returns {string} 클래스.
     */
    static nickClass(nickname: string): string {
        return NICK_CLASSES[nickIndex(nickname)] ?? '';
    }

    /**
     * 화제 종목 막대 길이(%) — 가장 많이 언급된 것이 100
     * @param {number} mentions - 언급 수.
     * @param {number} max - 가장 많은 언급 수.
     * @returns {number} 0~100.
     */
    static barWidth(mentions: number, max: number): number {
        return max > 0 ? Math.round((mentions / max) * 100) : 0;
    }

    /**
     * 서비스 날짜 → `MM.DD`
     * @param {string | null} ymd - `YYYY-MM-DD`.
     * @returns {string} 글자. 없으면 빈 글자.
     */
    static monthDay(ymd: string | null): string {
        if (!ymd) return '';
        const [, m = '', d = ''] = ymd.split('-');
        return `${m}.${d}`;
    }

    /**
     * 공시 원문 주소(DART 공시 뷰어)
     * @param {string} rcpNo - 접수번호(14자리).
     * @returns {string} 주소.
     */
    static dartUrl(rcpNo: string): string {
        return `${UtilStock.DART_HOME}/dsaf001/main.do?rcpNo=${encodeURIComponent(rcpNo)}`;
    }

    /**
     * 차트 x 축 날짜 — 일봉·주봉 `MM.DD`, 월봉 `YY.MM`
     * @param {string} ymd - `YYYY-MM-DD`.
     * @param {StockPeriod} period - 기간.
     * @returns {string} 글자.
     */
    static axisDate(ymd: string, period: StockPeriod): string {
        const [y = '', m = '', d = ''] = ymd.split('-');
        return period === 'MONTH' ? `${y.slice(2)}.${m}` : `${m}.${d}`;
    }

    /**
     * 트레이딩뷰 바깥 링크 — 종목·지수만(국내 `KRX-{코드}` · 미국은 `extCode` 꼬리로 거래소). 모르는 거래소 · 환율 · 코인 · 금리는 null(링크 없음)
     * @param {StockQuote} quote - 항목.
     * @returns {string | null} 주소.
     */
    static tradingViewUrl(quote: StockQuote): string | null {
        if (!quote.code) return null;
        if (quote.market === 'US') {
            if (quote.type === 'INDEX') {
                const slug = quote.extCode ? TV_US_INDEX[quote.extCode] : undefined;
                return slug ? `${TRADINGVIEW}${slug}/` : null;
            }
            if (quote.type !== 'STOCK') return null;
            const tail = quote.extCode?.split('.')[1];
            const exchange = (tail ? TV_US_EXCHANGE[tail] : undefined) ?? TV_US_CODE_EXCHANGE[quote.code];
            return exchange ? `${TRADINGVIEW}${exchange}-${encodeURIComponent(quote.code)}/` : null;
        }
        if (quote.type === 'STOCK') return `${TRADINGVIEW}KRX-${encodeURIComponent(quote.code)}/`;
        if (quote.type === 'INDEX') {
            const symbol = TV_KR_INDEX[quote.code];
            return symbol ? `${TRADINGVIEW}KRX-${symbol}/` : null;
        }
        return null;
    }

    /** 바깥 링크로만 두는 국내 지수(값은 키 없는 무료 출처가 없어 가져오지 않는다 — stock-page-contract 「시세 출처」) */
    static readonly KR_INDEX_LINKS = [
        { key: 'KOSPI', url: `${TRADINGVIEW}KRX-KOSPI/` },
        { key: 'KOSDAQ', url: `${TRADINGVIEW}KRX-KOSDAQ/` },
    ] as const;

    /**
     * 키로 항목과 그 묶음 찾기
     * @param {StockBoard | null} board - 시세 목록.
     * @param {string} key - 항목 키.
     * @returns {{ quote: StockQuote; group: StockBoardGroup } | null} 찾은 것.
     */
    static find(board: StockBoard | null, key: string): { quote: StockQuote; group: StockBoardGroup } | null {
        for (const group of board?.groups ?? []) {
            const quote = group.items.find((i) => i.key === key);
            if (quote) return { quote, group };
        }
        return null;
    }

    /**
     * 고른 키가 목록에 없으면 기본 항목(코스피200 해외 추정가 → 첫 항목)
     * @param {StockBoard | null} board - 시세 목록.
     * @param {string} key - 고른 키.
     * @returns {string} 쓸 키. 목록이 비면 빈 글자.
     */
    static resolveKey(board: StockBoard | null, key: string): string {
        if (UtilStock.find(board, key)) return key;
        if (UtilStock.find(board, UtilStock.DEFAULT_KEY)) return UtilStock.DEFAULT_KEY;
        return board?.groups.find((g) => g.items.length)?.items[0]?.key ?? '';
    }

    /**
     * 모바일 「지금」 목록에서 접어 둔 채 보일 항목(사용자 2026-12-08 — 나머지는 「더보기」)
     *   · 국내 정규장(해외 추정가 묶음 `OPEN`) — 해외 추정가 전부 + 코인 전부
     *   · 미국 정규장(미국 묶음 `OPEN`) — 미국 주식 전부 + 코인 전부
     *   · 그 밖(국내 장 끝난 뒤 · 미국 프리장 · 새벽 · 주말) — 묶음마다 대표 하나(코스피200 · S&P 500 · 비트코인 — 첫 지수/코인 줄)
     * @param {StockBoardGroup[]} groups - 묶음.
     * @returns {Set<string>} 보일 항목 키.
     */
    /**
     * 이 게시판이 주식 메뉴 묶음(불장연구소 — 주소 `/stock` 으로 가는 그룹, 또는 `/stock` 항목이 든 그룹) 안에 있는가 — 글 보기의 「채팅에 인용」 단추를 보일지(사용자 2026-12-09).
     * 메뉴는 운영자가 정하므로 게시판 목록을 따로 두지 않고 메뉴 트리에서 찾는다.
     */
    static inStockMenu(nodes: MenuNode[], boardSlug: string): boolean {
        const target = `/boards/${boardSlug}`;
        const has = (list: MenuNode[], pred: (n: MenuNode) => boolean): boolean => list.some((n) => pred(n) || (n.kind === 'GROUP' && has(n.children, pred)));
        const stockPath = (p: string | null | undefined) => !!p && (p === UtilStock.PATH || p.startsWith(`${UtilStock.PATH}?`));
        const visit = (list: MenuNode[]): boolean =>
            list.some((n) => {
                if (n.kind !== 'GROUP') return false;
                const stockGroup = stockPath(n.path) || n.children.some((c) => c.kind === 'ITEM' && stockPath(c.path));
                if (stockGroup && has(n.children, (c) => c.kind === 'ITEM' && (c.path === target || c.path.startsWith(`${target}?`)))) return true;
                return visit(n.children);
            });
        return visit(nodes);
    }

    static mobileKeep(groups: StockBoardGroup[]): Set<string> {
        const by = (key: StockBoardGroup['key']) => groups.find((g) => g.key === key);
        const kr = by('ESTIMATE');
        const us = by('US');
        const coin = by('COIN');
        const all = (g?: StockBoardGroup) => g?.items.map((q) => q.key) ?? [];
        const lead = (g?: StockBoardGroup) => {
            const q = g?.items.find((i) => i.type === 'INDEX' || i.type === 'COIN') ?? g?.items[0];
            return q ? [q.key] : [];
        };
        if (kr?.session === 'OPEN') return new Set([...all(kr), ...all(coin)]);
        if (us?.session === 'OPEN') return new Set([...all(us), ...all(coin)]);
        return new Set([...lead(kr), ...lead(us), ...lead(coin)]);
    }

    /**
     * 묶음들 → 시세 목록 덩어리(묶음마다 한 덩어리)
     * @param {StockBoardGroup[]} groups - 묶음.
     * @returns {StockQuoteSection[]} 덩어리.
     */
    static sections(groups: StockBoardGroup[]): StockQuoteSection[] {
        return groups.map((group) => ({ key: group.key, group, rows: group.items.map((quote) => ({ quote, group })) }));
    }

    /**
     * 관심 덩어리 — 담은 차례대로, 목록에서 찾은 항목만(아직 모르는 키는 뺀다)
     * @param {StockBoardGroup[]} groups - 찾을 묶음(전체 목록).
     * @param {string[]} keys - 관심 키(담은 차례).
     * @returns {StockQuoteRow[]} 줄.
     */
    static watchRows(groups: StockBoardGroup[], keys: string[]): StockQuoteRow[] {
        const rows: StockQuoteRow[] = [];
        for (const key of keys) {
            const found = UtilStock.find({ groups }, key);
            if (found) rows.push(found);
        }
        return rows;
    }

    /**
     * 검색 — 이름·영문명·코드에 검색어가 들어 있는 줄만(대소문자·띄어쓰기 무시, 초성 검색은 하지 않는다). 빈 묶음은 뺀다
     * @param {StockBoardGroup[]} groups - 묶음.
     * @param {string} query - 검색어(비면 그대로).
     * @returns {StockQuoteSection[]} 덩어리.
     */
    static search(groups: StockBoardGroup[], query: string): StockQuoteSection[] {
        const q = normalize(query);
        if (!q) return UtilStock.sections(groups);
        return UtilStock.sections(groups)
            .map((s) => ({ ...s, rows: s.rows.filter(({ quote }) => [quote.name, quote.nameEn ?? '', quote.code ?? ''].some((v) => normalize(v).includes(q))) }))
            .filter((s) => s.rows.length > 0);
    }

    /**
     * 투표 비율(%) — 반올림, 둘의 합은 100. 아무도 안 했으면 50 · 50
     * @param {StockVote} vote - 투표.
     * @returns {{ up: number; down: number; total: number }} 비율과 참여 수.
     */
    /**
     * 지난 투표 하루의 다수 예측 판정 — 판정 전(PENDING) · 무효(VOID — 0 · 휴장) · 투표 없음(NONE) · 반반(TIE) · 적중(HIT) · 빗나감(MISS).
     * 다수 = 표가 더 많은 쪽(같으면 다수 없음) — 서버 주별 · 월별 「다수 적중 날」과 같은 셈.
     */
    static majorityResult(day: StockVoteHistoryDay): 'PENDING' | 'VOID' | 'NONE' | 'TIE' | 'HIT' | 'MISS' {
        if (day.outcome === 'PENDING' || day.outcome === 'VOID') return day.outcome;
        if (day.upCount + day.downCount === 0) return 'NONE';
        if (day.upCount === day.downCount) return 'TIE';
        return (day.upCount > day.downCount ? 'UP' : 'DOWN') === day.outcome ? 'HIT' : 'MISS';
    }

    /** `YYYY-MM-DD` → `YYYY.MM.DD` */
    static fullDate(ymd: string): string {
        return ymd.replaceAll('-', '.');
    }

    static voteShare(vote: StockVote): { up: number; down: number; total: number } {
        const total = vote.upCount + vote.downCount;
        if (total <= 0) return { up: 50, down: 50, total: 0 };
        const up = Math.round((vote.upCount / total) * 100);
        return { up, down: 100 - up, total };
    }

    /**
     * 휴게소 잠금 — 보기 조건과 보는 사람으로(화면 편의 — 서버가 다시 막는다)
     * @param {StockRestAccess} access - 보기 조건.
     * @param {boolean} member - 로그인했는가.
     * @param {boolean} adult - 만 19세 이상 본인인증을 마쳤는가.
     * @returns {StockRestLock} 잠금.
     */
    static restLock(access: StockRestAccess, member: boolean, adult: boolean): StockRestLock {
        if (access === 'ALL') return 'NONE';
        if (!member) return 'LOGIN';
        if (access === 'ADULT' && !adult) return 'IDENTITY';
        return 'NONE';
    }
}
