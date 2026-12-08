-- 메뉴 항목 점 색(사용자 2026-12-08 「공시 소식에서 색상 넣으라니까」 — 사이드 메뉴에서 게시판 항목은 게시판 표시색 점이 있는데 주소·내장 항목은 점이 없다).
--
-- dot_color : NULL = 없음. 값 규칙은 text_color(V186)와 같다 — 게시판 표시색 13색 키(BoardFields.COLORS) 또는 #RRGGBB(대문자로 정리해 저장).
--             검사는 서버(MenuTreeValidator — MenuRules.textColorProblem 재사용)가 한다. 색이 늘어도 마이그레이션 없이 따라가도록 DB 검사는 길이만 둔다.
--             항목(ITEM)만 쓴다(폴더는 서버가 NULL 로 저장). 게시판 항목은 화면이 게시판 색을 먼저 쓴다.
ALTER TABLE menu_nodes ADD COLUMN dot_color varchar(16) NULL;
