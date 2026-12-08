-- 주식 채팅 「/」 종목 고르기(사용자 2026-12-08 확정) — 국내 상장사 목록. 관리자 배치 stock-corp-sync 가 DART 오픈API 로 채운다.
-- 1) corpCode.xml(전체 회사 고유번호 목록 zip)에서 종목코드(stock_code)가 6자리인 줄만 넣고 고친다 — 상장폐지 회사도 섞여 있다.
-- 2) company.json(기업개황)의 corp_cls 로 상장 여부를 정한다: Y=유가증권 · K=코스닥 · N=코넥스 → listed = true, E=기타(폐지 등) → false.
--    오늘 목록에서 빠진 종목코드도 listed = false(줄은 지우지 않는다 — 이미 채팅에 붙은 종목의 이름을 계속 보인다).
-- dart_modified = corpCode.xml 의 modify_date(바뀌면 배치가 checked_at 을 비워 다시 확인한다). checked_at = company.json 으로 corp_cls 를 확인한 시각.
-- 채팅 메시지의 종목 키(stock_chat_messages.stock_key)는 상장사면 'kr:' + 종목코드다(시세 항목 stock_items 의 키와 겹치지 않는다).

CREATE TABLE stock_corps (
    stock_code    varchar(6)   PRIMARY KEY,
    corp_code     varchar(8)   NOT NULL,
    name          varchar(100) NOT NULL,
    name_en       varchar(200) NULL,
    corp_cls      varchar(1)   NULL,
    listed        boolean      NOT NULL DEFAULT false,
    dart_modified date         NULL,
    checked_at    timestamptz  NULL,
    updated_at    timestamptz  NOT NULL DEFAULT now()
);
