-- 주식 휴게소 게시판 이름·설명 바꾸기(사용자 2026-12-08 「주식 휴게소를 진화 대피소로 하자」 → 같은 날 「멘탈회복센터」로 다시 바꿈(시안 이미지 기준)) — 주소(stock-rest)와 휴게소 설정(rest_board_slugs)은 그대로.
-- 운영자가 이름을 바꾸지 않은 경우(아직 '주식 휴게소')만 바꾼다. 목록 이모지(☕)는 그대로 둔다 — 새 이모지는 사용자가 고르는 중(정해지면 따로).
-- 빈 DB 는 설치 프리셋(install-presets/irobit.structure.json · irobit.json)이 새 이름으로 만든다. 서버는 이 마이그레이션 뒤에 뜨므로 게시판·메뉴 캐시는 비어 있다.
UPDATE boards
   SET name = '멘탈회복센터', name_en = 'Mental Recovery Center', description = '주식으로 지친 개미들을 위한 휴식 공간. 유머, 짤, 사진, 화보, 일상 이야기를 나누며 잠시 투자 스트레스를 내려놓으세요.', updated_at = now()
 WHERE slug = 'stock-rest' AND name = '주식 휴게소';
