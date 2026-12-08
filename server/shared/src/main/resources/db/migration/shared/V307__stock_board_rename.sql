-- 산업·주식 게시판 이름 바꾸기(사용자 2026-12-08 「산업+주식을 개미 광장으로」) — 주소(stock)·설명·투자 고지·말머리는 그대로.
-- 운영자가 이름을 바꾸지 않은 경우(아직 '산업·주식')만 바꾼다. 소모임 게시판(stock-groups 「산업·주식 소모임」)과 소모임 분류 이름은 그대로 둔다.
-- 빈 DB 는 설치 프리셋(install-presets/irobit.structure.json · irobit.json)이 새 이름으로 만든다. 서버는 이 마이그레이션 뒤에 뜨므로 게시판·메뉴 캐시는 비어 있다.
UPDATE boards
   SET name = '개미 광장', name_en = 'Ant Square', updated_at = now()
 WHERE slug = 'stock' AND name = '산업·주식';
