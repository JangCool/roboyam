-- 멘탈회복센터 카드 1층·2층(stock-page-contract 「세션 정리 결정 — 1층·2층」, 사용자 2026-12-08 「1층·2층으로 넘겨」).
-- 한 목록(rest_board_slugs)을 시각 순으로 섞던 것을 층 둘로 나눈다.
--   · rest_board_slugs — 이제 1층(쉼터) 게시판 목록. 사진 없는 글도 빈 썸네일로 최근 8개.
--   · rest_floor2_slugs — 새 칸, 2층(영상·짤관) 게시판 목록. 사진 있는 글만 4개. 비우면 2층을 숨긴다. 기본값 'video'.
-- 이미 있는 줄: 1층 목록에 video 가 다른 게시판과 함께 있으면(V305 기본 'stock-rest,video') video 를 2층으로 옮긴다.
--   그 밖(운영자가 바꾼 목록 · video 만 있는 목록)은 1층을 그대로 두고 2층은 비운다(뜻밖에 2층이 생기지 않게).

ALTER TABLE stock_settings ADD COLUMN rest_floor2_slugs varchar(500) NOT NULL DEFAULT 'video';
ALTER TABLE stock_settings ALTER COLUMN rest_board_slugs SET DEFAULT 'stock-rest';

UPDATE stock_settings SET rest_floor2_slugs = '';

UPDATE stock_settings s
   SET rest_board_slugs  = array_to_string(array_remove(parts, 'video'), ','),
       rest_floor2_slugs = 'video'
  FROM (SELECT id, array(SELECT btrim(x) FROM unnest(string_to_array(rest_board_slugs, ',')) AS x WHERE btrim(x) <> '') AS parts FROM stock_settings) p
 WHERE s.id = p.id
   AND 'video' = ANY (p.parts)
   AND cardinality(array_remove(p.parts, 'video')) > 0;
