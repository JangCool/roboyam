-- 불장연구소(주식) 채팅방 지수 소식 · 증권 속보(사용자 2026-12-16 「이대로 개발해」).

-- 1) 증권 속보 출처 — 연합뉴스 증권 피드(market.xml). 지수 급락 출발 · 사이드카 같은 증권 속보는 전체 기사 피드(news.xml, V353)에 없고 여기에만 나온다.
--    V353 과 같은 틀: 속보 출처(BREAKING)로 넣고, 수집기가 제목이 「[속보]」로 시작하는 항목만 받는다(AiNewsFeeds.headlineBreakingOnly — 연합뉴스 주소면 모두).
--    같은 기사가 news.xml 과 market.xml 에 함께 오르지만 기사 주소가 같다 — 수집 항목은 링크가 고유(V228 ux_ai_news_items_link)라 한 번만 받고 속보 글도 한 번만 생긴다.
--    같은 주소의 출처가 이미 있으면 넣지 않는다. 순서는 지금 출처 맨 뒤.
DO
$$
DECLARE
    v_id    bigint := ((greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000)) << 22) | (1021::bigint << 12) | 8;
    v_now   timestamptz := now();
    v_order int := (SELECT coalesce(max(sort_order), 0) FROM ai_news_sources);
BEGIN
    IF NOT EXISTS (SELECT 1 FROM ai_news_sources WHERE btrim(address) = 'https://www.yna.co.kr/rss/market.xml') THEN
        INSERT INTO ai_news_sources (id, kind, name, address, enabled, sort_order, created_at, created_by, updated_at, updated_by)
        VALUES (v_id, 'BREAKING', '연합뉴스 증권 속보', 'https://www.yna.co.kr/rss/market.xml', true, v_order + 1, v_now, NULL, v_now, NULL);
    END IF;
END
$$;

-- 2) 채팅 인용 카드 종류 INDEX(지수 소식) — 관리자 서버의 상시 작업 stock-index-feed 가 연합뉴스 증권 피드의 지수 줄을 골라 글자 없이 카드만 올린다.
--    quote_ref = 종류 키(KOSPI_OPEN · KOSPI_CLOSE · KOSDAQ_OPEN · KOSDAQ_CLOSE · NY_CLOSE) · quote_title = 기사 제목 · quote_source = 연합뉴스 · quote_url = 기사 원문
--    · quote_tone = RED(오름) · BLUE(내림) · GRAY(그 밖). 회원이 보내는 인용에는 없다(서버가 쓰는 글).
--    V317 의 열 CHECK(이름은 PostgreSQL 이 붙임)를 찾아 지우고 이름 있는 제약으로 다시 건다.
DO
$$
DECLARE
    r record;
BEGIN
    FOR r IN
        SELECT conname
        FROM pg_constraint
        WHERE conrelid = 'stock_chat_messages'::regclass
          AND contype = 'c'
          AND pg_get_constraintdef(oid) LIKE '%quote_kind%'
          AND pg_get_constraintdef(oid) LIKE '%FEARGREED%'
    LOOP
        EXECUTE format('ALTER TABLE stock_chat_messages DROP CONSTRAINT %I', r.conname);
    END LOOP;
END
$$;
ALTER TABLE stock_chat_messages
    ADD CONSTRAINT ck_stock_chat_messages_quote_kind CHECK (quote_kind IN ('POST', 'DISCLOSURE', 'EVENT', 'MARKET', 'FEARGREED', 'VOTE', 'INDEX'));

-- 3) 지수 카드를 올린 기록 — 종류 키 · 한국 날짜(기사 발행 시각 기준)마다 한 번만(관리자 서버가 여러 대여도 · 다시 띄워도).
--    올리기 트랜잭션이 먼저 이 줄을 INSERT … ON CONFLICT DO NOTHING 으로 잡고, 잡았을 때만 채팅 메시지를 넣는다.
--    message_id 는 FK 를 두지 않는다(채팅 메시지는 30일 뒤 지워진다 — 기록은 다시 올리지 않게 남긴다, 하루 5줄).
CREATE TABLE stock_chat_index_posts (
    event_key  varchar(20) NOT NULL CHECK (event_key IN ('KOSPI_OPEN', 'KOSPI_CLOSE', 'KOSDAQ_OPEN', 'KOSDAQ_CLOSE', 'NY_CLOSE')),
    trade_date date        NOT NULL,
    message_id bigint      NOT NULL,
    title      varchar(300) NOT NULL,
    created_at timestamptz NOT NULL,
    PRIMARY KEY (event_key, trade_date)
);

-- 4) 상시 작업 켜기·끄기 줄(V356 과 같이 켜진 채로)
INSERT INTO worker_switches (worker_key, enabled, updated_at)
VALUES ('stock-index-feed', true, now())
ON CONFLICT (worker_key) DO NOTHING;
