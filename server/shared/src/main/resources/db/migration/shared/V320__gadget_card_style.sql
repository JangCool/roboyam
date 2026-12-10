-- 가젯 유형(기본형 / 카드형 — 사용자 결정 2026-12-10) · 주식 띠 가젯(STOCK_STRIP) — 아이로빗 테마의 저장 데이터를 직접 고친다(복사 없음).
--
-- ① 가젯 유형 config.cardStyle — BASIC(기본형, 기본 = 키 없음) · EACH(카드형: 글·항목마다 카드) · ONE(카드형: 가젯 하나를 카드 한 장). PC·모바일 모두에 쓴다.
--    대상 종류 POST_LIST·HIGHLIGHT·GALLERY·POINT_GAMES·GROUPS·HOT_DEALS(서버 GadgetConfigs.CARD_STYLE_KINDS).
--    아이로빗의 홈 가젯 · 가젯 페이지 가젯(게시판 레이아웃 가젯은 손대지 않는다)에 규칙을 입힌다(코드 HomeLayoutDefaults.irobitCardStyle 과 같다):
--      POST_LIST 는 periodTabs 가 true 거나 lead 가 THUMB·HERO 거나 rowStyle 이 COMPACT·LINE·RANK 면 ONE, 그 밖(HEADLINE·ARTICLE 이고 lead NONE)은 EACH ·
--      HIGHLIGHT·GALLERY·POINT_GAMES·GROUPS 는 EACH · HOT_DEALS 는 ONE.
--    이미 cardStyle 이 있는 가젯은 그대로 둔다. 옛 시험 키 mobileCards(OFF·EACH·ONE — 개발 중에만 있던 키)가 있으면 그 값을 cardStyle 로 옮기고(OFF = 기본형 = 키 없음,
--    cardStyle 이 이미 있으면 그쪽이 이긴다) 옛 키는 지운다 — 옛 키가 있던 가젯은 규칙을 입히지 않는다(고른 값이 이긴다).
-- ② 아이로빗 홈(home_layouts theme irobit — 저장한 것이 있을 때만, 저장한 적 없으면 코드 기본 배치 HomeLayoutDefaults.irobit() 가 같은 모양을 준다):
--    · 주식 띠(STOCK_STRIP 「불장연구소」, PC·모바일 보임, 머리 숨김 — 띠 안에 제목을 그린다)가 없으면 맨 위 전체 폭(높이 2)에 넣고 나머지 자리는 2 만큼 아래로,
--      모바일 순서(mobile_order)가 있으면 맨 앞에 넣는다(NULL 이면 그대로 — PC 배치에서 계산).
--    · 모바일 보임 조정(코드 HomeLayoutDefaults.irobitMobileHidden 과 같다 — 홈만): PC 에 보이는 POST_LIST sort POPULAR(인기글은 메뉴에 있다)·BOARD_CARDS 는 모바일 숨김
--      (PC 에도 안 보이는 가젯은 만들지 않으려고 PC 에 보이는 것만), HOT_DEALS 는 모바일 보임. 모바일 순서가 있으면 모바일에 안 보이는 가젯은 빼고,
--      순서에 없는 핫딜은 순서의 첫 HIGHLIGHT 바로 뒤(없으면 맨 끝)에 넣는다.
-- ③ 운영 서버의 배치 캐시를 비운다 — cache_settings 의 home.layout · pages.layout 세대를 1 올린다(관리자 「지금 갱신」과 같은 효과, 각 서버가 몇 초 안에 비운다).

-- ── ① 가젯 유형 규칙(옛 키가 없고 cardStyle 도 없는 아이로빗 홈·가젯 페이지 가젯) ──────────────
UPDATE home_gadgets
   SET config = config || jsonb_build_object('cardStyle', CASE
           WHEN type = 'POST_LIST' THEN
               CASE WHEN config -> 'periodTabs' = 'true'::jsonb OR config ->> 'lead' IN ('THUMB', 'HERO') OR config ->> 'rowStyle' IN ('COMPACT', 'LINE', 'RANK')
                    THEN 'ONE' ELSE 'EACH' END
           WHEN type = 'HOT_DEALS' THEN 'ONE'
           ELSE 'EACH' END)
 WHERE theme = 'irobit'
   AND NOT board_layout
   AND type IN ('POST_LIST', 'HIGHLIGHT', 'GALLERY', 'POINT_GAMES', 'GROUPS', 'HOT_DEALS')
   AND NOT config ? 'cardStyle'
   AND NOT config ? 'mobileCards';

-- 옛 키 mobileCards → cardStyle(OFF·모르는 값 = 기본형 = 키 없음, cardStyle 이 이미 있으면 그대로) · 옛 키 지움(테마·자리 무관)
UPDATE home_gadgets
   SET config = CASE
           WHEN NOT config ? 'cardStyle' AND config ->> 'mobileCards' IN ('EACH', 'ONE')
               THEN (config - 'mobileCards') || jsonb_build_object('cardStyle', config ->> 'mobileCards')
           ELSE config - 'mobileCards' END
 WHERE config ? 'mobileCards';

-- ── ② 아이로빗 홈: 주식 띠 · 모바일 보임 ───────────────────────────────────
DO $v320$
DECLARE
    v_items  jsonb;
    v_order  jsonb;
    v_cols   int;
    v_id     bigint;
    v_seq    bigint := 0;
    v_base   bigint := ((greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000)) << 22) | (1023::bigint << 12);
    v_hot    jsonb;
    v_pos    bigint;
    v_style  jsonb := '{"icon": "pi-chart-line", "empty": {"keep": true, "text": "", "message": true}, "iconBg": "SOFT", "cardLook": "DEFAULT", "iconShow": true, "subtitle": "", "cardColor": null, "iconColor": null, "titleSize": "M", "iconSource": "PRIME", "iconTabler": null, "iconUpload": null, "mobileFold": "NONE", "titleColor": null, "bottomSpace": "NORMAL", "headerStyle": "HIDDEN"}'::jsonb;
