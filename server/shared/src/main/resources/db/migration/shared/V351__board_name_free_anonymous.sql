-- 게시판 이름에서 「게시판」을 뺀다(사용자 2026-12-14): 자유 게시판 → 자유, 익명 게시판 → 익명.
-- 운영자가 이미 다른 이름으로 바꿨으면 그대로 둔다(옛 기본 이름일 때만). 다시 돌려도 안전하다.
UPDATE boards
   SET name = '자유',
       name_en = CASE WHEN name_en = 'Free board' THEN 'Free' ELSE name_en END,
       updated_at = now()
 WHERE slug = 'free' AND name = '자유 게시판';

UPDATE boards
   SET name = '익명',
       updated_at = now()
 WHERE slug = 'anonymous' AND name = '익명 게시판';

-- 커뮤니티 페이지의 「자유 게시판」 카드 가젯 제목도 같게
UPDATE home_gadgets
   SET title = '자유'
 WHERE title = '자유 게시판';

UPDATE gadget_pages
   SET initial_layout = replace(initial_layout::text, '"title": "자유 게시판"', '"title": "자유"')::jsonb
 WHERE initial_layout::text LIKE '%"title": "자유 게시판"%';
