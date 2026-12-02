-- 팁·강좌 나누기 뒤정리(사용자 결정 2026-12-02 — 운영은 관리자 API 로 먼저 적용, tips-contract 「팁·강좌 나누기」·trial-group-contract 「체험단 기본 후기 게시판」).
-- 사용기 게시판(slug review)을 지웠다(설치 프리셋 irobit.structure.json 도 같은 커밋 묶음). 이미 설치된 DB 용 — 조건부·멱등이고, 운영자가 이미 고친 값은 건드리지 않는다.
--   1) 칭호 「리뷰어」(title_key reviewer, V240): 조건이 아직 사용기 게시판을 가리키면(연결 게시판 slug·ID 또는 글 조건의 boardSlug·boardId)
--      심사 = 운영자만, 연결 게시판 없음, 조건 = [정식(REGULAR) 이상, 글 3편(게시판 무관)]. 구매 인증 1편 조건은 뺀다(구매 인증을 받는 게시판이 없어졌다). 단계(TRIAL_KEPT 3/10/30)는 그대로.
--   2) 가젯 페이지 key tips(/p/tips, 「팁·강좌」 폴더)의 처음 배치(initial_layout — 테마 배치가 없을 때 쓰는 한 벌): 가젯 하나씩, 지금 값이 설치 때 값 그대로일 때만
--      사용기 카드(BOARD_CARDS ["review"]) → 강좌 카드(["lecture"], pi-book, 더보기 /boards/lecture), 「팁·강좌·사용기 인기글·최신글」 → 「팁·강좌 …」, 갤러리 「팁과강좌」 → 「팁」.
--      자리(items)는 그대로(V289). 서버는 이 마이그레이션 뒤에 뜨므로 캐시는 비어 있다.

-- 1) 리뷰어 칭호
UPDATE titles t
   SET reviewer   = 'OPERATOR',
       board_id   = NULL,
       board_slug = NULL,
       conditions = '[{"type":"GRADE_AT_LEAST","gradeKey":"REGULAR"},{"type":"POSTS","value":3}]'::jsonb,
       updated_at = now()
 WHERE t.title_key = 'reviewer'
   AND (t.board_slug = 'review'
        OR t.board_id IN (SELECT b.id FROM boards b WHERE b.slug = 'review')
        OR t.board_id = 111996248331915264 -- 아이로빗 구성의 사용기 게시판(지워졌으면 외래 키가 NULL 로 만든다 — 아래 조건 JSON 으로도 찾는다)
        OR t.conditions @> '[{"type":"POSTS","boardSlug":"review"}]'::jsonb
        OR t.conditions @> '[{"type":"POSTS","boardId":"111996248331915264"}]'::jsonb
        OR EXISTS (SELECT 1 FROM jsonb_array_elements(t.conditions) c JOIN boards b ON b.id::text = c ->> 'boardId' WHERE c ->> 'type' = 'POSTS' AND b.slug = 'review'));

-- 2) 가젯 페이지 tips 처음 배치 — 바꿀 가젯(설치 때 값 → 새 값)
WITH swap (old_g, new_g) AS (VALUES
    ('{"id":"seed-1","icon":"pi-chart-line","type":"POST_LIST","title":"팁·강좌·사용기 인기글","config":{"meta":["BOARD","COMMENTS","TIME"],"sort":"POPULAR","count":10,"boardIds":[],"rowStyle":"RANK","boardScope":"FOLDER","periodTabs":true},"tabler":"flame"}'::jsonb,
     '{"id":"seed-1","icon":"pi-chart-line","type":"POST_LIST","title":"팁·강좌 인기글","config":{"meta":["BOARD","COMMENTS","TIME"],"sort":"POPULAR","count":10,"boardIds":[],"rowStyle":"RANK","boardScope":"FOLDER","periodTabs":true},"tabler":"flame"}'::jsonb),
    ('{"id":"seed-2","icon":"pi-th-large","more":{"to":"/boards/review","label":null},"type":"BOARD_CARDS","title":"사용기","config":{"columns":"AUTO","boardIds":["review"],"cardHead":false,"perBoard":4,"boardScope":"PICK"}}'::jsonb,
     '{"id":"seed-2","icon":"pi-book","more":{"to":"/boards/lecture","label":null},"type":"BOARD_CARDS","title":"강좌","config":{"columns":"AUTO","boardIds":["lecture"],"cardHead":false,"perBoard":4,"boardScope":"PICK"}}'::jsonb),
    ('{"id":"seed-3","icon":"pi-clock","type":"POST_LIST","title":"팁·강좌·사용기 최신글","config":{"meta":["BOARD","COMMENTS","TIME"],"sort":"LATEST","count":16,"columns":2,"boardIds":[],"rowStyle":"HEADLINE","boardScope":"FOLDER"}}'::jsonb,
     '{"id":"seed-3","icon":"pi-clock","type":"POST_LIST","title":"팁·강좌 최신글","config":{"meta":["BOARD","COMMENTS","TIME"],"sort":"LATEST","count":16,"columns":2,"boardIds":[],"rowStyle":"HEADLINE","boardScope":"FOLDER"}}'::jsonb),
    ('{"id":"seed-4","icon":"pi-images","more":{"to":"/boards/tip","label":null},"type":"GALLERY","title":"팁과강좌","config":{"count":8,"boardIds":["tip"],"boardScope":"PICK"},"tabler":"photo-video"}'::jsonb,
     '{"id":"seed-4","icon":"pi-images","more":{"to":"/boards/tip","label":null},"type":"GALLERY","title":"팁","config":{"count":8,"boardIds":["tip"],"boardScope":"PICK"},"tabler":"photo-video"}'::jsonb)
), next AS (
    SELECT p.id, jsonb_agg(coalesce(s.new_g, g.elem) ORDER BY g.ord) AS gadgets, count(s.new_g) AS changed
      FROM gadget_pages p
      CROSS JOIN LATERAL jsonb_array_elements(p.initial_layout -> 'gadgets') WITH ORDINALITY AS g (elem, ord)
      LEFT JOIN swap s ON s.old_g = g.elem
     WHERE p.page_key = 'tips' AND jsonb_typeof(p.initial_layout -> 'gadgets') = 'array'
     GROUP BY p.id
)
UPDATE gadget_pages p
   SET initial_layout = jsonb_set(p.initial_layout, '{gadgets}', n.gadgets)
  FROM next n
 WHERE p.id = n.id AND n.changed > 0;
