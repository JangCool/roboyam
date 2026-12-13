-- 「다가오는 일정」 → 「AI·로봇 일정」, 경제 일정은 따로 「경제 일정」 가젯(ECONOMY_SCHEDULE)으로(사용자 2026-12-14
-- 「다가오는 일정에 AI, 로봇 일정으로 바꾸고.. 영상짤 밑에 경제 일정 가젯 동일한 UI로 다가오는 일정 UI로 만들어줘」).
--
--   ① 이름: 제목이 「다가오는 일정」(V343)·「마감 다가오는 일정」(옛 이름) 그대로인 일정 가젯은 「AI·로봇 일정」으로. 운영자가 바꾼 제목은 그대로 둔다.
--   ② 경제 일정 섞기 칸(config.economy — V343)은 없앤다(서버·화면에서 칸을 뺐다).
--   ③ 기본 테마(irobit) 홈에 경제 일정 가젯이 아직 없고 일정 가젯(LAB_SCHEDULE)이 있으면:
--      · 새 가젯 한 줄(줄 수 5, 가젯 유형 ONE, 「더보기」 = /stock/events, 머리 모양은 일정 가젯 것 + 아이콘 pi-calendar-clock)
--      · PC 배치: 일정 가젯 바로 오른쪽(같은 y·같은 높이, 가로 9칸 — 영상·짤 아래). 오른쪽에 자리가 없으면(24칸 넘음) 일정 가젯 바로 아래.
--        새 칸 범위(x 겹침)에서 그 자리부터 아래에 있는 가젯은 새 높이만큼 내린다(V338 과 같은 방식).
--      · 모바일 차례: 일정 가젯 바로 다음(차례 목록이 없으면 그대로 — 화면이 PC 차례로 그린다).
UPDATE home_gadgets SET title = 'AI·로봇 일정' WHERE type = 'LAB_SCHEDULE' AND title IN ('다가오는 일정', '마감 다가오는 일정');
UPDATE home_gadgets SET config = config - 'economy' WHERE type = 'LAB_SCHEDULE' AND config ? 'economy';

DO $homeeconomyschedule$
DECLARE
    v_items  jsonb;
    v_order  jsonb;
    v_cols   int;
    v_lab    text;
    v_lx     int;
    v_ly     int;
    v_lw     int;
    v_lh     int;
    v_x      int;
    v_y      int;
    v_w      int := 9;
    v_h      int;
    v_style  jsonb;
    v_now    timestamptz := now();
    v_base   bigint := ((greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000)) << 22) | (1023::bigint << 12);
    v_seq    int := 0;
    v_id     bigint;
    v_pos    int;
BEGIN
    SELECT items, mobile_order, columns INTO v_items, v_order, v_cols FROM home_layouts WHERE theme = 'irobit';
    IF v_items IS NULL THEN
        RETURN;
    END IF;
    IF EXISTS (SELECT 1 FROM jsonb_array_elements(v_items) e JOIN home_gadgets g ON g.id::text = e ->> 'gadgetId' WHERE g.type = 'ECONOMY_SCHEDULE') THEN
        RETURN;
    END IF;
    SELECT e ->> 'gadgetId', (e ->> 'x')::int, (e ->> 'y')::int, (e ->> 'w')::int, (e ->> 'h')::int, g.style
    INTO v_lab, v_lx, v_ly, v_lw, v_lh, v_style
    FROM jsonb_array_elements(v_items) e
    JOIN home_gadgets g ON g.id::text = e ->> 'gadgetId'
    WHERE g.type = 'LAB_SCHEDULE'
    ORDER BY (e ->> 'y')::int
    LIMIT 1;
    IF v_lab IS NULL THEN
        RETURN;
    END IF;

    v_h := v_lh;
    IF v_lx + v_lw + v_w <= coalesce(v_cols, 24) THEN
        v_x := v_lx + v_lw;
        v_y := v_ly;
    ELSE
        v_x := v_lx;
        v_y := v_ly + v_lh;
        v_w := v_lw;
    END IF;

    LOOP
        v_seq := v_seq + 1;
        v_id := v_base | v_seq;
        EXIT WHEN NOT EXISTS (SELECT 1 FROM home_gadgets WHERE id = v_id);
    END LOOP;
    INSERT INTO home_gadgets (id, theme, type, title, desktop, mobile, style, config, more, created_at)
    VALUES (v_id, 'irobit', 'ECONOMY_SCHEDULE', '경제 일정', true, true,
            coalesce(v_style, '{}'::jsonb) || '{"icon": "pi-calendar-clock"}'::jsonb, '{"cardStyle": "ONE", "count": 5}'::jsonb,
            '{"to": "/stock/events", "label": null}'::jsonb, v_now);

    -- 새 칸 범위(x 겹침)에서 새 자리(y)부터 아래에 있는 가젯을 v_h 칸 내리고 새 칸을 넣는다
    SELECT jsonb_agg(CASE
               WHEN (e ->> 'y')::int >= v_y AND (e ->> 'x')::int < v_x + v_w AND (e ->> 'x')::int + (e ->> 'w')::int > v_x
                   THEN jsonb_set(e, '{y}', to_jsonb((e ->> 'y')::int + v_h))
               ELSE e END)
    INTO v_items FROM jsonb_array_elements(v_items) e;
    v_items := v_items || jsonb_build_array(jsonb_build_object('h', v_h, 'w', v_w, 'x', v_x, 'y', v_y, 'gadgetId', v_id::text));

    IF v_order IS NOT NULL THEN
        SELECT ord INTO v_pos FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord) WHERE id = v_lab;
        IF v_pos IS NULL THEN
            v_order := v_order || to_jsonb(v_id::text);
        ELSE
            v_order := (SELECT jsonb_agg(id ORDER BY ord) FROM (
                SELECT to_jsonb(id) AS id, ord::numeric AS ord FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord)
                UNION ALL SELECT to_jsonb(v_id::text), v_pos + 0.5) s);
        END IF;
    END IF;

    UPDATE home_layouts SET items = v_items, mobile_order = v_order, updated_at = v_now WHERE theme = 'irobit';
END
$homeeconomyschedule$;
