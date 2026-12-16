import type { StockChatSticker } from '~/composables/stock/api/useStockChatStickerApi.types';

/**
 * 주식 페이지(`/stock`, `docs/features/stock-page-contract.md`) 서버 모양 — 화면 단계는 목업(`./mock/stock-mock.ts`)이 이 모양을 흉내 낸다.
 * 이름·주소는 계약 「API 후보」를 따르고, 시안 전체(해외 추정가 · 공포·탐욕 · 변동성 · 실시간 채팅 · 종목 이야기 · 화제 종목 · 지금 이슈)를 담는다(화면 확정 뒤 서버와 다시 맞춘다).
 */
/**
 * 시세 묶음 — 해외 추정가(국내) · 미국 주식(해외 추정가) · 코인. 키 없이 실시간으로 받는 공개 API 값만 둔다(사용자 2026-12-07 「open api로 볼 수 있는 항목으로만」 —
 * 공식 종가·환율·금리·유가·코스피·코스닥 종목은 키가 필요해 뺐다).
 */
export type StockGroupKey = 'ESTIMATE' | 'US' | 'COIN';

/** 묶음의 값 종류 — `LIVE` 실시간(해외 추정가·코인) · `CLOSE` 지난 거래일 종가 · `FX` 하루 한 번 고시 · `RATE` 일 단위 */
export type StockGroupKind = 'LIVE' | 'CLOSE' | 'FX' | 'RATE';

/** 항목 종류 — 네이버 증권 링크는 `INDEX`(지수)·`STOCK`(종목)에만 단다. (김치 프리미엄 `PREMIUM` 은 업비트·바이낸스 약관 때문에 뺐다 — 사용자 2026-12-07) */
export type StockItemType = 'COIN' | 'INDEX' | 'STOCK' | 'FX' | 'RATE' | 'COMMODITY';

/** 시장 — 국내 · 미국(네이버 증권 링크 모양이 다르다) */
export type StockMarket = 'KR' | 'US';

/** 해외 추정가 묶음의 기초 시장 상태 — `OPEN` 정규장(추정가가 실제 시세를 바짝 따라간다) · `CLOSED` 장외·주말(선물 거래로만 움직이는 추정) */
export type StockSession = 'OPEN' | 'CLOSED';

/** 값 단위 — `KRW` 원 · `PT` 지수 포인트 · `PCT` % · `USD` 달러 */
export type StockUnit = 'KRW' | 'PT' | 'PCT' | 'USD';

/**
 * 출처(보조 글에 이름으로 보인다 — 문구는 화면 `stock.source.*`). 시세는 모두 `HYPERLIQUID`(하이퍼리퀴드 무기한 선물 — 공개 API, 약관상 재게시를 막지 않음) ·
 * 원화 환산 환율은 `ECB` 기준율. 바이낸스·업비트는 약관이 비상업·내부 용도만 허락해 뺐다(사용자 2026-12-07 — 서면 허락을 받으면 다시 넣는다)
 */
export type StockSource = 'HYPERLIQUID' | 'ECB';

/** 시세 한 줄 */
export interface StockQuote {
    /** 항목 키 — 차트·선택·이야기에 쓴다(`btc`·`ks11`·`005930`·`005930-est` …) */
    key: string;
    type: StockItemType;
    /** 기본 이름(삼성전자 · 원/달러) */
    name: string;
    /** 선택 영문명 — 영어 화면에서 이름 대신(`useLocalizedName`) */
    nameEn: string | null;
    /** 종목 코드(`005930`·`NVDA`) · 지수 코드(`KOSPI`·`SPX`) — 네이버 증권 링크와 보조 글에 쓴다. 없으면 null */
    code: string | null;
    market: StockMarket;
    /** 미국 항목의 네이버 해외주식 코드(`NVDA.O` · 지수 `.INX`) — 국내는 null(`code` 로 링크) */
    extCode: string | null;
    source: StockSource;
    /** 해외 추정가(국내 거래소 체결가 아님 — 「추정·참고값」 표시) */
    estimate: boolean;
    /** 가격 튐을 걸렀다(직전 종가와 너무 벌어지거나 거래소끼리 어긋남) — 값 대신 「확인 중」을 보인다. 추정가에만 */
    checking: boolean;
    /** 현재가(코인·추정가) · 종가 · 고시 값 */
    value: number;
    /** 기준(국내 추정가 15:30 · 미국 추정가 16:00 ET 스냅샷, 코인은 서버가 정한 기준 시각) 대비 등락률(%, 부호 포함). 기준이 아직 없으면 null — 0 이나 가짜 값으로 채우지 않는다 */
    changePct: number | null;
    unit: StockUnit;
    /** 값의 소수 자리 */
    decimals: number;
    /** 줄 옆 작은 선(최근 30칸 종가, 오래된 차례) — 없으면 빈 목록 */
    spark: number[];
}

export interface StockBoardGroup {
    key: StockGroupKey;
    kind: StockGroupKind;
    /** 값의 기준일(서비스 날짜 `YYYY-MM-DD` — 종가일·고시일). 실시간 묶음은 null */
    asOf: string | null;
    /** 해외 추정가 묶음만 — 지난 거래일 추정가와 실제 시초가의 평균 오차(%) */
    estimateErrorPct: number | null;
    /** 해외 추정가 묶음만 — 기초 시장(국내 · 미국 정규장)이 열렸나. 다른 묶음은 null */
    session: StockSession | null;
    items: StockQuote[];
}