BEGIN
    SELECT l.items, l.mobile_order, l.columns INTO v_items, v_order, v_cols FROM home_layouts l WHERE l.theme = 'irobit';
    IF NOT FOUND THEN
        RETURN;
    END IF;
    IF jsonb_typeof(v_items) <> 'array' THEN
        v_items := '[]'::jsonb;
    END IF;

    -- 주식 띠 — 홈 가젯에 없을 때만
    IF NOT EXISTS (SELECT 1 FROM home_gadgets g WHERE g.theme = 'irobit' AND g.page_id IS NULL AND NOT g.board_layout AND g.type = 'STOCK_STRIP') THEN
        LOOP
            v_seq := v_seq + 1;
            v_id := v_base | v_seq;
            EXIT WHEN NOT EXISTS (SELECT 1 FROM home_gadgets WHERE id = v_id);
        END LOOP;
        INSERT INTO home_gadgets (id, theme, type, title, desktop, mobile, style, config, more, created_at)
        VALUES (v_id, 'irobit', 'STOCK_STRIP', '불장연구소', true, true, v_style, '{}'::jsonb, NULL, now());

        SELECT jsonb_build_array(jsonb_build_object('gadgetId', v_id::text, 'x', 0, 'y', 0, 'w', v_cols, 'h', 2))
               || coalesce(jsonb_agg(jsonb_set(t.it, '{y}', to_jsonb((t.it ->> 'y')::int + 2)) ORDER BY t.ord), '[]'::jsonb)
          INTO v_items
          FROM jsonb_array_elements(v_items) WITH ORDINALITY AS t(it, ord);
        IF jsonb_typeof(v_order) = 'array' THEN
            v_order := jsonb_build_array(v_id::text) || v_order;
        END IF;
    END IF;

    -- 모바일 보임: PC 에 보이는 인기순 글 목록 · 게시판 카드는 모바일 숨김, 핫딜은 모바일 보임
    UPDATE home_gadgets g SET mobile = false
     WHERE g.theme = 'irobit' AND g.page_id IS NULL AND NOT g.board_layout AND g.desktop AND g.mobile
       AND (g.type = 'BOARD_CARDS' OR (g.type = 'POST_LIST' AND g.config ->> 'sort' = 'POPULAR'));
    UPDATE home_gadgets g SET mobile = true
     WHERE g.theme = 'irobit' AND g.page_id IS NULL AND NOT g.board_layout AND g.type = 'HOT_DEALS' AND NOT g.mobile;

    IF jsonb_typeof(v_order) = 'array' THEN
        -- 모바일에 안 보이는 가젯은 순서에서 뺀다
        SELECT coalesce(jsonb_agg(t.e ORDER BY t.ord), '[]'::jsonb) INTO v_order
          FROM jsonb_array_elements(v_order) WITH ORDINALITY AS t(e, ord)
         WHERE NOT EXISTS (SELECT 1 FROM home_gadgets g WHERE g.id::text = t.e #>> '{}' AND g.theme = 'irobit' AND g.page_id IS NULL AND NOT g.mobile);
        -- 배치에 있는데 순서에 없는 핫딜은 첫 하이라이트 바로 뒤(없으면 맨 끝)
        SELECT coalesce(jsonb_agg(to_jsonb(g.id::text) ORDER BY g.id), '[]'::jsonb) INTO v_hot
          FROM home_gadgets g
         WHERE g.theme = 'irobit' AND g.page_id IS NULL AND NOT g.board_layout AND g.type = 'HOT_DEALS'
           AND EXISTS (SELECT 1 FROM jsonb_array_elements(v_items) it WHERE it ->> 'gadgetId' = g.id::text)
           AND NOT EXISTS (SELECT 1 FROM jsonb_array_elements_text(v_order) x WHERE x = g.id::text);
        SELECT min(t.ord) INTO v_pos
          FROM jsonb_array_elements(v_order) WITH ORDINALITY AS t(e, ord)
          JOIN home_gadgets g ON g.id::text = t.e #>> '{}' AND g.theme = 'irobit' AND g.page_id IS NULL
         WHERE g.type = 'HIGHLIGHT';
        IF v_pos IS NULL THEN
            v_order := v_order || v_hot;
        ELSE
            v_order := (SELECT coalesce(jsonb_agg(t.e ORDER BY t.ord), '[]'::jsonb) FROM jsonb_array_elements(v_order) WITH ORDINALITY AS t(e, ord) WHERE t.ord <= v_pos)
                    || v_hot
                    || (SELECT coalesce(jsonb_agg(t.e ORDER BY t.ord), '[]'::jsonb) FROM jsonb_array_elements(v_order) WITH ORDINALITY AS t(e, ord) WHERE t.ord > v_pos);
        END IF;
    END IF;

    UPDATE home_layouts SET items = v_items, mobile_order = v_order, updated_at = now() WHERE theme = 'irobit';
END
$v320$;

-- ── ③ 배치 캐시 비우기(세대 +1) ─────────────────────────────────────────────
INSERT INTO cache_settings (cache_key, generation, changed_at, updated_at)
VALUES ('home.layout', 1, now(), now()), ('pages.layout', 1, now(), now())
ON CONFLICT (cache_key) DO UPDATE SET generation = cache_settings.generation + 1, changed_at = now(), updated_at = now();
