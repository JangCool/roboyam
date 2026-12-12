-- 홈에 「마감 다가오는 일정」 가젯(LAB_SCHEDULE) 추가(사용자 2026-12-13 「AI·로봇 일정 가젯을 홈 영상·짤 가젯 아래에 추가, 홈에서는 목록 3개만」).
--
-- 기본 테마(irobit) 홈에 영상·짤 갤러리(대상 게시판 video) 가젯이 있고 일정 가젯이 아직 없을 때만:
--   ① 새 가젯 한 줄(줄 수 config.count = 3, 가젯 유형 ONE, 「더보기」 = /lab/schedule, 머리 모양은 AI·로봇 연구소의 같은 가젯에서 가져옴)
--   ② PC 배치: 영상·짤 바로 아래(같은 x, 가로 9칸 · 세로 v_h 칸), 그 아래 겹치는 가젯들은 v_h 칸씩 내린다
--   ③ 모바일 차례: 영상·짤 바로 다음(차례 목록이 없거나 영상·짤이 없으면 끝에)
-- 줄 수 설정 칸(count 1~5)은 서버 GadgetConfigs · admin-web UtilGadgetConfig 에 함께 더했다.
DO $homelabschedule$
DECLARE
    v_items  jsonb;
    v_order  jsonb;
    v_video  text;
    v_vx     int;
    v_vy     int;
    v_vh     int;
    v_w      int := 9;
    v_h      int := 6;
    v_style  jsonb;
    v_now    timestamptz := now();
    v_base   bigint := ((greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000)) << 22) | (1023::bigint << 12);
    v_seq    int := 0;
    v_id     bigint;
    v_pos    int;
BEGIN
    SELECT items, mobile_order INTO v_items, v_order FROM home_layouts WHERE theme = 'irobit';
    IF v_items IS NULL THEN
        RETURN;
    END IF;
    IF EXISTS (SELECT 1 FROM jsonb_array_elements(v_items) e JOIN home_gadgets g ON g.id::text = e ->> 'gadgetId' WHERE g.type = 'LAB_SCHEDULE') THEN
        RETURN;
    END IF;
    SELECT e ->> 'gadgetId', (e ->> 'x')::int, (e ->> 'y')::int, (e ->> 'h')::int INTO v_video, v_vx, v_vy, v_vh
    FROM jsonb_array_elements(v_items) e
    JOIN home_gadgets g ON g.id::text = e ->> 'gadgetId'
    WHERE g.type = 'GALLERY' AND g.config -> 'boardIds' ? 'video'
    ORDER BY (e ->> 'y')::int
    LIMIT 1;
    IF v_video IS NULL THEN
        RETURN;
    END IF;

    SELECT style INTO v_style FROM home_gadgets WHERE type = 'LAB_SCHEDULE' AND page_id IS NOT NULL ORDER BY id LIMIT 1;
    LOOP
        v_seq := v_seq + 1;
        v_id := v_base | v_seq;
        EXIT WHEN NOT EXISTS (SELECT 1 FROM home_gadgets WHERE id = v_id);
    END LOOP;
    INSERT INTO home_gadgets (id, theme, type, title, desktop, mobile, style, config, more, created_at)
    VALUES (v_id, 'irobit', 'LAB_SCHEDULE', '마감 다가오는 일정', true, true,
            coalesce(v_style, '{"icon": "pi-calendar"}'::jsonb), '{"cardStyle": "ONE", "count": 3}'::jsonb, '{"to": "/lab/schedule", "label": null}'::jsonb, v_now);

    -- 영상·짤 아래 같은 칸 범위(x 겹침)의 가젯을 v_h 칸 내리고 새 칸을 넣는다
    SELECT jsonb_agg(CASE
               WHEN (e ->> 'y')::int >= v_vy + v_vh AND (e ->> 'x')::int < v_vx + v_w AND (e ->> 'x')::int + (e ->> 'w')::int > v_vx
                   THEN jsonb_set(e, '{y}', to_jsonb((e ->> 'y')::int + v_h))
               ELSE e END)
    INTO v_items FROM jsonb_array_elements(v_items) e;
    v_items := v_items || jsonb_build_array(jsonb_build_object('h', v_h, 'w', v_w, 'x', v_vx, 'y', v_vy + v_vh, 'gadgetId', v_id::text));

    IF v_order IS NOT NULL THEN
        SELECT ord INTO v_pos FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord) WHERE id = v_video;
        IF v_pos IS NULL THEN
            v_order := v_order || to_jsonb(v_id::text);
        ELSE
            v_order := (SELECT jsonb_agg(id ORDER BY ord) FROM (
                SELECT id::jsonb AS id, ord::numeric AS ord FROM jsonb_array_elements(v_order) WITH ORDINALITY AS t(id, ord)
                UNION ALL SELECT to_jsonb(v_id::text), v_pos + 0.5) s);
        END IF;
    END IF;

    UPDATE home_layouts SET items = v_items, mobile_order = v_order, updated_at = v_now WHERE theme = 'irobit';
END
$homelabschedule$;
