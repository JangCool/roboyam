-- 주식 페이지 서버 1차 + 실시간 추정가(docs/features/stock-page-contract.md 「서버 1차 범위」, 사용자 2026-12-07 「1차 + 실시간 추정가」).
-- 값은 키 없이 받는 공개 API 에서만 온다(사용자 2026-12-07 「가짜값을 보여주면 안 된다 — open api 로 볼 수 있는 항목으로만」): 하이퍼리퀴드 · ECB 기준환율 · alternative.me.
-- 바이낸스·업비트는 쓰지 않는다 — 두 거래소 약관이 서면 허락 없는 상업적 재표시(광고가 붙은 공개 사이트)를 막는다(업비트 Open API 이용약관 제5조 · 바이낸스 이용약관 24조, 2026-12-07 확인).
-- 키가 필요한 국내 공식 종가·환율 고시·금리(공공데이터포털·수출입은행·ECOS·FRED·EIA)는 다루지 않는다. 시드 값은 없다(빈 표에서 출발해 수집기가 채운다).
-- 수집은 관리자 서버만(실시간 = 몇 초마다 StockLiveScheduler, 지난 흐름·환율·투표 판정 = Java 배치 stock-daily), 공개 사이트 서버(api)는 이 표들을 읽기만 한다(투표·관심 항목만 쓴다).
-- 공시 소식(stock_disclosures)은 관리자 배치 stock-disclosure 가 DART 오픈API(무료 인증키 — 관리자 화면에서 넣어 stock_settings 에 암호문으로 둔다)로 채운다 — 키가 없으면 비어 있다.

-- 설정 1행 — 출처 켜기/끄기 · 가격 튐 기준 · 투표 질문 · 휴게소 게시판·보기 조건(운영자 설정 칸)
CREATE TABLE stock_settings (
    id                  smallint PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    hyperliquid_enabled boolean       NOT NULL DEFAULT true,
    -- 「마감 스냅샷 대비」가 이 % 밖이면 확인 중(값 숨김)
    jump_pct            numeric(6, 2) NOT NULL DEFAULT 15 CHECK (jump_pct > 0 AND jump_pct <= 100),
    -- 오늘의 투표 질문(운영자 문구 — 사용자 2026-12-07 「질문을 운영자가 바꿀 수 있게」). null = 기본 문구(번들 stock.vote.question)
    vote_question       varchar(100),
    -- 휴게소 사진 글을 모을 게시판 slug(쉼표로 여럿, 기본 = 산업·주식 게시판)
    rest_board_slugs    varchar(500)  NOT NULL DEFAULT 'stock',
    rest_access         varchar(10)   NOT NULL DEFAULT 'MEMBER' CHECK (rest_access IN ('ALL', 'MEMBER', 'ADULT')),
    -- 공시 소식(DART) 수집이 마지막으로 성공한 시각 — 수집 배치만 쓴다(운영자 저장은 이 칸을 건드리지 않는다). 최근 7일 안에 있어야 공개 화면에 공시 카드가 보인다
    disclosure_collected_at timestamptz,
    -- DART 오픈API 인증키 — SecretEncryptor(IROBIT_CRYPTO_KEY) 암호문만(택배 조회 키와 같은 방식). 화면에는 「설정됨」 여부·바꾼 시각·사람만 보인다. null = 키 없음(공시 수집 쉼)
    dart_key_cipher     text,
    dart_key_updated_at timestamptz,
    dart_key_updated_by bigint,
    updated_by          bigint,
    updated_at          timestamptz   NOT NULL DEFAULT now()
);
INSERT INTO stock_settings (id) VALUES (1);

-- 시세 항목(설정 표) — 묶음·차례·이름·출처, 실시간 항목의 거래소 심볼·배수. 거래소가 상품을 닫으면 운영자가 끈다(enabled)
CREATE TABLE stock_items (
    item_key     varchar(40)    PRIMARY KEY,
    group_key    varchar(10)    NOT NULL CHECK (group_key IN ('ESTIMATE', 'US', 'COIN')),
    sort_order   int            NOT NULL,
    item_type    varchar(10)    NOT NULL CHECK (item_type IN ('COIN', 'INDEX', 'STOCK')),
    name         varchar(60)    NOT NULL,
    name_en      varchar(80),
    code         varchar(20),
    market       varchar(2)     NOT NULL DEFAULT 'KR' CHECK (market IN ('KR', 'US')),
    ext_code     varchar(20),
    source       varchar(12)    NOT NULL CHECK (source IN ('HYPERLIQUID')),
    unit         varchar(3)     NOT NULL CHECK (unit IN ('KRW', 'PT', 'PCT', 'USD')),
    decimals     smallint       NOT NULL CHECK (decimals BETWEEN 0 AND 6),
    estimate     boolean        NOT NULL DEFAULT false,
    enabled      boolean        NOT NULL DEFAULT true,
    -- 하이퍼리퀴드 심볼(HIP-3 거래소는 「거래소:심볼」 — xyz:KR200, 기본 거래소는 BTC 처럼 그대로)
    hl_symbol    varchar(40)    NOT NULL,
    -- 값 = 무기한 선물 가격(달러) × 배수(× 원/달러, krw 일 때 — ECB 기준환율 stock_fx_rates)
    multiplier   numeric(18, 8) NOT NULL DEFAULT 1 CHECK (multiplier > 0),
    krw          boolean        NOT NULL DEFAULT false,
    updated_by   bigint,
    updated_at   timestamptz    NOT NULL DEFAULT now()
);

