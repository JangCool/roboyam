-- 주식 페이지 경제 일정 자동 채우기(사용자 2026-12-08 「4개 국가 정보 데이터 가져올 수 있으면 가져와」) — 관리자 배치 stock-event-sync 가 공식 출처
-- (FOMC·BEA PCE·ECB·BOJ·한국은행 금통위 일정 페이지)와 규칙 계산(한국 증시 휴장·코스피200 동시만기·뉴욕증시 휴장·조기폐장)으로 stock_events 를 채운다.
-- source = 줄을 누가 관리하나: OPERATOR(운영자 입력·V311 씨앗 — 배치가 절대 건드리지 않는다) | AUTO(배치가 넣은 줄 — 같은 source_key 로 다시 받으면 날짜·시각·제목을 고친다).
-- 운영자가 관리자 화면에서 AUTO 줄을 고치면 OPERATOR 로 바뀐다(source_key 는 남겨 배치가 같은 일정을 다시 넣지 않게 한다).
-- source_key = 출처 안에서 일정 하나를 가리키는 키(예: FOMC:2027-01-27 · NYSE:2027-04-02:CLOSED · KRX:2027-05-01 · K200:2027-03-11). 운영자가 처음 넣은 줄은 NULL.
-- 기존 줄(V311 씨앗 포함)은 모두 OPERATOR 로 둔다.

ALTER TABLE stock_events
    ADD COLUMN source     varchar(20)  NOT NULL DEFAULT 'OPERATOR' CHECK (source IN ('OPERATOR', 'AUTO')),
    ADD COLUMN source_key varchar(120);

CREATE UNIQUE INDEX stock_events_source_key_uq ON stock_events (source_key) WHERE source_key IS NOT NULL;