/** `GET /api/stock/board` — 왼쪽 시세 목록 전체 */
export interface StockBoard {
    groups: StockBoardGroup[];
}

/**
 * `GET /api/stock/universe` — 시세 목록 「전체」 탭의 고를 수 있는 항목 전체(지금 묶음 + 코스피·코스닥 주요 종목). 모양은 `StockBoard` 와 같다.
 * 「전체」·「관심」 탭을 처음 열 때 받는다(검색은 화면이 이름·코드로 거른다 — 항목이 많아지면 서버 검색 후보).
 */
export type StockUniverse = StockBoard;

/** `GET /api/stock/watchlist` — 내 관심 항목 키(담은 차례). 회원만 */
export interface StockWatchlist {
    keys: string[];
}

/** 차트 기간 — 일봉 · 주봉 · 월봉 */
export type StockPeriod = 'DAY' | 'WEEK' | 'MONTH';

/** 봉 하나(OHLC + 거래량) — 주봉·월봉은 그 기간 일봉을 묶은 것(시가 = 첫날 시가 · 고가/저가 = 기간 최고/최저 · 종가 = 마지막 날 종가 · 거래량 = 합) */
export interface StockSeriesPoint {
    /** 그 칸의 날짜(서비스 날짜 `YYYY-MM-DD` — 주봉은 그 주 마지막 거래일, 월봉은 그 달 마지막 거래일) */
    t: string;
    /** 시가 */
    o: number;
    /** 고가 */
    h: number;
    /** 저가 */
    l: number;
    /** 종가 */
    c: number;
    /** 거래량(주 · 코인은 개수) — 거래량이 없는 항목(환율 · 금리 · 유가 · 해외 추정가)은 null */
    vol: number | null;
}

/** `GET /api/stock/series?key&period` — 오래된 차례(일봉 60 · 주봉 52 · 월봉 36칸 기준) */
export interface StockSeries {
    key: string;
    period: StockPeriod;
    points: StockSeriesPoint[];
}

/** `GET /api/stock/issue` — 가운데 맨 위 「지금 이슈」 띠(문구는 서버·운영자). 띠가 없으면 `null` */
export interface StockIssue {
    /** 누르면 고를 항목 — 없으면 null */
    key: string | null;
    title: string;
    detail: string;
    changePct: number | null;
    /** 다음 국내 주간장 개장 시각(ISO-8601 UTC) — 개장까지 남은 시간을 센다. 모르면 null */
    nextOpenAt: string | null;
}

/**
 * 야간 추정 시간대 상태 — `LIVE` 진행 중(평일 18:00 ~ 다음 날 06:00 한국 시각) · `CLOSED` 마감(지난밤 결과를 보인다)
 * · `WAITING` 업무일 15:30 ~ 18:00(오늘 15:30 스냅샷이 있을 때) — `from`/`to` 는 다음 야간, `dayClose` 는 오늘 종가, `points` 는 빈 목록, 시가·고가·저가는 지금 값
 */
export type StockNightState = 'LIVE' | 'CLOSED' | 'WAITING';

/** 야간 추정 흐름 한 점(5분 간격, 오래된 차례) */
export interface StockNightPoint {
    /** 시각(ISO-8601 UTC) */
    t: string;
    v: number;
}

/** 변동 범위 한 단계 — 주간 종가 ± 단계 × (주간 종가 × 실현 변동성 / √252) */
export interface StockNightRange {
    step: 1 | 2 | 3;
    up: number;
    down: number;
}

/**
 * `GET /api/stock/night` — 코스피200 야간 추정(가운데 맨 위 주인공 카드, 사용자 2026-12-07 「야선 정보를 메인으로」).
 * 하이퍼리퀴드 코스피200 무기한 선물 값을 서버가 모아 이상치를 거른 자체 추정 — 한국거래소 야간선물 시세가 아니다.
 */
export interface StockNight {
    /** 시세 목록의 같은 항목(`k200-est`) — 카드를 누르면 차트가 그 항목으로 */
    key: string;
    state: StockNightState;
    /** 이 시간대의 시작 · 끝(ISO-8601 UTC) */
    from: string;
    to: string;
    /** 마지막 갱신 시각(ISO-8601 UTC) */
    updatedAt: string;
    /** 주간 종가 — 같은 항목의 15:30 스냅샷(정규장 동안 추정가는 현물 지수를 따르므로 사실상 종가). 스냅샷이 아직 없으면 null(등락·변동 범위도 비운다) */
    dayClose: number | null;
    value: number;
    change: number | null;
    changePct: number | null;
    open: number;
    high: number;
    low: number;
    /** 실현 변동성(연율 %, 키 없는 거래소 일봉의 최근 등락으로 서버 계산). 일봉이 모자라면 null */
    realizedVol: number | null;
    /** 변동 범위 1 · 2 · 3단계 — 주간 종가나 실현 변동성이 없으면 빈 목록 */
    ranges: StockNightRange[];
    /** 다음 국내 주간장 개장 시각(ISO-8601 UTC) */
    nextOpenAt: string | null;
    points: StockNightPoint[];
}

/**
 * `GET /api/stock/day`(서버 미구현 — 화면 확정 뒤) — 코스피200 주간 추정(사용자 2026-12-08 「주간 차트도, 시간대에 따라 주간·야간 탭」). 모양은 `StockNight` 와 같고 뜻만 다르다:
 * 시간대 = 국내 업무일 09:00~15:30 — 진행 중이면 `LIVE`, 아니면 가장 최근에 끝난 주간장 `CLOSED`(`WAITING` 은 쓰지 않는다).
 * `dayClose` = 그 주간장 직전 업무일 15:30 스냅샷(전일 종가) · 변동 범위도 그 기준 · `points` = 같은 5분 칸(`stock_ticks`)의 09:00~15:30.
 * 정규장 동안 하이퍼리퀴드 KR200 은 현물 지수를 따른다(trade.xyz 문서) — 그래도 자체 추정이다.
 */
