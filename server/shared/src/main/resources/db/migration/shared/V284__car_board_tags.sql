-- 자동차(car) 게시판에서 글 태그를 쓰게 한다(사용자 2026-12-01 「자동차도 태그 넣을 수 있게 해줘」 — post-tags-contract, V215 의 news·tip·review 와 같은 칸).
-- boards.tags_enabled 가 null(= 사이트 기본, 꺼짐)이면 켠다. 새 설치는 설치 프리셋(irobit.structure.json, 같은 커밋). 서버는 이 마이그레이션 뒤에 뜨므로 게시판 캐시는 비어 있다.
UPDATE boards SET tags_enabled = true, updated_at = now()
 WHERE slug = 'car' AND tags_enabled IS NULL;
