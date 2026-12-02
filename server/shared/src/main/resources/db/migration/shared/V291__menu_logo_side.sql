-- 로고 옆 메뉴(항목별) — docs/features/menu-logo-side-contract.md(정본, 사용자 2026-12-02)
--
-- 1) menu_nodes.logo_order smallint NULL — null = 로고 옆 아님, 1부터 = 로고 옆 차례.
--    최상위 항목(폴더 밖 ITEM)만 값을 가진다. 한 묶음 5개까지·1..n 정규화는 서버(MenuTreeValidator, MenuLimits.LOGO_SIDE_MAX)가 맡는다
--    (트리 저장이 전체 교체라 DB 는 모양만 막는다).
-- 2) 데이터 옮기기 — 예전 테마 메뉴 설정 「최상위 항목 위치」(site_theme_menus.top_items: LOGO · MENU · THEME)를 항목별 값으로 바꾼다.
--    지금 사이트 테마(site_settings.theme — 목록 밖 값은 default 로 본다)의 실제 위치가 LOGO 였으면
--    (행 값 LOGO, 또는 행이 없거나 THEME 이고 테마 기본이 LOGO — 네이버식 naver 만, user-web util-theme.ts THEMES)
--    공개 메인 메뉴(menu_sets 'main', placement SIDE — 공개 GET /api/menu 의 기본 묶음)의 보이는 최상위 항목을 트리 차례(sort_order, id)로 앞 5개까지 logo_order 1.. 로.
-- 3) 그 뒤 로고 옆 항목이 하나도 없으면 공개 메인 메뉴의 최상위 「공지」 게시판 항목(boards.slug = 'notice')에 logo_order 1 (아이로빗 A안).
-- 4) 바뀐 것이 있으면 main 묶음의 트리 버전을 1 올린다(관리자 저장의 MENU_VERSION_CONFLICT 판정·공개 메뉴 지문 — V99 와 같은 방식).
-- 5) site_theme_menus.top_items 칸을 지운다(값 검사·요청·응답·프리셋의 topItems 도 이번에 코드에서 뺐다).

ALTER TABLE menu_nodes ADD COLUMN logo_order smallint NULL;

ALTER TABLE menu_nodes ADD CONSTRAINT ck_menu_nodes_logo_order CHECK (
    logo_order IS NULL OR (logo_order >= 1 AND kind = 'ITEM' AND parent_id IS NULL));

DO $$
DECLARE
    v_theme   varchar(32);
    v_top     varchar(10);
    v_rows    int;
    v_changed boolean := false;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM menu_sets WHERE set_key = 'main') THEN
        RETURN;
    END IF;

    -- 지금 테마(행이 없거나 목록 밖이면 default — 서버 SiteThemes 와 같은 해석)
    SELECT theme INTO v_theme FROM site_settings ORDER BY id LIMIT 1;
    IF v_theme IS NULL OR v_theme NOT IN ('default', 'daum', 'naver', 'irobit') THEN
        v_theme := 'default';
    END IF;

    -- 그 테마의 실제 최상위 항목 위치
    SELECT top_items INTO v_top FROM site_theme_menus WHERE theme = v_theme;
    IF v_top IS NULL OR v_top = 'THEME' THEN
        v_top := CASE WHEN v_theme = 'naver' THEN 'LOGO' ELSE 'MENU' END;
    END IF;

    -- 2) LOGO 였으면 보이는 최상위 항목 앞 5개
    IF v_top = 'LOGO' THEN
        UPDATE menu_nodes n
           SET logo_order = r.rn
          FROM (SELECT id, row_number() OVER (ORDER BY sort_order, id) AS rn
                  FROM menu_nodes
                 WHERE set_key = 'main' AND parent_id IS NULL AND kind = 'ITEM' AND visible) r
         WHERE n.id = r.id
           AND r.rn <= 5;
        GET DIAGNOSTICS v_rows = ROW_COUNT;
        v_changed := v_rows > 0;
    END IF;

    -- 3) 로고 옆이 비었으면 최상위 「공지」 게시판 항목 하나
    IF NOT EXISTS (SELECT 1 FROM menu_nodes WHERE set_key = 'main' AND logo_order IS NOT NULL) THEN
        UPDATE menu_nodes
           SET logo_order = 1
         WHERE id = (SELECT n.id
                       FROM menu_nodes n
                       JOIN boards b ON b.id::text = n.target_id
                      WHERE n.set_key = 'main' AND n.parent_id IS NULL AND n.kind = 'ITEM'
                        AND n.target_type = 'BOARD' AND b.slug = 'notice'
                      ORDER BY n.sort_order, n.id
                      LIMIT 1);
        GET DIAGNOSTICS v_rows = ROW_COUNT;
        v_changed := v_changed OR v_rows > 0;
    END IF;

    -- 4) 버전
    IF v_changed THEN
        UPDATE menu_sets SET version = version + 1, updated_at = now() WHERE set_key = 'main';
    END IF;
END
$$;

-- 5) 예전 「최상위 항목 위치」 칸 삭제
ALTER TABLE site_theme_menus DROP COLUMN top_items;
