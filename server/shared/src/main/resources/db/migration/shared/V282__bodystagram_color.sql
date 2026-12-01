-- 몸스타그램(frontback) 게시판 색 — RED(사용자 2026-12-01 「몸스타그램 게시판 색상 지정해줘」). 커뮤니티 주제 게시판에서 아직 안 쓰는 색 중 운동·여름 느낌.
-- 색이 비어 있을 때만 넣는다(운영자가 고른 색은 그대로). 새 설치는 설치 프리셋(irobit.structure.json, 같은 커밋). 서버는 이 마이그레이션 뒤에 뜨므로 게시판 캐시는 비어 있다.
UPDATE boards SET color = 'RED', updated_at = now()
 WHERE slug = 'frontback' AND color IS NULL;
