-- AI 기자 「외신 속보」(ai-news-reporter-contract 「외신 속보」 — 사용자 2026-12-11 「외신 속보도 받아오고, 주로 미국 경제지에서 주식·경제·세계 외교 관련, 5줄 요약 번역, 핵심만」).
--   ① 뉴스 출처 종류에 WORLD(외신 속보 RSS)를 더한다 — 피드 주소는 RSS 와 같고, 속보 배치(ai-news-breaking)가 함께 받는다.
--      글은 AI 회원 실행기(AiNewsBreakingWriter)가 속보 계정으로 쓴다: 모인 후보 중 중요한 것만 골라 시간당 최대 3건, 한국어 제목 + 5줄 요약(번역) + 원문 링크.
--   ② 기본 외신 출처(키 없이 열리는 것을 2026-12-11 확인) — CNBC 4 · WSJ 3 · 마켓워치 1 · NYT 2. 모두 켜서 넣는다(관리자 「뉴스 출처」에서 끌 수 있다).
--      같은 주소의 출처가 이미 있으면 넣지 않는다. 순서는 지금 출처 맨 뒤.
ALTER TABLE ai_news_sources DROP CONSTRAINT ck_ai_news_sources_kind;
ALTER TABLE ai_news_sources ADD CONSTRAINT ck_ai_news_sources_kind CHECK (kind IN ('RSS', 'YOUTUBE', 'KEYWORD', 'BREAKING', 'WORLD'));

DO
$$
DECLARE
    v_base  bigint := ((greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000)) << 22) | (1022::bigint << 12);
    v_now   timestamptz := now();
    v_order int := (SELECT coalesce(max(sort_order), 0) FROM ai_news_sources);
    v_row   record;
BEGIN
    FOR v_row IN
        SELECT *
          FROM (VALUES (1, 'CNBC 주요 뉴스', 'https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=100003114'),
                       (2, 'CNBC 경제', 'https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=20910258'),
                       (3, 'CNBC 시장', 'https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=15839069'),
                       (4, 'CNBC 세계', 'https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=100727362'),
                       (5, 'WSJ 시장', 'https://feeds.content.dowjones.io/public/rss/RSSMarketsMain'),
                       (6, 'WSJ 세계', 'https://feeds.content.dowjones.io/public/rss/RSSWorldNews'),
                       (7, 'WSJ 경제', 'https://feeds.content.dowjones.io/public/rss/socialeconomyfeed'),
                       (8, '마켓워치 주요 뉴스', 'https://feeds.content.dowjones.io/public/rss/mw_topstories'),
                       (9, 'NYT 비즈니스', 'https://rss.nytimes.com/services/xml/rss/nyt/Business.xml'),
                       (10, 'NYT 세계', 'https://rss.nytimes.com/services/xml/rss/nyt/World.xml')
               ) AS s (ord, name, address)
         ORDER BY ord
    LOOP
        CONTINUE WHEN EXISTS (SELECT 1 FROM ai_news_sources WHERE btrim(address) = v_row.address);
        v_order := v_order + 1;
        INSERT INTO ai_news_sources (id, kind, name, address, enabled, sort_order, created_at, created_by, updated_at, updated_by)
        VALUES (v_base | v_row.ord, 'WORLD', v_row.name, v_row.address, true, v_order, v_now, NULL, v_now, NULL);
    END LOOP;
END
$$;
