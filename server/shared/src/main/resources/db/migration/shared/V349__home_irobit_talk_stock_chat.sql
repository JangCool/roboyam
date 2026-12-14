-- 홈에 「IROBIT 한 줄 토크」(IROBIT_TALK)·「지금 채팅 중」(STOCK_CHAT) 가젯(docs/features/irobit-talk-contract.md 「홈 배치 마이그레이션」).
-- HomeLayoutDefaults.irobit() · 설치 프리셋(irobit.structure.json)과 같은 값.
--
-- 기본 테마(irobit) 홈 배치를 저장한 설치에서:
--   ① 가젯 줄 — 한 줄 토크(PC·휴대폰, 설정 topics = 커뮤니티 free · AI·로봇 ai, robot · 주식 stock 의 게시판 ID), 지금 채팅 중(PC 전용 — 휴대폰은 하단 탭에 채팅).
--      머리 꾸미기는 뉴스 가젯 것(없으면 빈 값) + 아이콘. 이미 같은 종류가 배치에 있으면 그 가젯은 넣지 않는다(다시 돌려도 안전).
--   ② PC 배치(24칸): 뉴스(POST_LIST, 대상 news)가 x0·w18 이면 w9 로 줄이고 그 오른쪽 x9 에 한 줄 토크(w9 h7) + 그 아래 지금 채팅 중(w9 h6).
--      두 칸 높이 합(13)이 뉴스 높이보다 크면 그 x 범위(9~17)에서 뉴스 아래에 있던 가젯을 모자란 만큼 내린다. 뉴스가 그 자리에 없으면 배치 맨 아래에 나란히 둔다.
--   ③ 휴대폰 차례(mobile_order 가 있을 때만): 시세 띠(STOCK_STRIP) → 경제 일정(ECONOMY_SCHEDULE) → 한 줄 토크 → 최신글(뉴스가 아닌 최신순 글 목록, 휴대폰에 보임)
--      → 영상·짤(GALLERY, 대상 video) → 나머지 지금 차례 그대로. 지금 채팅 중은 넣지 않는다. 한 줄 토크를 이번에 넣었을 때만 고친다.
DO $homeirobittalk$
DECLARE
    v_items     jsonb;
    v_order     jsonb;
    v_cols      int;
    v_has_talk  boolean;
    v_has_chat  boolean;
    v_news      text;
    v_nx        int;
    v_ny        int;
    v_nw        int;
    v_nh        int;
    v_style     jsonb;
    v_bottom    int;
    v_config    jsonb;
    v_now       timestamptz := now();
    v_base      bigint := ((greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000)) << 22) | (1023::bigint << 12);
    v_seq       int := 0;
    v_talk      bigint;
    v_chat      bigint;
    v_tx        int;
    v_ty        int;
    v_tw        int;
    v_cx        int;
    v_cy        int;
    v_cw        int;
    v_shift     int;
    v_first     jsonb := '[]'::jsonb;
    v_pick      text;
