-- 주식 페이지 게시판 나누기(stock-page-contract — 사용자 2026-12-07 「휴게소 게시판은 별도로, 산업·주식은 일반 사용자끼리, 정보 게시판도 별도로」).
--
-- ① stock_settings — 정보 게시판 주소 칸(info_board_slug, 기본 stock-info) · 휴게소 게시판 기본값을 stock → stock-rest 로(이미 있는 줄이 예전 기본값 그대로면 바꾼다).
-- ② 새 게시판 둘 — 이미 설치된 DB 에서만(installation.status = COMPLETED · board_preset_applied_at 있음 · 아이로빗 프리셋 · 산업·주식(stock) 게시판이 있을 때), 같은 주소나 이름이 없을 때만.
--    빈 DB 는 설치 프리셋(install-presets/irobit.structure.json · irobit.json)이 만든다 — V211 과 같은 이유(빈 DB 에 게시판을 넣으면 설치가 기본 게시판을 건너뛴다).
--    · 주식 정보 stock-info — 일반 게시판 · 목록형(보기 바꾸기 없음 — 산업·주식과 같다) · 투자 유의 문구 켬 · 색 BLUE · 목록 이모지 📊.
--    · 주식 휴게소 stock-rest — 일반 게시판 · 갤러리형(보기 바꾸기 켬 — 사진 글이 주인) · 색 ORANGE · 목록 이모지 ☕.
--    · 그 밖의 칸은 NULL = 게시판 기본 설정 따름(권한·포인트·편집기 — V211 뉴스 게시판과 같다). 게시판 차례는 산업·주식 바로 뒤(뒤 게시판 차례를 2 씩 민다).
--    · 말머리: 공통 4개(질문·후기·잡담·공지[운영진 전용] — BoardCreator 와 같은 차례·이름, 모두 끔) + 고유(차례 10부터, 모두 3자 이내 — 목록 말머리 칸 3자 고정)
--      정보: 시황(BLUE) · 공시(INDIGO) · 실적(GREEN) · 리포트(PURPLE) · 뉴스(SLATE) · 일정(AMBER) / 휴게소: 사진(TEAL) · 일상(GREEN) · 유머(PINK) · 인증(AMBER).
--    · 공개 메뉴 main — 산업·주식 게시판 항목이 있는 자리마다(즐겨찾기·커뮤니티 묶음 등) 바로 뒤에 정보 · 휴게소 순서로(뒤 형제 차례를 2 씩 민다).
--      보이기·대상·최소 등급·바로가기 여부는 산업·주식 항목을 따르고(즐겨찾기 묶음의 산업·주식은 바로가기라 새 항목도 바로가기 — 게시판마다 원래 항목은 하나, ux_menu_nodes_board), 모바일 탭은 끈다. 넣었으면 main 트리 버전을 1 올린다(V99·V211 과 같다).
-- ③ 이미 받아 둔 공시 중 사채 만기 전 되사기를 ISSUE 에서 고친다(아래 주석).
-- ID 는 그 시각의 Snowflake(EPOCH 2026-01-01 UTC, 노드 1023 — 마이그레이션용 노드, V211 과 같은 방식) + 순번(같은 표에 이미 있으면 건너뛴다).
-- 서버는 이 마이그레이션 뒤에 뜨므로 게시판·메뉴 캐시는 비어 있다.

ALTER TABLE stock_settings ADD COLUMN info_board_slug varchar(40) NOT NULL DEFAULT 'stock-info';
ALTER TABLE stock_settings ALTER COLUMN rest_board_slugs SET DEFAULT 'stock-rest';
UPDATE stock_settings SET rest_board_slugs = 'stock-rest' WHERE rest_board_slugs = 'stock';