export type StockDay = StockNight;

/** 공포·탐욕 지수 대상 — `KR` 코스피(아이로빗 자체 산출 — 하이퍼리퀴드 코스피200 선물) · `COIN` 코인(alternative.me) */
export type StockFearGreedTarget = 'KR' | 'COIN';

/** 카드 한 칸 — 코인은 서버 `fearGreed` 그대로, 코스피는 `kospi` 를 옮겨 담는다(`UtilStock.fearGreedItems`) */
export interface StockFearGreed {
    target: StockFearGreedTarget;
    /** 0~100(코스피는 소수 한 자리) */
    value: number;
    /** 코인 = 어제 · 코스피 = 바로 앞 정규장 마감 — 없으면 null */
    yesterday: number | null;
    /** 일주일 전(코스피 = 7일 전 또는 그 앞 마감) — 없으면 null */
    weekAgo: number | null;
    /** 코스피만 — `DAY` 정규장 마감(15:30) 기준 · `NIGHT` 야간 끝(다음 날 06:00) 기준 */
    session?: StockKospiSession;
}

/** 코스피 공포·탐욕 기준 시점 */
export type StockKospiSession = 'DAY' | 'NIGHT';

/** 코스피 공포·탐욕 지표 점수(0~100, 높을수록 탐욕 — 없으면 null) */
export interface StockKospiFactor {
    key: 'momentum' | 'volatility' | 'strength' | 'funding' | 'fx';
    score: number | null;
}

/** `GET /api/stock/sentiment` 의 `kospi` — 아이로빗 자체 산출 코스피 공포·탐욕(공식 지수 아님, shared V308) */
export interface StockKospiFearGreed {
    session: StockKospiSession;
    /** 그 시점의 국내 업무일(YYYY-MM-DD — 야간이면 야간이 시작된 날) */
    date: string;
    /** 기준 순간(ISO-8601 UTC) */
    asOf: string;
    value: number;
    previous: number | null;
    weekAgo: number | null;
    factors: StockKospiFactor[];
}

/** 변동성 지수 한 칸(전일 종가) */
export interface StockVolatility {
    /** `VIX` 미국 · `VKOSPI` 국내 */
    key: 'VIX' | 'VKOSPI';
    value: number;
    /** 전일 대비 변화(포인트, 부호 포함) */
    change: number;
}

/** `GET /api/stock/sentiment` — 공포·탐욕 · 변동성 */
export interface StockSentiment {
    fearGreed: StockFearGreed[];
    volatility: StockVolatility[];
    /** 코스피 자체 지수 — 계산된 값이 없거나 7일 넘게 묵었으면 null */
    kospi: StockKospiFearGreed | null;
}

/** 커뮤니티 화제 종목 한 줄(언급 24시간, 등락은 시세 목록과 같은 값 — 기준이 없으면 null) — 많이 언급된 차례 */
export interface StockBuzzItem {
    /** 종목 키 — 시세 항목 키(누르면 그 항목을 고른다) 또는 국내 상장사 `kr:종목코드`(시세 없음) */
    key: string;
    name: string;
    nameEn: string | null;
    mentions: number;
    changePct: number | null;
    /** 시세 항목이다(누르면 차트) — 상장사는 false(등락 「—」, 누를 수 없음) */
    quoted: boolean;
}

/** `GET /api/stock/buzz` */
export interface StockBuzz {
    items: StockBuzzItem[];
}

/** 종목 이야기의 글 한 줄 */
export interface StockStoryPost {
    id: string;
    /** 말머리 이름(정보 · 자유 · 손익인증) — 없으면 null */
    prefix: string | null;
    title: string;
    commentCount: number;
    createdAt: string;
}

/** `GET /api/stock/story?key` — 고른 항목의 이야기(해외 추정 항목은 같은 종목의 이야기) */
export interface StockStory {
    key: string;
    /** 오늘 채팅 언급 수 */
    mentions: number;
    /** 이 종목을 태그한 글 수 */
    postCount: number;
    /** 채팅 종목 태그 키 — 「이 종목 채팅만 보기」 거르기. 채팅 종목이 아니면 null */
    chatKey: string | null;
    posts: StockStoryPost[];
}

/** 채팅 종목 태그(거르기 칩·입력 줄 종목 고르기) */
export interface StockChatStock {
    key: string;
    name: string;
    nameEn: string | null;
    /** 지금 등락률(추정가 종목은 추정 등락) — 기준이 없으면 null */
    changePct: number | null;
    /** 추정가 등락이면 true — 칩에 「추정」 */
    estimate: boolean;
    /** 시세 항목이다(칩을 누르면 그 차트) — 국내 상장사(`kr:종목코드`)는 false, 등락 「—」 */
    quoted: boolean;
}

/** `GET /api/stock/chat/stocks?q=` 한 줄 — 채팅 「/」 종목 고르기 후보(시세 항목 먼저, 그다음 국내 상장사 · 최대 12개) */
export interface StockChatStockOption {
    key: string;
    name: string;
    nameEn: string | null;
    /** 종목코드·심볼(예 005930 · NVDA) */
    code: string | null;
    quoted: boolean;
}

