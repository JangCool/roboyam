-- 국내 속보 — 연합뉴스(ai-news-reporter-contract 「속보와 일반 뉴스 몫 나누기」 · 「국내 언론 속보」, 사용자 2026-12-14 「국내 언론에서도 속보 나오게, 연합뉴스 속보」).
--   연합뉴스는 속보 전용 RSS 가 없어 전체 기사 피드(news.xml)를 속보 출처(BREAKING)로 넣고, 수집기가 제목이 「[속보]」로 시작하는 항목만 받는다(AiNewsFeeds.headlineBreakingOnly).
--   약관: 연합뉴스 RSS 는 비상업·AI 활용 제한 조건이 있다(2026-12-09 계약 「넣지 않음」) — 사용자가 알고 넣기로 정함(외신과 같은 판단). 문제가 되면 관리자 「뉴스 출처」에서 끈다.
--   같은 주소의 출처가 이미 있으면 넣지 않는다. 순서는 지금 출처 맨 뒤.
DO
$$
DECLARE
    v_id    bigint := ((greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000)) << 22) | (1021::bigint << 12) | 7;
    v_now   timestamptz := now();
    v_order int := (SELECT coalesce(max(sort_order), 0) FROM ai_news_sources);
BEGIN
    IF NOT EXISTS (SELECT 1 FROM ai_news_sources WHERE btrim(address) = 'https://www.yna.co.kr/rss/news.xml') THEN
        INSERT INTO ai_news_sources (id, kind, name, address, enabled, sort_order, created_at, created_by, updated_at, updated_by)
        VALUES (v_id, 'BREAKING', '연합뉴스 속보', 'https://www.yna.co.kr/rss/news.xml', true, v_order + 1, v_now, NULL, v_now, NULL);
    END IF;
END
$$;