-- ③ 공시 종류 고침 — 사채를 만기 전에 되사는 공시(이름에 사채 + 취득·만기전, 증자 이름 없음)는 발행(ISSUE)이 아니다(StockDisclosureKinds 와 같은 판정).
--    이미 받아 둔 줄(7일 보관)만: 주요사항보고(B)면 ETC, 그 밖 유형이면 「주요」가 아니므로 지운다(자기주식·공급계약 이름이 함께 있는 드문 줄은 그 종류로).
UPDATE stock_disclosures
   SET kind = CASE WHEN report_nm LIKE '%자기주식%' THEN 'BUYBACK' WHEN report_nm LIKE '%단일판매%' OR report_nm LIKE '%공급계약%' THEN 'CONTRACT' ELSE 'ETC' END
 WHERE kind = 'ISSUE'
   AND (report_nm LIKE '%전환사채%' OR report_nm LIKE '%신주인수권부사채%' OR report_nm LIKE '%교환사채%')
   AND (report_nm LIKE '%취득%' OR report_nm LIKE '%만기전%')
   AND report_nm NOT LIKE '%유상증자%' AND report_nm NOT LIKE '%무상증자%'
   AND (pblntf_ty = 'B' OR report_nm LIKE '%자기주식%' OR report_nm LIKE '%단일판매%' OR report_nm LIKE '%공급계약%');
DELETE FROM stock_disclosures
 WHERE kind = 'ISSUE'
   AND (report_nm LIKE '%전환사채%' OR report_nm LIKE '%신주인수권부사채%' OR report_nm LIKE '%교환사채%')
   AND (report_nm LIKE '%취득%' OR report_nm LIKE '%만기전%')
   AND report_nm NOT LIKE '%유상증자%' AND report_nm NOT LIKE '%무상증자%';