/** `GET /api/stock/chat/stocks?q=` */
export interface StockChatStockOptions {
    items: StockChatStockOption[];
}

/** 채팅 메시지에 붙은 이미지(회원만 — 서버가 올린 그림 주소와 크기) */
export interface StockChatImage {
    url: string;
    width: number;
    height: number;
}

/**
 * 채팅 인용 카드(「채팅에 인용」 — 사용자 2026-12-09, 야선지지 뉴스처럼). 보낼 때 서버가 확인해 적어 둔 값이다.
 * `GET /api/stock/chat/quote?ref=` 미리 보기도 같은 모양(`ref` = `post:글ID` · `dart:접수번호`, 볼 수 없으면 400 `fields.quote`).
 */
export interface StockChatQuote {
    /**
     * `POST` 글 · `DISCLOSURE` 공시 · `EVENT` 경제 일정 · `MARKET` 시세·지수(보낼 때 값) · `FEARGREED` 공포·탐욕 · `VOTE` 오늘의 투표
     * · `INDEX` 연합뉴스 지수 기사(서버가 아이로빗기자 이름으로 카드만 올린다 — 받기만, 회원이 보내는 종류 아님. 사용자 2026-12-16)
     */
    kind: 'POST' | 'DISCLOSURE' | 'EVENT' | 'MARKET' | 'FEARGREED' | 'VOTE' | 'INDEX';
    /** 글 ID · 접수번호 · `INDEX` 는 기사 종류(`KOSPI_OPEN` · `KOSPI_CLOSE` · `KOSDAQ_OPEN` · `KOSDAQ_CLOSE` · `NY_CLOSE`) */
    ref: string;
    title: string;
    /** 출처 — 게시판 이름 · 회사 이름 · `INDEX` 는 「연합뉴스」 */
    source: string | null;
    /** 글 주소(`/posts/{id}`) · DART 원문 주소 · `INDEX` 는 연합뉴스 기사 원문(외부 주소 — 새 탭) */
    url: string;
    /** 카드 색 — 대상의 뱃지 색(`RED` 속보·중요·오름·탐욕 · `AMBER` 말머리 · `BLUE` 내림·공포 · `GRAY` 공시·휴장·보합·중립). 없으면 기본 주 색(옛 메시지도) */
    tone?: 'RED' | 'AMBER' | 'BLUE' | 'GRAY' | null;
    /** 작은 차트(V319 — 보낼 때의 값): 코스피200 주간·야간 · 시세 = `LINE`, 공포·탐욕 = `GAUGE`. 그 밖은 없음 */
    chart?: StockChatQuoteChart | null;
}

/** 채팅 인용 카드의 작은 차트 */
export interface StockChatQuoteChart {
    type: 'LINE' | 'GAUGE';
    /** 선 값(오래된 차례, 최대 60개) — GAUGE 는 null */
    points?: number[] | null;
    /** 선 기준(전일 · 주간 종가) — 없으면 null */
    base?: number | null;
    /** 계기판 값 0~100 — LINE 은 null */
    value?: number | null;
}

/** 채팅 한 줄 */
export interface StockChatMessage {
    id: string;
    /** 회원 닉네임 — 비회원이면 빈 글자(화면이 `guestCode` 로 「손님-xxxx」) */
    nickname: string;
    /** 회원 레벨 — 비회원이면 null */
    level: number | null;
    /** 회원 등급 키(사이트 등급 목록에서 도트 · 이름을 찾는다) — 비회원 · 예전 서버면 없음 */
    grade?: string | null;
    /**
     * 회원 프로필 아바타 그림 주소 — 글 작성자(`PostAuthor.avatarUrl`)와 같은 규칙(고르지 않았으면 `basic-default`, 올린 · 움직이는 아바타 포함).
     * 읽을 때의 지금 값. 비회원 · 가린 메시지는 null(사용자 2026-12-12 채팅 작성자 아바타)
     */
    avatarUrl?: string | null;
    /** 움직이는 아바타의 정지 그림 — 글 작성자(`PostAuthor.avatarStillUrl`)와 같다. 정지 아바타 · 비회원 · 가린 메시지는 null */
    avatarStillUrl?: string | null;
    /** 비회원 4자 표시(브라우저마다 고정) — 회원이면 null */
    guestCode: string | null;
    /** 비회원 IP 앞자리(게시판 비회원 글과 같은 `123.45.*.*`) — 회원 · 예전 메시지는 null(사용자 2026-12-12 「손님은 아이피도 보여줘 이름 옆에」) */
    guestIp?: string | null;
    /** 종목 태그 — 없으면 null */
    stock: StockChatStock | null;
    /** 서버가 정화한 내용 HTML — 허용은 `strong` · `span style="color:팔레트값"` 뿐, 로보티콘은 토큰 글자(`:emo-ID:`). 화면은 같은 허용 목록으로 한 번 더 정리해 그린다 */
    html: string;
    /** 태그를 뗀 내용(미리 보기 띠·알림용) */
    text: string;
    /** 붙은 이미지 — 없으면 null */
    image: StockChatImage | null;
    createdAt: string;
    /** 내가 보낸 것 */
    mine: boolean;
    /** 가렸다(운영자 가림 · 운영진 삭제 · 본인 삭제) — 내용·이미지는 비어 온다 */
    hidden: boolean;
    /** 가린 쪽(stock-page-contract 「채팅 메시지 삭제」) — 안 가렸으면 null. 예전 서버라 칸이 없거나 null 인데 가렸으면 `STAFF` 로 본다 */
    hiddenBy?: StockChatHiddenBy | null;
    /** 인용 카드(글 · 공시) — 없거나 가렸으면 null(목업 줄은 칸이 없을 수 있다) */
    quote?: StockChatQuote | null;
    /** 스티커(stock-chat-sticker-contract) — 스티커 메시지만, 그 밖 · 예전 서버는 null 이거나 칸이 없다. `html`·`text` 는 서버가 「🎁 상품명 x3 한 마디」로 채운다(가젯용) */
    sticker?: StockChatSticker | null;
}

