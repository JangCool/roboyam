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

/** 공포·탐욕 지수 대상 — `KR` 국장(전일, 자체 계산) · `COIN` 코인(실시간) */
export type StockFearGreedTarget = 'KR' | 'COIN';

export interface StockFearGreed {
    target: StockFearGreedTarget;
    /** 0~100 */
    value: number;
    yesterday: number;
    weekAgo: number;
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
}

/** 커뮤니티 화제 종목 한 줄(언급 24시간, 등락은 시세 목록과 같은 값 — 기준이 없으면 null) — 많이 언급된 차례 */
export interface StockBuzzItem {
    /** 시세 목록의 항목 키(누르면 그 항목을 고른다) */
    key: string;
    name: string;
    nameEn: string | null;
    mentions: number;
    changePct: number | null;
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
}

/** 채팅 한 줄 */
export interface StockChatMessage {
    id: string;
    nickname: string;
    level: number;
    /** 종목 태그 — 없으면 null */
    stock: StockChatStock | null;
    text: string;
    createdAt: string;
    /** 내가 보낸 것 */
    mine: boolean;
}

/** `GET /api/stock/chat?after` — 최근 메시지(오래된 차례) · 접속 수 · 종목 태그 목록. `after` 를 주면 그 뒤 새 메시지만 */
export interface StockChat {
    online: number;
    stocks: StockChatStock[];
    items: StockChatMessage[];
}

/** `POST /api/stock/chat` 요청 — 200자, 3초에 한 번(서버가 다시 막는다) */
export interface StockChatSendRequest {
    text: string;
    stockKey: string | null;
}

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

/** 휴게소 사진 글 한 칸 */
export interface StockRestPost {
    id: string;
    title: string;
    /** 게시판 이름(전방 · 후방) */
    boardName: string;
    boardNameEn: string | null;
    /** 대표 사진 — 없으면 null(화면이 빈 사진 칸을 그린다) */
    imageUrl: string | null;
    likeCount: number;
    commentCount: number;
}

/** `GET /api/stock/rest` — 휴게소. 막혀도 칸 수만큼 받는다(화면이 흐리게 덮는다 — 서버가 막을 때는 사진 주소를 비워 보낼 후보) */
export interface StockRestList {
    access: StockRestAccess;
    /** 「더보기」가 가는 게시판 — 아직 없으면 null */
    boardSlug: string | null;
    items: StockRestPost[];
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

/** 주식 페이지가 쓰는 게시판 하나 */
export interface StockBoardRef {
    slug: string;
    name: string;
    nameEn: string | null;
}

/** `GET /api/stock/boards` — 이야기(산업·주식) · 정보 · 휴게소 게시판(관리자 설정). 꺼졌거나 없는 게시판은 null 이거나 목록에서 빠진다 */
export interface StockBoards {
    talk: StockBoardRef | null;
    info: StockBoardRef | null;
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