-- 최신 값(항목마다 1행) — 수집기가 몇 초마다 몰아 쓴다(UPSERT), API 서버 여러 대가 같은 표를 읽는다
CREATE TABLE stock_quotes (
    item_key   varchar(40)    PRIMARY KEY,
    value      numeric(20, 6) NOT NULL,
    -- 등락(%) — 기준(스냅샷)이 아직 없으면 null
    change_pct numeric(10, 4),
    checking   boolean        NOT NULL DEFAULT false,
    source     varchar(12)    NOT NULL,
    -- 등락 기준 = 그 항목의 가장 최근 스냅샷(stock_snapshots — 국내 15:30 · 미국 16:00 뉴욕 · 코인 매일 09:00 한국)
    ref_value  numeric(20, 6),
    ref_date   date,
    updated_at timestamptz    NOT NULL
);

-- 일봉(UTC 날짜 — 거래소 일봉과 같은 하루, 한국 09:00 시작) — 지난 흐름은 하이퍼리퀴드 캔들(candleSnapshot)에서 받고,
-- 그날 봉은 실시간 수집기가 갱신한다(고가/저가 합침 · 종가 = 마지막 값). 원화 항목은 그날 ECB 기준환율로 환산한다
CREATE TABLE stock_bars (
    item_key   varchar(40)    NOT NULL,
    bar_date   date           NOT NULL,
    open       numeric(20, 6) NOT NULL,
    high       numeric(20, 6) NOT NULL,
    low        numeric(20, 6) NOT NULL,
    close      numeric(20, 6) NOT NULL,
    -- 거래량(주 · 코인 개수) — 없는 항목은 null
    volume     bigint,
    -- 앞 봉 종가 대비 등락률(받은 캔들끼리 계산 — 앞 봉이 없으면 null)
    change_pct numeric(10, 4),
    PRIMARY KEY (item_key, bar_date)
);

-- 5분 흐름(야간 추정 선 · 실시간 항목) — 칸 = 5분의 시작 시각, 값 = 그 칸의 마지막 값. 14일 지난 줄은 stock-daily 가 지운다
CREATE TABLE stock_ticks (
    item_key varchar(40)    NOT NULL,
    tick_at  timestamptz    NOT NULL,
    value    numeric(20, 6) NOT NULL,
    PRIMARY KEY (item_key, tick_at)
);
CREATE INDEX stock_ticks_at_idx ON stock_ticks (tick_at);

-- 등락 기준 스냅샷(항목·날짜마다 1행) — 국내 항목은 업무일 15:30(한국), 미국 항목은 평일 16:00(뉴욕), 코인은 매일 09:00(한국 = UTC 00:00, 일봉이 열리는 순간) 때의 값.
-- 실시간 수집기가 그 시각 직후 찍고, 놓친 날은 하루 배치가 캔들로 메운다(마감 직전 5분 칸의 종가 · 코인은 일봉 시가). 등락 기준·야간 카드 주간 종가·투표 판정이 이 표를 본다
CREATE TABLE stock_snapshots (
    item_key  varchar(40)    NOT NULL,
    snap_date date           NOT NULL,
    value     numeric(20, 6) NOT NULL,
    -- LIVE 실시간 수집기 · CANDLE 5분 캔들로 메움
    origin    varchar(6)     NOT NULL CHECK (origin IN ('LIVE', 'CANDLE')),
    PRIMARY KEY (item_key, snap_date)
);

-- ECB 기준환율에서 교차 환산한 원/달러(하루 1행, 키 없음 — 원 ÷ 유로 기준 ÷ 달러 ÷ 유로 기준). 원화 추정가·코인 원화 환산·지난 일봉 환산이 쓴다
CREATE TABLE stock_fx_rates (
    rate_date date           PRIMARY KEY,
    usd_krw   numeric(14, 6) NOT NULL CHECK (usd_krw > 0)
);