/** 가린 쪽 — `AUTHOR` 쓴 사람이 지움(「삭제된 메시지」) · `STAFF` 운영자가 가림 · 운영진이 지움(「운영자가 가린 메시지」) */
export type StockChatHiddenBy = 'AUTHOR' | 'STAFF';

/** `DELETE /api/stock/chat/{messageId}` 응답(서버 `StockChatDeletedView`) — 이미 가려져 있었으면 그때의 `hiddenBy` */
export interface StockChatDeleted {
    id: string;
    hiddenBy: StockChatHiddenBy;
}

/** 채팅 이미지 한도(관리자 설정 — 회원당 `windowMinutes` 분에 `count` 번) */
export interface StockChatImageLimit {
    enabled: boolean;
    windowMinutes: number;
    count: number;
}

/** 채팅 설정(관리자 설정 + 지금 보는 사람 기준 값) */
export interface StockChatSettings {
    /** 비회원도 쓸 수 있다 — 꺼지면 비회원은 로그인 안내 */
    guestWriteEnabled: boolean;
    /** 이 브라우저(비회원)가 자동입력 방지를 통과해 다시 묻지 않는 끝 시각 — 없거나 지났으면 다시 묻는다 */
    guestVerifiedUntil: string | null;
    imageLimit: StockChatImageLimit;
    /** 내가 한도 시간 안에 올린 이미지 시각(오래된 차례) — 회원만, 비회원은 빈 목록 */
    imageUsedAt: string[];
}

/**
 * `GET /api/stock/chat` — 첫 조회(최근 메시지 · 접속 수 · 종목 태그 · 설정). 메시지는 오래된 차례.
 * `?after=ID` 그 뒤 새 메시지(끊겼다 돌아왔을 때 빠진 것) · `?before=ID` 그 앞 이전 메시지(위로 올려 더 보기 — `hasMore`)
 */
export interface StockChat {
    online: number;
    stocks: StockChatStock[];
    items: StockChatMessage[];
    /** 더 이전 메시지가 있다(`before` 로 이어 받기) */
    hasMore: boolean;
    settings: StockChatSettings;
    /** 보는 사람 기준 — 내 쓰기 제한 · 내가 할 수 있는 관리 동작(강퇴 · 차단, stock-page-contract 「채팅 강퇴·차단」). 옛 응답에는 칸이 없다 */
    me?: StockChatMe | null;
}

/** 채팅 쓰기 제한 종류 — `KICK` 강퇴(기간 · 지나면 저절로 풀림) · `BAN` 영구 차단 */
export type StockChatRestrictionKind = 'KICK' | 'BAN';

/**
 * 채팅 쓰기 제한 한 건(서버 `StockChatRestrictionView`) — 첫 조회 `me.restriction` · SSE `restricted` · 보내기 403 `CHAT_RESTRICTED` 의 `chatRestriction` 이 같은 모양.
 * 막혀도 읽기는 그대로, 쓰기(메시지 · 이미지)만 막힌다
 */
export interface StockChatRestriction {
    kind: StockChatRestrictionKind;
    /** 풀리는 시각(ISO) — 영구 차단이면 null. 강퇴가 기간이 지나 풀릴 때는 SSE 가 오지 않아 화면이 이 값으로 직접 푼다 */
    until: string | null;
}

/** 첫 조회의 보는 사람 기준 값(서버 `StockChatView.Me`) */
export interface StockChatMe {
    /** 지금 걸린 쓰기 제한 — 없으면 null */
    restriction: StockChatRestriction | null;
    /** 강퇴할 수 있다(운영진 · 주식 게시판 매니저 · 스텝) */
    canKick: boolean;
    /** 영구 차단할 수 있다(운영진만) */
    canBan: boolean;
    /** 남의 메시지도 시간과 상관없이 지울 수 있다(운영진 — `canBan` 과 같은 기준, stock-page-contract 「채팅 메시지 삭제」). 옛 응답에는 칸이 없다 */
    canDeleteAny?: boolean;
}

/** 강퇴 기간(분) — 10분 · 1시간 · 24시간 */
export type StockChatKickMinutes = 10 | 60 | 1440;

/** `POST /api/stock/chat/{messageId}/restrict` 본문 — `BAN` 이면 `minutes` 는 보지 않는다 */
export interface StockChatRestrictRequest {
    kind: StockChatRestrictionKind;
    minutes: StockChatKickMinutes | null;
}

/** `POST /api/stock/chat/{messageId}/restrict` 응답(서버 `StockChatRestrictResultView`) */
export interface StockChatRestrictResult {
    /** 제한 ID(관리자 해제에 쓰는 값) */
    id: string;
    /** 지금 걸린 종류 — 이미 더 긴 제한이 있었으면 그 값 */
    kind: StockChatRestrictionKind;
    /** 풀리는 시각 — 영구 차단이면 null */
    until: string | null;
    /** 이번 요청으로 바뀌었나(새로 막음 · 더 길게 고침). false = 이미 같거나 더 길게 막혀 있었다 */
    changed: boolean;
}

