-- 메뉴 항목 아이콘(사용자 2026-12-08 — 멘탈회복센터 메뉴의 점(●) 대신 심장 박동(heartbeat) 선 아이콘).
--
-- icon : NULL = 아이콘 없음(점 그대로). Tabler 선 아이콘 이름 — 고를 수 있는 목록은 서버 상수 MenuItemIcons
--        (cloud-rain · droplet · umbrella · flame · star · heart · heartbeat · bolt · sparkles · gift · crown · trophy · leaf · trending-up · presentation-analytics · speakerphone). 검사는 서버(MenuTreeValidator)가 한다 —
--        목록이 늘어도 마이그레이션 없이 따라가도록 DB 검사는 길이만 둔다. 항목(ITEM)만 쓴다(폴더는 서버가 NULL 로 저장).
--        아이콘 색은 화면이 항목의 점 색(게시판 항목은 게시판 표시색, 그 밖은 dot_color)으로 칠한다.
ALTER TABLE menu_nodes ADD COLUMN icon varchar(32) NULL;
