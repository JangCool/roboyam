-- AI 기자 「속보」(ai-news-reporter-contract 「속보」 — 2026-12-09 야선지지식 속보: 한국어 제목 + 한 줄 요약 + 원문 링크).
--   ① 뉴스 출처 종류에 BREAKING(속보 RSS)을 더한다 — 피드 주소는 RSS 와 같고, 항목은 기사 소재가 아니라 속보 글이 된다.
--      수집은 admin 서버 Java 배치 ai-news-breaking(기본 5분마다, 코드 카탈로그), 글 쓰기는 AI 회원 실행기(1분마다 — AiNewsBreakingWriter).
--   ② ai_member_settings.breaking_member_id — 속보 글을 쓰는 AI 계정(NULL = 속보 글을 쓰지 않음, 처음 값). 관리자 「뉴스 출처」에서 고른다.
--   ③ 기본 속보 출처 — 키 없이 받고 약관상 상업 사이트의 요약·재작성 + 링크 게시가 허용(퍼블릭 도메인)이거나 출처 표시 조건부인 공식 발표 피드만 넣는다
--      (2026-12-09 피드를 직접 열고 약관을 확인 — 연합뉴스·연합인포맥스·파이낸셜뉴스 RSS 는 상업 이용 금지, FinancialJuice 는 약관 없음, X(트위터)는 수집 금지라 넣지 않았다).
--      하루 몇 건인 것은 켜고(미 연준 · 유럽중앙은행 · 한국은행 · 미 경제분석국), 건수가 많은 DART 공시 · 영국 외교부는 꺼서 넣는다(켜면 AI 호출이 많아진다).
--      같은 주소의 출처가 이미 있으면 넣지 않는다. 순서는 지금 출처 맨 뒤.
ALTER TABLE ai_news_sources DROP CONSTRAINT ck_ai_news_sources_kind;
ALTER TABLE ai_news_sources ADD CONSTRAINT ck_ai_news_sources_kind CHECK (kind IN ('RSS', 'YOUTUBE', 'KEYWORD', 'BREAKING'));

ALTER TABLE ai_member_settings ADD COLUMN breaking_member_id bigint NULL REFERENCES ai_member_profiles (id) ON DELETE SET NULL;
COMMENT ON COLUMN ai_member_settings.breaking_member_id IS '속보 글을 쓰는 AI 계정(V315) — NULL 이면 속보 글을 쓰지 않는다(속보 출처 수집은 그대로)';

DO
$$
DECLARE
    v_base  bigint := ((greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000)) << 22) | (1021::bigint << 12);
    v_now   timestamptz := now();
    v_order int := (SELECT coalesce(max(sort_order), 0) FROM ai_news_sources);
    v_row   record;
BEGIN
    FOR v_row IN
        SELECT *
          FROM (VALUES (1, '미 연준 보도자료', 'https://www.federalreserve.gov/feeds/press_all.xml', true),
                       (2, '유럽중앙은행 보도자료', 'https://www.ecb.europa.eu/rss/press.html', true),
                       (3, '한국은행 보도자료', 'https://www.bok.or.kr/portal/bbs/B0000501/news.rss?menuNo=201264', true),
                       (4, '미 경제분석국(BEA)', 'https://apps.bea.gov/rss/rss.xml', true),
                       (5, 'DART 최근 공시', 'https://dart.fss.or.kr/api/todayRSS.xml', false),
                       (6, '영국 외교부(GOV.UK)', 'https://www.gov.uk/search/news-and-communications.atom?organisations%5B%5D=foreign-commonwealth-development-office', false)
               ) AS s (ord, name, address, enabled)
         ORDER BY ord
    LOOP
        CONTINUE WHEN EXISTS (SELECT 1 FROM ai_news_sources WHERE btrim(address) = v_row.address);
        v_order := v_order + 1;
        INSERT INTO ai_news_sources (id, kind, name, address, enabled, sort_order, created_at, created_by, updated_at, updated_by)
        VALUES (v_base | v_row.ord, 'BREAKING', v_row.name, v_row.address, v_row.enabled, v_order, v_now, NULL, v_now, NULL);
    END LOOP;
END
$$;