/**
 * `GET /api/stock/chat?before=ID` 이전 메시지 · `?after=ID` 빠진 새 메시지 — 둘 다 오래된 차례.
 * `before`: `hasMore` = 더 이전이 있다. `after`: `hasMore` = 빠진 것이 한 번에 줄 수보다 많다(화면은 첫 조회를 다시 한다)
 */
export interface StockChatPage {
    items: StockChatMessage[];
    hasMore: boolean;
    /** `after` 일 때만 — 그사이 운영자가 가린 메시지 ID(이미 받은 줄을 가린다). `before` 는 빈 목록 */
    hiddenIds: string[];
    /** `hiddenIds` 의 ID → 가린 쪽(`after` 일 때만). 옛 응답에는 칸이 없다 — 없는 ID 는 `STAFF` 로 본다 */
    hiddenBy?: Record<string, StockChatHiddenBy>;
}

/**
 * `GET /api/stock/chat/summary[?after=ID]` 모바일 하단 「채팅」 탭 요약(서버 메모리 5초 — 값은 5초까지 늦을 수 있다).
 * ID 는 큰 수라 문자열 그대로 비교·저장한다(숫자로 바꾸지 않는다)
 */
export interface StockChatSummary {
    /** 채팅 창을 보고 있는 사람 수(SSE `online` 과 같은 셈) */
    online: number;
    /** 가리지 않은 마지막 메시지 ID — 메시지가 없으면 null */
    lastMessageId: string | null;
    /** `after` 뒤의 가리지 않은 메시지 수(0~100, 100 = 100개 이상) — `after` 가 없거나 꼴이 틀리면 null */
    newCount: number | null;
    /** 가리지 않은 마지막 메시지 시각(UTC ISO) — 홈 「지금 채팅 중」 가젯의 「마지막 대화 N시간 전」(irobit-talk-contract). 메시지가 없거나 옛 응답이면 null·없음(화면은 최근 메시지 시각으로 대신한다) */
    lastMessageAt?: string | null;
}

/** 지금 참여 중인 회원 한 명(서버 `StockChatOnlineView.Member`) — 아바타 칸은 채팅 메시지 작성자와 같은 모양 · 같은 판정 */
export interface StockChatOnlineMember extends Pick<StockChatMessage, 'avatarUrl' | 'avatarStillUrl'> {
    id: string;
    nickname: string;
    /** 운영자 회원 계정(힘이 살아 있는 연결 — 글 작성자 `operator` 와 같은 판정) */
    operator: boolean;
    /** 로그인한 회원 자신 */
    me: boolean;
}

/**
 * `GET /api/stock/chat/online[?guestId]` 채팅방 머리 「● n명」을 눌렀을 때 — 지금 참여 중인 회원 목록 · 손님 수(서버 메모리 5초 — 값은 5초까지 늦을 수 있다).
 * 세 수는 어긋날 수 있다(`total` 은 SSE `online` 과 같은 기준, `memberCount` 는 살아 있는 회원만)
 */
export interface StockChatOnline {
    total: number;
    memberCount: number;
    guestCount: number;
    /** 회원 목록(최대 50명) — 운영자 먼저, 그다음 닉네임 순 */
    members: StockChatOnlineMember[];
    /** 목록에 넣지 못한 회원 수 */
    more: number;
}

/** `POST /api/stock/chat/images` 응답 — 올린 이미지(보낼 때 `imageId` 로 붙인다) */
export interface StockChatUploadedImage extends StockChatImage {
    id: string;
}

/**
 * `POST /api/stock/chat` 요청 — 보이는 글자 200자 · 회원 3초 / 비회원 10초에 한 번(`429 CHAT_TOO_FAST`) · 링크 금지(`400 CHAT_LINK`).
 * 글이 비어도 이미지가 있으면 보낼 수 있다
 */
export interface StockChatSendRequest {
    /** 정리한 HTML(허용: `strong` · `span style="color:팔레트값"`) — 서버가 같은 허용 목록으로 다시 정화한다 */
    html: string;
    stockKey: string | null;
    /** 올린 이미지 ID(회원만) — 없으면 null */
    imageId: string | null;
    /** 비회원 브라우저 ID(localStorage 무작위 12자 — 앞 4자가 「손님-xxxx」) — 회원이면 null */
    guestId: string | null;
    /** 비회원 자동입력 방지 토큰 — 통과 시각이 지났을 때만(회원 · 통과 중이면 null) */
    captchaToken: string | null;
    /** 인용 참조(`post:글ID` · `dart:접수번호`) — 없으면 null. 인용이 있으면 글이 비어도 보낼 수 있다(볼 수 없는 대상 400 `fields.quote`) */
    quote: string | null;
}

/** `POST /api/stock/chat` 응답 — 보낸 메시지 + (비회원이면) 자동입력 방지 통과 끝 시각 */
export interface StockChatSent {
    message: StockChatMessage;
    guestVerifiedUntil: string | null;
}

/**
 * 실시간 이벤트(서버 SSE `GET /api/stock/chat/stream` 후보 — PostgreSQL LISTEN/NOTIFY 로 서버 여러 대에 흘린다)
 * - `message` 새 메시지 · `hidden` 가림(`hiddenBy` AUTHOR 「삭제된 메시지」 · STAFF 또는 없음 「운영자가 가린 메시지」) · `online` 접속 수
 */
/** 실시간 구독 — 닫기(나감 알림도 보낸다) · 참여 바꾸기(채팅 창이 보임 · 가려짐 — 접속 수에만 넣고 뺀다, 사용자 2026-12-12) */
export interface StockChatSubscription {
    close: () => void;
    setActive: (active: boolean) => void;
}

