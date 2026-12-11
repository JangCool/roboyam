-- 즐겨찾기에 메뉴 링크 항목도 담는다(board-favorites-contract 「메뉴 링크 항목 즐겨찾기 — 2026-12-12」).
-- 게시판과 링크 항목을 한 표 한 차례(sort_order)로 묶는다 — 한도 20개·순서가 둘을 합쳐 세기 때문(사용자 결정 2026-12-12).
--
-- · 한 줄은 게시판(board_id) 또는 공개 메뉴 main 의 링크 항목(menu_node_id = menu_nodes.id) 둘 중 하나만 가리킨다.
-- · menu_node_id 에는 FK 를 걸지 않는다: 관리자 메뉴 저장(MenuTreeStore#replace)이 그룹의 노드를 모두 지우고 같은 ID 로 다시 넣으므로
--   ON DELETE CASCADE 면 메뉴를 저장할 때마다 링크 즐겨찾기가 모두 지워지고, 일반 FK 면 메뉴 저장이 막힌다.
--   대신 조회 때 그 회원에게 보이는 공개 메뉴 main 의 링크 항목만 돌려주고(지워진·숨은 항목은 빠진다), 다음 저장(PUT 전체 교체) 때 줄이 정리된다.
--   노드 ID 는 Snowflake 라 다시 쓰이지 않는다.
-- · 기존 줄(게시판)은 그대로 둔다. 기존 (user_id, board_id) 유일 제약은 board_id 가 NULL 인 링크 줄끼리 부딪히지 않는다(NULL 은 서로 다름).

ALTER TABLE board_favorites ALTER COLUMN board_id DROP NOT NULL;
ALTER TABLE board_favorites ADD COLUMN menu_node_id bigint;
ALTER TABLE board_favorites
    ADD CONSTRAINT ck_board_favorites_target CHECK ((board_id IS NULL) <> (menu_node_id IS NULL));
-- 같은 링크 항목은 회원당 한 번
CREATE UNIQUE INDEX ux_board_favorites_user_menu_node ON board_favorites (user_id, menu_node_id) WHERE menu_node_id IS NOT NULL;

COMMENT ON COLUMN board_favorites.board_id IS '즐겨찾기한 게시판 — 링크 항목 줄이면 NULL(V327)';
COMMENT ON COLUMN board_favorites.menu_node_id IS '즐겨찾기한 공개 메뉴 main 의 링크(PATH) 항목 menu_nodes.id — FK 없음(메뉴 저장이 노드를 지우고 같은 ID 로 다시 넣는다), 조회 때 보이는 항목만(V327)';
COMMENT ON TABLE board_favorites IS '회원의 즐겨찾기 — 게시판 또는 메뉴 링크 항목 하나, (회원, 게시판)·(회원, 메뉴 항목) 유일, sort_order 작을수록 앞(V277·V327, board-favorites-contract)';