-- 공포·탐욕 지수(하루 1행) — 코인만(alternative.me Crypto Fear & Greed, 키 없음, UTC 하루 기준). 국내 공포·탐욕·VIX·VKOSPI 는 키 없는 출처가 없어 두지 않는다
CREATE TABLE stock_fear_greed (
    target     varchar(4) NOT NULL CHECK (target IN ('COIN')),
    index_date date       NOT NULL,
    value      smallint   NOT NULL CHECK (value BETWEEN 0 AND 100),
    PRIMARY KEY (target, index_date)
);

-- 오늘의 투표(하루 1행 — 공개 사이트가 그날 처음 읽을 때 만든다). 판정 = 다음 국내 거래일(target_date) 코스피200 추정(k200-est) 15:30 스냅샷의
-- 바로 앞 스냅샷 대비 등락, 0 이면 무효(VOID). 비교할 스냅샷을 끝내 얻지 못하면 등락 없이 무효
CREATE TABLE stock_votes (
    id                bigint PRIMARY KEY,
    vote_date         date        NOT NULL UNIQUE,
    target_date       date        NOT NULL,
    -- 만들 때의 운영자 문구. null = 기본 문구(번들)
    question          varchar(100),
    up_count          int         NOT NULL DEFAULT 0 CHECK (up_count >= 0),
    down_count        int         NOT NULL DEFAULT 0 CHECK (down_count >= 0),
    result            varchar(4) CHECK (result IN ('UP', 'DOWN', 'VOID')),
    actual_change_pct numeric(10, 4),
    settled_at        timestamptz,
    created_at        timestamptz NOT NULL
);
CREATE INDEX stock_votes_unsettled_idx ON stock_votes (target_date) WHERE result IS NULL;

CREATE TABLE stock_vote_ballots (
    vote_id    bigint      NOT NULL REFERENCES stock_votes (id) ON DELETE CASCADE,
    user_id    bigint      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    choice     varchar(4)  NOT NULL CHECK (choice IN ('UP', 'DOWN')),
    -- 판정 뒤 맞혔나(무효 판정이면 null 그대로 — 적중·투표 수에 세지 않는다)
    hit        boolean,
    created_at timestamptz NOT NULL,
    PRIMARY KEY (vote_id, user_id)
);
CREATE INDEX stock_vote_ballots_user_idx ON stock_vote_ballots (user_id, vote_id);

-- 회원별 관심 항목(한도 30 — 서비스가 막는다)
CREATE TABLE stock_watchlist (
    user_id    bigint      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    item_key   varchar(40) NOT NULL,
    created_at timestamptz NOT NULL,
    PRIMARY KEY (user_id, item_key)
);

-- 경제 일정(운영자 입력 표 — 무료 공식 출처가 마땅치 않다)
CREATE TABLE stock_events (
    id         bigint PRIMARY KEY,
    event_date date         NOT NULL,
    -- 시각이 정해진 일정의 순간(하루 종일·미정이면 null)
    event_at   timestamptz,
    title      varchar(100) NOT NULL,
    country    varchar(2)   NOT NULL,
    importance varchar(8)   NOT NULL CHECK (importance IN ('HIGH', 'NORMAL', 'HOLIDAY')),
    created_by bigint,
    created_at timestamptz  NOT NULL,
    updated_at timestamptz  NOT NULL
);
CREATE INDEX stock_events_date_idx ON stock_events (event_date);

-- 공시 소식 — DART 오픈API 공시검색(list.json, 무료 인증키)에서 유가증권·코스닥의 「주요」 공시만(관리자 배치 stock-disclosure 가 넣는다). 7일 지난 줄은 지운다.
-- received_at = 처음 본 시각(목록은 접수 날짜만 준다) · 같은 접수번호는 다시 넣지 않는다. kind = 공시 이름으로 나눈 종류(StockDisclosureKinds)
CREATE TABLE stock_disclosures (
    rcp_no      varchar(14)  PRIMARY KEY,
    corp_name   varchar(100) NOT NULL,
    stock_code  varchar(6),
    report_nm   varchar(300) NOT NULL,
    kind        varchar(10)  NOT NULL CHECK (kind IN ('EARNINGS', 'ISSUE', 'BUYBACK', 'CONTRACT', 'ETC')),
    pblntf_ty   varchar(1)   NOT NULL,
    corp_cls    varchar(1)   NOT NULL CHECK (corp_cls IN ('Y', 'K')),
    rcept_dt    date         NOT NULL,
    received_at timestamptz  NOT NULL
);
CREATE INDEX stock_disclosures_received_idx ON stock_disclosures (received_at DESC, rcp_no DESC);