DO $stockboards$
DECLARE
    v_root    bigint;
    v_preset  varchar(32);
    v_base    bigint := ((greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000)) << 22) | (1023::bigint << 12);
    v_seq     int := 0;
    v_now     timestamptz := now();
    v_stock   record;
    v_board   record;
    v_new     bigint[] := '{}';
    v_id      bigint;
    v_order   int;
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
        RETURN; -- 산업·주식 게시판이 없으면 짝 게시판도 만들지 않는다
    END IF;

    FOR v_board IN
        SELECT * FROM (VALUES
            (1, 'stock-info', '주식 정보', 'Stock Info', '시황·공시·실적·리포트 같은 주식 정보를 모아 보는 게시판', 'LIST', false, 'BLUE', true, '📊'),
            (2, 'stock-rest', '주식 휴게소', 'Stock Lounge', '장 마감 뒤 쉬어 가는 곳 — 사진·일상·가벼운 이야기', 'GALLERY', true, 'ORANGE', false, '☕')
        ) AS t (ord, slug, name, name_en, description, layout, view_toggle, color, investment_notice, emoji)
        ORDER BY ord
    LOOP
        CONTINUE WHEN EXISTS (SELECT 1 FROM boards b WHERE b.slug = v_board.slug OR lower(b.name) = lower(v_board.name));
        UPDATE boards SET sort_order = sort_order + 1 WHERE sort_order > v_stock.sort_order + coalesce(array_length(v_new, 1), 0);
        v_order := v_stock.sort_order + coalesce(array_length(v_new, 1), 0) + 1;
        LOOP
            v_seq := v_seq + 1;
            v_id := v_base | v_seq;
            EXIT WHEN NOT EXISTS (SELECT 1 FROM boards WHERE id = v_id);
        END LOOP;
        INSERT INTO boards (id, slug, name, name_en, description, kind, layout, view_toggle, color, allow_adult, investment_notice, active, sort_order,
                            gadget_exclusions, ads_hidden, secret_mode, status_enabled, author_mode, list_emoji,
                            created_at, created_by, updated_at, updated_by)
        VALUES (v_id, v_board.slug, v_board.name, v_board.name_en, v_board.description, 'GENERAL', v_board.layout, v_board.view_toggle, v_board.color, false,
                v_board.investment_notice, true, v_order,
                '{}'::varchar[], false, 'OFF', false, 'NICKNAME', v_board.emoji,
                v_now, v_root, v_now, v_root);
        v_new := v_new || v_id;

        FOR v_prefix IN
            SELECT p.ord, p.common_key, p.name, p.color FROM (VALUES
                ('*', 1, 'QUESTION', '질문', NULL), ('*', 2, 'REVIEW', '후기', NULL), ('*', 3, 'CHAT', '잡담', NULL), ('*', 4, 'NOTICE', '공지', NULL),
                ('stock-info', 10, NULL, '시황', 'BLUE'), ('stock-info', 11, NULL, '공시', 'INDIGO'), ('stock-info', 12, NULL, '실적', 'GREEN'),
                ('stock-info', 13, NULL, '리포트', 'PURPLE'), ('stock-info', 14, NULL, '뉴스', 'SLATE'), ('stock-info', 15, NULL, '일정', 'AMBER'),
                ('stock-rest', 10, NULL, '사진', 'TEAL'), ('stock-rest', 11, NULL, '일상', 'GREEN'), ('stock-rest', 12, NULL, '유머', 'PINK'),
                ('stock-rest', 13, NULL, '인증', 'AMBER')
            ) AS p (board, ord, common_key, name, color)
            WHERE p.board IN ('*', v_board.slug)
            ORDER BY p.ord
        LOOP
            LOOP
                v_seq := v_seq + 1;
                v_id := v_base | v_seq;
                EXIT WHEN NOT EXISTS (SELECT 1 FROM board_prefixes WHERE id = v_id);
            END LOOP;
            INSERT INTO board_prefixes (id, board_id, common_key, name, staff_only, color, active, sort_order, created_at, updated_at)
            VALUES (v_id, v_new[array_length(v_new, 1)], v_prefix.common_key, v_prefix.name, coalesce(v_prefix.common_key = 'NOTICE', false), v_prefix.color,
                    v_prefix.common_key IS NULL, v_prefix.ord, v_now, v_now);
        END LOOP;
    END LOOP;

    IF coalesce(array_length(v_new, 1), 0) = 0 OR NOT EXISTS (SELECT 1 FROM menu_sets WHERE set_key = 'main') THEN
        RETURN;
    END IF;

    -- 산업·주식 항목이 있는 자리마다 바로 뒤에 새 게시판 항목(만든 차례대로)
    FOR v_node IN
        SELECT n.id, n.parent_id, n.sort_order, n.visible, n.audience, n.min_grade, n.shortcut
          FROM menu_nodes n
         WHERE n.set_key = 'main' AND n.kind = 'ITEM' AND n.target_type = 'BOARD' AND n.target_id = v_stock.id::text
         ORDER BY n.id
    LOOP
        UPDATE menu_nodes SET sort_order = sort_order + array_length(v_new, 1)
         WHERE set_key = 'main' AND parent_id IS NOT DISTINCT FROM v_node.parent_id AND sort_order > v_node.sort_order;
        FOR i IN 1 .. array_length(v_new, 1) LOOP
            LOOP
                v_seq := v_seq + 1;
                v_id := v_base | v_seq;
                EXIT WHEN NOT EXISTS (SELECT 1 FROM menu_nodes WHERE id = v_id);
            END LOOP;
            INSERT INTO menu_nodes (id, set_key, parent_id, kind, sort_order, visible, audience, min_grade, target_type, target_id, mobile_tab, divider, shortcut, bold)
            VALUES (v_id, 'main', v_node.parent_id, 'ITEM', v_node.sort_order + i, v_node.visible, v_node.audience, v_node.min_grade, 'BOARD', v_new[i]::text,
                    false, 'NONE', v_node.shortcut, false);
        END LOOP;
        v_menu := true;
    END LOOP;
    IF v_menu THEN
        UPDATE menu_sets SET version = version + 1, updated_at = v_now WHERE set_key = 'main';
    END IF;
END
$stockboards$;