BEGIN
    SELECT items, mobile_order, columns INTO v_items, v_order, v_cols FROM home_layouts WHERE theme = 'irobit';
    IF v_items IS NULL THEN
        RETURN; -- 저장한 배치가 없다 — 서버가 HomeLayoutDefaults 를 쓴다(새 설치는 설치 프리셋)
    END IF;
    v_cols := coalesce(v_cols, 24);
    v_has_talk := EXISTS (SELECT 1 FROM jsonb_array_elements(v_items) e JOIN home_gadgets g ON g.id::text = e ->> 'gadgetId' WHERE g.type = 'IROBIT_TALK');
    v_has_chat := EXISTS (SELECT 1 FROM jsonb_array_elements(v_items) e JOIN home_gadgets g ON g.id::text = e ->> 'gadgetId' WHERE g.type = 'STOCK_CHAT');
    IF v_has_talk AND v_has_chat THEN
        RETURN;
    END IF;

    SELECT e ->> 'gadgetId', (e ->> 'x')::int, (e ->> 'y')::int, (e ->> 'w')::int, (e ->> 'h')::int, g.style
      INTO v_news, v_nx, v_ny, v_nw, v_nh, v_style
      FROM jsonb_array_elements(v_items) e
      JOIN home_gadgets g ON g.id::text = e ->> 'gadgetId'
     WHERE g.type = 'POST_LIST' AND g.config -> 'boardIds' ? 'news'
     ORDER BY (e ->> 'y')::int, (e ->> 'x')::int
     LIMIT 1;
    SELECT coalesce(max((e ->> 'y')::int + (e ->> 'h')::int), 0) INTO v_bottom FROM jsonb_array_elements(v_items) e;

    v_config := jsonb_build_object('topics', jsonb_build_array(
        jsonb_build_object('key', 'COMMUNITY', 'boardIds',
            coalesce((SELECT jsonb_agg(b.id::text ORDER BY array_position(ARRAY['free'], b.slug::text)) FROM boards b WHERE b.slug IN ('free')), '[]'::jsonb)),
        jsonb_build_object('key', 'AI_ROBOT', 'boardIds',
            coalesce((SELECT jsonb_agg(b.id::text ORDER BY array_position(ARRAY['ai', 'robot'], b.slug::text)) FROM boards b WHERE b.slug IN ('ai', 'robot')), '[]'::jsonb)),
        jsonb_build_object('key', 'STOCK', 'boardIds',
            coalesce((SELECT jsonb_agg(b.id::text ORDER BY array_position(ARRAY['stock'], b.slug::text)) FROM boards b WHERE b.slug IN ('stock')), '[]'::jsonb))));

    -- 자리 — 뉴스 오른쪽(24칸 · 뉴스 x0 w18) 또는 맨 아래 나란히
    IF v_news IS NOT NULL AND v_nx = 0 AND v_nw = 18 AND v_cols = 24 THEN
        v_tx := 9; v_ty := v_ny; v_tw := 9;
        v_cx := 9; v_cy := v_ny + 7; v_cw := 9;
        v_shift := greatest(0, 13 - v_nh);
        SELECT jsonb_agg(CASE
                   WHEN e ->> 'gadgetId' = v_news THEN jsonb_set(e, '{w}', to_jsonb(9))
                   WHEN v_shift > 0 AND (e ->> 'y')::int >= v_ny + v_nh AND (e ->> 'x')::int < 18 AND (e ->> 'x')::int + (e ->> 'w')::int > 9
                       THEN jsonb_set(e, '{y}', to_jsonb((e ->> 'y')::int + v_shift))
                   ELSE e END)
          INTO v_items FROM jsonb_array_elements(v_items) e;
    ELSE
        v_tw := CASE WHEN v_cols = 24 THEN 9 ELSE v_cols / 2 END; -- 24칸 9 · 12칸 6
        v_tx := 0; v_ty := v_bottom;
        v_cx := v_tw; v_cy := v_bottom; v_cw := v_tw;
    END IF;

    IF NOT v_has_talk THEN
        LOOP
            v_seq := v_seq + 1;
            v_talk := v_base | v_seq;
            EXIT WHEN NOT EXISTS (SELECT 1 FROM home_gadgets WHERE id = v_talk);
        END LOOP;
        INSERT INTO home_gadgets (id, theme, type, title, desktop, mobile, style, config, more, created_at)
        VALUES (v_talk, 'irobit', 'IROBIT_TALK', 'IROBIT 한 줄 토크', true, true, coalesce(v_style, '{}'::jsonb) || '{"icon": "pi-comments", "subtitle": ""}'::jsonb,
                v_config, NULL, v_now);
        v_items := v_items || jsonb_build_array(jsonb_build_object('h', 7, 'w', v_tw, 'x', v_tx, 'y', v_ty, 'gadgetId', v_talk::text));
    END IF;
    IF NOT v_has_chat THEN
        LOOP
            v_seq := v_seq + 1;
            v_chat := v_base | v_seq;
            EXIT WHEN NOT EXISTS (SELECT 1 FROM home_gadgets WHERE id = v_chat);
        END LOOP;
        INSERT INTO home_gadgets (id, theme, type, title, desktop, mobile, style, config, more, created_at)
        VALUES (v_chat, 'irobit', 'STOCK_CHAT', '지금 채팅 중', true, false, coalesce(v_style, '{}'::jsonb) || '{"icon": "pi-comment", "subtitle": ""}'::jsonb,
                '{}'::jsonb, NULL, v_now);
        v_items := v_items || jsonb_build_array(jsonb_build_object('h', 6, 'w', v_cw, 'x', v_cx, 'y', v_cy, 'gadgetId', v_chat::text));
    END IF;

    -- 휴대폰 차례 — 한 줄 토크를 이번에 넣었고 차례 목록이 있을 때만
    IF v_talk IS NOT NULL AND v_order IS NOT NULL THEN
        SELECT t.id INTO v_pick FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord)
          JOIN home_gadgets g ON g.id::text = t.id WHERE g.type = 'STOCK_STRIP' ORDER BY t.ord LIMIT 1;
        IF v_pick IS NOT NULL THEN v_first := v_first || to_jsonb(v_pick); END IF;
        v_pick := NULL;
        SELECT t.id INTO v_pick FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord)
          JOIN home_gadgets g ON g.id::text = t.id WHERE g.type = 'ECONOMY_SCHEDULE' ORDER BY t.ord LIMIT 1;
        IF v_pick IS NOT NULL THEN v_first := v_first || to_jsonb(v_pick); END IF;
        v_first := v_first || to_jsonb(v_talk::text);
        v_pick := NULL;
        SELECT t.id INTO v_pick FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord)
          JOIN home_gadgets g ON g.id::text = t.id
         WHERE g.type = 'POST_LIST' AND g.mobile AND NOT coalesce(g.config -> 'boardIds' ? 'news', false)
           AND coalesce(g.config ->> 'sort', 'LATEST') = 'LATEST'
         ORDER BY t.ord LIMIT 1;
        IF v_pick IS NOT NULL THEN v_first := v_first || to_jsonb(v_pick); END IF;
        v_pick := NULL;
        SELECT t.id INTO v_pick FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord)
          JOIN home_gadgets g ON g.id::text = t.id WHERE g.type = 'GALLERY' AND g.config -> 'boardIds' ? 'video' ORDER BY t.ord LIMIT 1;
        IF v_pick IS NOT NULL THEN v_first := v_first || to_jsonb(v_pick); END IF;

        v_order := v_first || coalesce((SELECT jsonb_agg(to_jsonb(t.id) ORDER BY t.ord)
                                          FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord)
                                         WHERE NOT v_first ? t.id), '[]'::jsonb);
    END IF;

    UPDATE home_layouts SET items = v_items, mobile_order = v_order, updated_at = v_now WHERE theme = 'irobit';
END
$homeirobittalk$;