/** - `restricted` 내 쓰기가 막혔다(강퇴 · 차단 — 새로 막음 · 늘림) · `unrestricted` 관리자가 풀었다 — 둘 다 그 대상의 연결에만 온다 */
export type StockChatEvent =
    | { type: 'message'; message: StockChatMessage }
    | { type: 'hidden'; id: string; hiddenBy?: StockChatHiddenBy | null }
    | { type: 'online'; online: number; connection?: string }
    | { type: 'restricted'; restriction: StockChatRestriction }
    | { type: 'unrestricted' }
    /** 뉴스 게시판에 「속보」·「외신」 글이 막 올라왔다(모든 연결 — `id` = 글 ID) */
    | { type: 'breaking'; id: string };

/** 경제 일정 중요도 — `HIGH` 높음 · `NORMAL` 보통 · `HOLIDAY` 휴장 */
export type StockEventImportance = 'HIGH' | 'NORMAL' | 'HOLIDAY';

/** 경제 일정 한 줄 — 제목은 운영자·서버 문구 그대로 */
export interface StockEvent {
    id: string;
    /** 그날(서비스 날짜 `YYYY-MM-DD`) */
    date: string;
    /** 시각이 정해진 일정의 순간(ISO-8601 UTC). 하루 종일·시각 미정이면 null */
    at: string | null;
    title: string;
    /** 나라(`KR`·`US` …) */
    country: string;
    importance: StockEventImportance;
}

/** `GET /api/stock/events?from&to` — 날짜 차례 */
export interface StockEventList {
    items: StockEvent[];
}

export type StockVoteChoice = 'UP' | 'DOWN';

/** `GET /api/stock/vote` · `POST /api/stock/vote` 응답 — 오늘의 투표 */
export interface StockVote {
    id: string;
    /** 질문(서버 문구 — 「내일 코스피200 오를까?」) */
    question: string;
    /** 투표하는 날(서비스 날짜) */
    date: string;
    upCount: number;
    downCount: number;
    /** 내가 고른 것 — 비회원·아직 안 함이면 null */
    mine: StockVoteChoice | null;
}

/** `POST /api/stock/vote` 요청 */
export interface StockVoteRequest {
    voteId: string;
    choice: StockVoteChoice;
}

/** 지난 투표 결과(직전 거래일) — 다수 예측과 실제 코스피200 등락(15:30 스냅샷끼리 비교) */
export interface StockVoteYesterday {
    /** 투표한 날(서비스 날짜 `YYYY-MM-DD`) */
    date: string;
    /** 오른다 · 내린다 비율(%, 합 100) */
    upPct: number;
    downPct: number;
    /** 참여 수 */
    total: number;
    /** 그날 실제 코스피200 등락률(%, 부호 포함 — 15:30 스냅샷끼리 비교) */
    actualChangePct: number;
    /** 다수(더 많이 고른 쪽) 예측이 맞았는지 */
    hit: boolean;
}

/** 이번 주 적중왕 한 줄 — 맞힌 수가 많은 차례 */
export interface StockVoteLeader {
    memberId: string;
    nickname: string;
    /** 맞힌 수 · 투표한 수(이번 주) */
    hits: number;
    total: number;
}

/** 내 적중 기록(이번 주) */
export interface StockVoteMine {
    hits: number;
    total: number;
    /** 연속으로 맞힌 날 수 */
    streak: number;
}

/** `GET /api/stock/vote/result` — 어제 결과 · 이번 주 적중왕 · 내 기록(비회원 null) */
export interface StockVoteResult {
    /** 지난 투표가 없으면 null */
    yesterday: StockVoteYesterday | null;
    leaders: StockVoteLeader[];
    me: StockVoteMine | null;
}

/** 등락 종목 수 시장 */
export type StockBreadthMarketKey = 'KOSPI' | 'KOSDAQ';

/** 시장 하나의 등락 종목 수(최근 종가 기준) */
export interface StockBreadthMarket {
    market: StockBreadthMarketKey;
    up: number;
    flat: number;
    down: number;
    /** 상한가 · 하한가 종목 수 */
    upperLimit: number;
    lowerLimit: number;
}

/** `GET /api/stock/breadth` — 코스피 · 코스닥 등락 종목 수 */
export interface StockBreadth {
    /** 기준 종가 날짜(`YYYY-MM-DD`) */
    asOf: string;
    markets: StockBreadthMarket[];
}

/** 휴게소 보기 조건(운영자 설정 후보) — `ALL` 모두 · `MEMBER` 회원 · `ADULT` 본인인증한 성인 */
export type StockRestAccess = 'ALL' | 'MEMBER' | 'ADULT';

/** 멘탈회복센터 글 한 칸(사진 없는 글 포함) */
export interface StockRestPost {
    id: string;
    title: string;
    /** 게시판 이름(전방 · 후방) */
    boardName: string;
    boardNameEn: string | null;
    /** 대표 사진 — 사진이 없거나 보기 조건에 막히면 null */
    imageUrl: string | null;
    /** 사진이 있는 글인가 — 막혀서 imageUrl 이 비어도 true(잠긴 사진 칸 ↔ 사진 없는 칸 구별) */
    hasImage: boolean;
    likeCount: number;
    commentCount: number;
    /** 작성 시각(목록 줄 날짜) */
    createdAt: string;
}

