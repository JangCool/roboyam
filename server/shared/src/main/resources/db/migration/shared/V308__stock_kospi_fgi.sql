-- 코스피 공포·탐욕 자체 지수(사용자 2026-12-08 「하이퍼리퀴드로 자체 공포탐욕 지수 만들어, 최대한 비슷하게」) — 국내 공식 재료(VKOSPI·풋콜·신고가 종목 수)는
-- 무료 + 상업적 재게시 허용 출처가 없어(KRX Open API 약관 제6조 ② 비상업 목적만), 키 없는 하이퍼리퀴드 코스피200 선물(xyz:KR200) 가격·펀딩비와
-- ECB 원/달러로 CNN 공포·탐욕과 같은 틀(지표마다 지난 기록 속 백분위 0~100 → 평균)로 계산한다. 화면에는 「아이로빗 자체 산출」로 보인다.
--
-- 한 줄 = 국내 업무일 하루의 한 시점. DAY = 정규장 마감(15:30 한국), NIGHT = 그날 밤 야간 시간대 끝(다음 날 06:00 한국). 선물은 주말·밤에도 거래되지만
-- 지수는 국장 업무일의 두 시점에만 계산한다(쉬는 날 움직임은 다음 업무일 값에 담긴다). 쓰기는 관리자 배치 stock-daily 의 kospi-fgi 단계(멱등 UPSERT),
-- 공개 사이트는 GET /api/stock/sentiment 로 읽기만 한다.
--
-- price      그 시점 xyz:KR200 가격(하이퍼리퀴드 원래 단위 — 비율만 쓴다). 지난 흐름 계산의 바탕이라 지수를 못 낸 줄도 남긴다.
-- funding    그 시점까지 24시간 펀딩비 평균(시간당 비율) — 없으면 NULL
-- value      지수 0~100(소수 한 자리) — 지표가 모자라면 NULL(값을 지어내지 않는다)
-- *_score    지표 점수 0~100(높을수록 탐욕) — 모멘텀(125일 평균 대비) · 변동성(20일 실현 변동성 ÷ 50일 평균, 높을수록 공포) ·
--            주가 강도(52주 범위 속 위치) · 롱·숏 쏠림(펀딩비 5일 평균) · 환율(ECB 원/달러, 높을수록 공포). 기록이 모자라면 NULL
CREATE TABLE stock_kospi_fgi (
    session_date     date          NOT NULL,
    session          varchar(5)    NOT NULL CHECK (session IN ('DAY', 'NIGHT')),
    price            numeric(18,6) NOT NULL CHECK (price > 0),
    funding          numeric(14,10) NULL,
    value            numeric(4,1)  NULL CHECK (value BETWEEN 0 AND 100),
    momentum_score   smallint      NULL CHECK (momentum_score BETWEEN 0 AND 100),
    volatility_score smallint      NULL CHECK (volatility_score BETWEEN 0 AND 100),
    strength_score   smallint      NULL CHECK (strength_score BETWEEN 0 AND 100),
    funding_score    smallint      NULL CHECK (funding_score BETWEEN 0 AND 100),
    fx_score         smallint      NULL CHECK (fx_score BETWEEN 0 AND 100),
    computed_at      timestamptz   NOT NULL,
    PRIMARY KEY (session_date, session)
);
