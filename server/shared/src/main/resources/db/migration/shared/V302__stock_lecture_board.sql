-- 주식 페이지 게시판 3차(stock-page-contract — 사용자 2026-12-08 「주식 강좌 게시판 만들고 말머리는 주식기초 · 차트분석 · 재무분석 · 투자기법 · 실전투자 · 강좌·자료」
-- 「주식 정보 게시판 없애고 산업+주식 게시판을 연결해」).
--
-- ① stock_settings.info_board_slug — 정보 게시판을 산업·주식으로: 'stock-info' 인 줄은 'stock', 칸 기본값도 'stock'.
-- ② 주식 정보(stock-info) 지우기 — 관리자 게시판 지우기(BoardService#delete)와 같은 기준·순서:
--    글이 한 줄도 없고(지운 글 포함 — 관리자 지우기는 지운 글을 함께 지우지만 여기선 남기는 쪽으로) 소모임·체험단이 가리키지 않으면
--    공개 메뉴 모든 그룹의 이 게시판 항목을 지우고 연결 폴더는 연결만 비운 뒤(MenuBoardLinker#boardDeleted — 바뀐 그룹 버전 +1) 게시판을 지운다
--    (말머리·즐겨찾기·스텝 등은 FK CASCADE). 뒤 게시판 차례와 메뉴 형제 차례를 1 씩 당긴다.
--    글이 있거나 지울 수 없으면 끈다(active = false — 목록·메뉴에서 빠지고 글은 남는다).
-- ③ 주식 강좌(stock-lecture) 만들기 — V301 과 같은 조건·방식: 설치된 DB(installation COMPLETED · 프리셋 적용 · 아이로빗 프리셋 · 산업·주식 게시판 있음)에서
--    같은 주소나 이름이 없을 때만. 빈 DB 는 설치 프리셋(install-presets/irobit.structure.json · irobit.json)이 만든다.
--    · 일반 게시판 · 목록형(보기 바꾸기 없음 — 산업·주식과 같다) · 투자 유의 문구 켬 · 색 PURPLE · 목록 이모지 📚 · 그 밖 칸은 NULL(게시판 기본 설정).
--    · 차례는 산업·주식 바로 뒤(뒤 게시판 차례를 1 민다).
--    · 말머리: 공통 4개(질문·후기·잡담·공지[운영진 전용], 모두 끔) + 고유(차례 10부터, 사용자 지시 이름 그대로 — 4~5자라 V301 의 「3자 이내」를 따르지 않는다.
--      서버 한도는 board_prefixes.name 20자 · BoardFields.PREFIX_NAME_MAX 20) 주식기초(GREEN) · 차트분석(BLUE) · 재무분석(INDIGO) · 투자기법(PURPLE) · 실전투자(AMBER) · 강좌·자료(SLATE).
--    · 공개 메뉴 main — 산업·주식 항목이 있는 자리마다 바로 뒤(뒤 형제 차례를 1 민다). 보이기·대상·최소 등급·바로가기 여부는 산업·주식 항목을 따르고 모바일 탭은 끈다.
--      넣었으면 main 트리 버전을 1 올린다.
-- ID 는 그 시각의 Snowflake(EPOCH 2026-01-01 UTC, 노드 1023 — 마이그레이션용 노드, V211·V301 과 같은 방식) + 순번(같은 표에 이미 있으면 건너뛴다).
-- 서버는 이 마이그레이션 뒤에 뜨므로 게시판·메뉴 캐시는 비어 있다.

ALTER TABLE stock_settings ALTER COLUMN info_board_slug SET DEFAULT 'stock';
UPDATE stock_settings SET info_board_slug = 'stock' WHERE info_board_slug = 'stock-info';

-- ② 주식 정보 지우기 · 끄기
DO $stockinfo$
DECLARE
    v_info record;
    v_node record;
    v_sets varchar[];
    v_now  timestamptz := now();
BEGIN
    SELECT b.id, b.sort_order INTO v_info FROM boards b WHERE b.slug = 'stock-info';
    IF NOT FOUND THEN
        RETURN;
    END IF;
    IF EXISTS (SELECT 1 FROM posts p WHERE p.board_id = v_info.id)
       OR EXISTS (SELECT 1 FROM comments c WHERE c.board_id = v_info.id)
       OR EXISTS (SELECT 1 FROM groups g WHERE g.board_id = v_info.id)
       OR EXISTS (SELECT 1 FROM trials t WHERE t.review_board_id = v_info.id) THEN
        UPDATE boards SET active = false, updated_at = v_now WHERE id = v_info.id;
        RETURN;
    END IF;

    SELECT coalesce(array_agg(DISTINCT n.set_key), '{}') INTO v_sets
      FROM menu_nodes n WHERE n.target_type = 'BOARD' AND n.target_id = v_info.id::text;
    -- 항목을 지우며 뒤 형제 차례를 당긴다(항목마다 — 같은 부모에 둘 이상이어도 차례대로)
    FOR v_node IN
        SELECT n.id, n.set_key, n.parent_id, n.sort_order FROM menu_nodes n
         WHERE n.kind = 'ITEM' AND n.target_type = 'BOARD' AND n.target_id = v_info.id::text
         ORDER BY n.sort_order DESC, n.id DESC
    LOOP
        DELETE FROM menu_nodes WHERE id = v_node.id;
        UPDATE menu_nodes SET sort_order = sort_order - 1
         WHERE set_key = v_node.set_key AND parent_id IS NOT DISTINCT FROM v_node.parent_id AND sort_order > v_node.sort_order;
    END LOOP;
    UPDATE menu_nodes SET target_type = NULL, target_id = NULL, target_key = NULL, settings = NULL, link_click = NULL
     WHERE kind = 'FOLDER' AND target_type = 'BOARD' AND target_id = v_info.id::text;
    UPDATE menu_sets SET version = version + 1, updated_at = v_now WHERE set_key = ANY (v_sets);

    DELETE FROM boards WHERE id = v_info.id;
    UPDATE boards SET sort_order = sort_order - 1 WHERE sort_order > v_info.sort_order;
END
$stockinfo$;

-- ③ 주식 강좌 만들기
DO $stocklecture$
DECLARE
    v_root    bigint;
    v_preset  varchar(32);
    v_base    bigint := ((greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000)) << 22) | (1023::bigint << 12);
    v_seq     int := 0;
    v_now     timestamptz := now();
    v_stock   record;
    v_board   bigint;
    v_id      bigint;
    v_prefix  record;
    v_node    record;
    v_menu    boolean := false;
BEGIN
    SELECT o.id, i.board_preset INTO v_root, v_preset
      FROM installation i LEFT JOIN operators o ON o.id = i.root_operator_id
     WHERE i.id = 1 AND i.status = 'COMPLETED' AND i.board_preset_applied_at IS NOT NULL;
    IF NOT FOUND OR v_preset IS DISTINCT FROM 'IROBIT' THEN
        RETURN; -- 설치 전 · 다른 프리셋 — 새 설치는 프리셋 적용이 만든다
    END IF;
    SELECT b.id, b.sort_order INTO v_stock FROM boards b WHERE b.slug = 'stock';
    IF NOT FOUND THEN
        RETURN;
    END IF;
    IF EXISTS (SELECT 1 FROM boards b WHERE b.slug = 'stock-lecture' OR lower(b.name) = lower('주식 강좌')) THEN
        RETURN;
    END IF;

    UPDATE boards SET sort_order = sort_order + 1 WHERE sort_order > v_stock.sort_order;
    LOOP
        v_seq := v_seq + 1;
        v_board := v_base | v_seq;
        EXIT WHEN NOT EXISTS (SELECT 1 FROM boards WHERE id = v_board);
    END LOOP;
    INSERT INTO boards (id, slug, name, name_en, description, kind, layout, view_toggle, color, allow_adult, investment_notice, active, sort_order,
                        gadget_exclusions, ads_hidden, secret_mode, status_enabled, author_mode, list_emoji,
                        created_at, created_by, updated_at, updated_by)
    VALUES (v_board, 'stock-lecture', '주식 강좌', 'Stock Lessons', '주식 기초부터 차트·재무 분석, 투자 기법까지 배우고 나누는 강좌 게시판', 'GENERAL', 'LIST', false, 'PURPLE', false,
            true, true, v_stock.sort_order + 1,
            '{}'::varchar[], false, 'OFF', false, 'NICKNAME', '📚',
            v_now, v_root, v_now, v_root);

    FOR v_prefix IN
        SELECT p.ord, p.common_key, p.name, p.color FROM (VALUES
            (1, 'QUESTION', '질문', NULL), (2, 'REVIEW', '후기', NULL), (3, 'CHAT', '잡담', NULL), (4, 'NOTICE', '공지', NULL),
            (10, NULL, '주식기초', 'GREEN'), (11, NULL, '차트분석', 'BLUE'), (12, NULL, '재무분석', 'INDIGO'),
            (13, NULL, '투자기법', 'PURPLE'), (14, NULL, '실전투자', 'AMBER'), (15, NULL, '강좌·자료', 'SLATE')
        ) AS p (ord, common_key, name, color)
        ORDER BY p.ord
    LOOP
        LOOP
            v_seq := v_seq + 1;
            v_id := v_base | v_seq;
            EXIT WHEN NOT EXISTS (SELECT 1 FROM board_prefixes WHERE id = v_id);
        END LOOP;
        INSERT INTO board_prefixes (id, board_id, common_key, name, staff_only, color, active, sort_order, created_at, updated_at)
        VALUES (v_id, v_board, v_prefix.common_key, v_prefix.name, coalesce(v_prefix.common_key = 'NOTICE', false), v_prefix.color,
                v_prefix.common_key IS NULL, v_prefix.ord, v_now, v_now);
    END LOOP;

    IF NOT EXISTS (SELECT 1 FROM menu_sets WHERE set_key = 'main') THEN
        RETURN;
    END IF;
    FOR v_node IN
        SELECT n.id, n.parent_id, n.sort_order, n.visible, n.audience, n.min_grade, n.shortcut
          FROM menu_nodes n
         WHERE n.set_key = 'main' AND n.kind = 'ITEM' AND n.target_type = 'BOARD' AND n.target_id = v_stock.id::text
         ORDER BY n.id
    LOOP
        UPDATE menu_nodes SET sort_order = sort_order + 1
         WHERE set_key = 'main' AND parent_id IS NOT DISTINCT FROM v_node.parent_id AND sort_order > v_node.sort_order;
        LOOP
            v_seq := v_seq + 1;
            v_id := v_base | v_seq;
            EXIT WHEN NOT EXISTS (SELECT 1 FROM menu_nodes WHERE id = v_id);
        END LOOP;
        INSERT INTO menu_nodes (id, set_key, parent_id, kind, sort_order, visible, audience, min_grade, target_type, target_id, mobile_tab, divider, shortcut, bold)
        VALUES (v_id, 'main', v_node.parent_id, 'ITEM', v_node.sort_order + 1, v_node.visible, v_node.audience, v_node.min_grade, 'BOARD', v_board::text,
                false, 'NONE', v_node.shortcut, false);
        v_menu := true;
    END LOOP;
    IF v_menu THEN
        UPDATE menu_sets SET version = version + 1, updated_at = v_now WHERE set_key = 'main';
    END IF;
END
$stocklecture$;