/** 멘탈회복센터 한 층 */
export interface StockRestFloor {
    /** 「더보기」가 가는 게시판(그 층 설정의 첫 게시판) */
    boardSlug: string;
    items: StockRestPost[];
}

/**
 * `GET /api/stock/rest` — 멘탈회복센터 카드(1층·2층). 보기 조건은 카드 전체에 하나 — 막혀도 칸 수만큼 받고 사진 주소만 비어 온다(화면이 흐리게 덮는다).
 * 1층(개미 응급실) 최근 글 8개 — 사진 없는 글 포함 · 2층(현실도피 상영관) 사진 있는 글 4개 — 설정이 비면 null(2층 숨김)
 */
export interface StockRestList {
    access: StockRestAccess;
    floor1: StockRestFloor | null;
    floor2: StockRestFloor | null;
}

/** 공시 종류(화면 칩) — 실적 · 증자(유상·무상·전환사채 등 자금 조달) · 자사주(취득·처분·소각) · 계약(단일판매·공급계약) · 기타. 원래 공시 이름에서 서버가 고른다 */
export type StockDisclosureKind = 'EARNINGS' | 'ISSUE' | 'BUYBACK' | 'CONTRACT' | 'ETC';

/** 공시 한 줄(금융감독원 전자공시시스템 DART) */
export interface StockDisclosure {
    /** 접수번호(14자리) — 원문 주소 `https://dart.fss.or.kr/dsaf001/main.do?rcpNo={rcpNo}` */
    rcpNo: string;
    /** 접수 시각(ISO-8601) */
    at: string;
    corpName: string;
    /** 시세 목록 항목 키 — 목록에 없는 회사면 null */
    stockKey: string | null;
    /** 공시 이름(원문 그대로) */
    title: string;
    kind: StockDisclosureKind;
}

/** `GET /api/stock/disclosures?size` — 주요 공시(최근 순, admin 배치가 DART 오픈API 로 모은 것) */
export interface StockDisclosureList {
    /** 수집이 켜진 적이 있는지(DART 인증키가 있어 한 번이라도 모았는지) — false 면 화면이 카드를 숨긴다(틀린 「공시 없음」을 막는다) */
    configured: boolean;
    items: StockDisclosure[];
}

/** `GET /api/stock/disclosures/list?kind&before&size` — 공시 소식 전체 목록(최근 순 커서 페이지 · 보관 기간 안의 것만) */
export interface StockDisclosurePage extends StockDisclosureList {
    /** 다음 페이지 커서 — 더 없으면 null */
    nextBefore: string | null;
}

/** 주식 페이지가 쓰는 게시판 하나 */
export interface StockBoardRef {
    slug: string;
    name: string;
    nameEn: string | null;
    /** 게시판 표시색 프리셋 이름(없으면 null) — 옛 응답에는 칸이 없다 */
    color?: string | null;
    /** 게시판 목록 이모지(없으면 null) — 최신글 줄에서 사진 없는 글의 썸네일 자리 */
    emoji?: string | null;
}

/** `GET /api/stock/boards` — 이야기(산업·주식) · 정보(관리자 설정 — 기본 산업·주식) · 주식 강좌(stock-lecture 고정) · 휴게소 게시판. 꺼졌거나 없는 게시판은 null 이거나 목록에서 빠진다 */
export interface StockBoards {
    talk: StockBoardRef | null;
    info: StockBoardRef | null;
    lecture: StockBoardRef | null;
    rest: StockBoardRef[];
}

/** 투표 기록 묶음 단위 — 일 · 주(월~일) · 달 */
export type StockVoteHistoryUnit = 'DAY' | 'WEEK' | 'MONTH';

/** 그날 투표의 판정 — 실제 코스피200 이 오름 · 내림 · 무효(0 · 휴장) · 아직 판정 전 */
export type StockVoteOutcome = 'UP' | 'DOWN' | 'VOID' | 'PENDING';

/** 일별 투표 기록 한 줄 */
export interface StockVoteHistoryDay {
    /** 투표한 날(`YYYY-MM-DD`) */
    date: string;
    question: string;
    upCount: number;
    downCount: number;
    /** 오른다 비율(%) — 아무도 안 했으면 null */
    upPct: number | null;
    /** 실제 코스피200 등락률(%) — 판정 전 · 무효면 null */
    actualChangePct: number | null;
    outcome: StockVoteOutcome;
    /** 내 선택 · 맞혔는지 — 비회원 · 안 함이면 null(맞혔는지는 판정 전에도 null) */
    myChoice: StockVoteChoice | null;
    myHit: boolean | null;
}

/** 주별 · 월별 투표 기록 한 줄(아무도 투표하지 않은 주 · 달은 빠진다) */
export interface StockVoteHistoryPeriod {
    /** 묶음 첫날 · 끝날(`YYYY-MM-DD`, 주는 월~일) */
    from: string;
    to: string;
    /** 투표가 있던 날 · 그중 판정된 날 */
    votedDays: number;
    judgedDays: number;
    /** 참여한 사람 수(겹치지 않게) */
    participants: number;
    /** 다수 예측이 맞은 날 */
    majorityHitDays: number;
    /** 실제로 오른 날 · 내린 날 */
    upDays: number;
    downDays: number;
    /** 내 투표 수 · 맞힌 수 — 비회원이면 null */
    myVotes: number | null;
    myHits: number | null;
}

/** `GET /api/stock/vote/history?unit&before&size` — 최근 순. `nextBefore` 를 다음 요청의 `before` 로 보낸다(없으면 끝) */
export interface StockVoteHistory<T> {
    items: T[];
    nextBefore: string | null;
}