-- 시세 항목(설정 — 시세 값이 아니다). 키 없이 하이퍼리퀴드에서 실시간으로 받는 것만. 심볼은 2026-12-07 공개 시세로 확인했다
INSERT INTO stock_items (item_key, group_key, sort_order, item_type, name, name_en, code, market, ext_code, source, unit, decimals, estimate, hl_symbol, multiplier, krw)
VALUES
    -- 해외 추정가(국내 기초) — 종목은 원화 환산(ECB 기준환율에서 교차 환산한 원/달러)
    ('k200-est', 'ESTIMATE', 10, 'INDEX', '코스피200', 'KOSPI 200', 'KPI200', 'KR', NULL, 'HYPERLIQUID', 'PT', 2, true, 'xyz:KR200', 1, false),
    -- 한국 증시 ETF(뉴욕 상장, 달러) — 기초가 미국 시장이라 등락 기준은 뉴욕 16:00 스냅샷. 네이버 해외주식 코드(ext_code)는 화면 쪽 확인 뒤 넣는다
    ('ewy-est', 'ESTIMATE', 20, 'STOCK', '한국 증시 ETF(EWY)', 'MSCI Korea ETF (EWY)', 'EWY', 'US', NULL, 'HYPERLIQUID', 'USD', 2, true, 'xyz:EWY', 1, false),
    ('005930-est', 'ESTIMATE', 30, 'STOCK', '삼성전자', 'Samsung Electronics', '005930', 'KR', NULL, 'HYPERLIQUID', 'KRW', 0, true, 'xyz:SMSN', 1, true),
    ('000660-est', 'ESTIMATE', 40, 'STOCK', 'SK하이닉스', 'SK hynix', '000660', 'KR', NULL, 'HYPERLIQUID', 'KRW', 0, true, 'xyz:SKHX', 1, true),
    ('005380-est', 'ESTIMATE', 50, 'STOCK', '현대차', 'Hyundai Motor', '005380', 'KR', NULL, 'HYPERLIQUID', 'KRW', 0, true, 'xyz:HYUNDAI', 1, true),
    -- 미국(달러 그대로 — 기준은 뉴욕 16:00 스냅샷)
    ('spx-est', 'US', 10, 'INDEX', 'S&P 500', 'S&P 500', 'SPX', 'US', '.INX', 'HYPERLIQUID', 'USD', 2, true, 'xyz:SP500', 1, false),
    ('nvda-est', 'US', 30, 'STOCK', '엔비디아', 'NVIDIA', 'NVDA', 'US', 'NVDA.O', 'HYPERLIQUID', 'USD', 2, true, 'xyz:NVDA', 1, false),
    ('tsla-est', 'US', 40, 'STOCK', '테슬라', 'Tesla', 'TSLA', 'US', 'TSLA.O', 'HYPERLIQUID', 'USD', 2, true, 'xyz:TSLA', 1, false),
    ('aapl-est', 'US', 50, 'STOCK', '애플', 'Apple', 'AAPL', 'US', 'AAPL.O', 'HYPERLIQUID', 'USD', 2, true, 'xyz:AAPL', 1, false),
    ('msft-est', 'US', 60, 'STOCK', '마이크로소프트', 'Microsoft', 'MSFT', 'US', 'MSFT.O', 'HYPERLIQUID', 'USD', 2, true, 'xyz:MSFT', 1, false),
    ('amzn-est', 'US', 70, 'STOCK', '아마존', 'Amazon', 'AMZN', 'US', 'AMZN.O', 'HYPERLIQUID', 'USD', 2, true, 'xyz:AMZN', 1, false),
    ('googl-est', 'US', 80, 'STOCK', '알파벳', 'Alphabet', 'GOOGL', 'US', 'GOOGL.O', 'HYPERLIQUID', 'USD', 2, true, 'xyz:GOOGL', 1, false),
    ('meta-est', 'US', 90, 'STOCK', '메타', 'Meta', 'META', 'US', 'META.O', 'HYPERLIQUID', 'USD', 2, true, 'xyz:META', 1, false),
    -- 코인 — 하이퍼리퀴드 기본 거래소 무기한 가격(달러) × ECB 원/달러(원화 환산 참고값, 국내 거래소 체결가가 아니다). 등락 기준 = 매일 09:00(한국) 스냅샷
    ('btc', 'COIN', 10, 'COIN', '비트코인', 'Bitcoin', 'BTC', 'KR', NULL, 'HYPERLIQUID', 'KRW', 0, false, 'BTC', 1, true),
    ('eth', 'COIN', 20, 'COIN', '이더리움', 'Ethereum', 'ETH', 'KR', NULL, 'HYPERLIQUID', 'KRW', 0, false, 'ETH', 1, true);
