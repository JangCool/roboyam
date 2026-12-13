-- 「마감 다가오는 일정」(LAB_SCHEDULE) → 「다가오는 일정」, 홈은 주식 경제 일정도 섞어 5줄(사용자 2026-12-14
-- 「마감다가오는 일정을 5줄로 늘리고 경제 일정이랑 같이 보여줘」「기존 마감다가오는 일정에 표현해」「아추 밑에 위치」「마감 다가오는 일정 말을 다른말로」).
--
--   ① 이름: 제목이 옛 이름 그대로인 일정 가젯(홈·가젯 페이지 모두)은 「다가오는 일정」으로. 운영자가 바꾼 제목은 그대로 둔다.
--   ② 기본 테마(irobit) 홈의 일정 가젯: config.count = 5 · config.economy = true(경제 일정 섞기 — 서버 GadgetConfigs · admin-web UtilGadgetConfig 칸)
--   ③ PC 배치: 줄이 3 → 5 로 늘어 세로 2칸(v_add) 늘리고, 그 아래 겹치는 가젯(같은 칸 범위)은 같은 만큼 내린다(V338 과 같은 방식). 이미 5줄이면 늘리지 않는다.
--   ④ 모바일 차례: 일정 가젯을 첫 「아추!」(HIGHLIGHT) 바로 다음으로 옮긴다(차례 목록이 없거나 아추!가 없으면 그대로).
UPDATE home_gadgets SET title = '다가오는 일정' WHERE type = 'LAB_SCHEDULE' AND title = '마감 다가오는 일정';

DO $homescheduleeconomy$
DECLARE
    v_items  jsonb;
    v_order  jsonb;
    v_id     text;
    v_count  int;
    v_x      int;
    v_y      int;
    v_w      int;
    v_h      int;
    v_add    int := 2;
    v_hl     text;
    v_pos    int;
    v_now    timestamptz := now();
BEGIN
    SELECT items, mobile_order INTO v_items, v_order FROM home_layouts WHERE theme = 'irobit';
    IF v_items IS NULL THEN
        RETURN;
    END IF;
    SELECT e ->> 'gadgetId', (e ->> 'x')::int, (e ->> 'y')::int, (e ->> 'w')::int, (e ->> 'h')::int, coalesce((g.config ->> 'count')::int, 5)
    INTO v_id, v_x, v_y, v_w, v_h, v_count
    FROM jsonb_array_elements(v_items) e
    JOIN home_gadgets g ON g.id::text = e ->> 'gadgetId'
    WHERE g.type = 'LAB_SCHEDULE'
    ORDER BY (e ->> 'y')::int
    LIMIT 1;
    IF v_id IS NULL THEN
        RETURN;
    END IF;

    UPDATE home_gadgets SET config = coalesce(config, '{}'::jsonb) || '{"count": 5, "economy": true}'::jsonb WHERE id::text = v_id;

    IF v_count < 5 THEN
        SELECT jsonb_agg(CASE
                   WHEN e ->> 'gadgetId' = v_id THEN jsonb_set(e, '{h}', to_jsonb(v_h + v_add))
                   WHEN (e ->> 'y')::int >= v_y + v_h AND (e ->> 'x')::int < v_x + v_w AND (e ->> 'x')::int + (e ->> 'w')::int > v_x
                       THEN jsonb_set(e, '{y}', to_jsonb((e ->> 'y')::int + v_add))
                   ELSE e END)
        INTO v_items FROM jsonb_array_elements(v_items) e;
    END IF;

    IF v_order IS NOT NULL THEN
        SELECT t.id INTO v_hl
        FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord)
        JOIN home_gadgets g ON g.id::text = t.id
        WHERE g.type = 'HIGHLIGHT'
        ORDER BY t.ord
        LIMIT 1;
        IF v_hl IS NOT NULL THEN
            v_order := (SELECT coalesce(jsonb_agg(to_jsonb(id) ORDER BY ord), '[]'::jsonb)
                        FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord) WHERE id <> v_id);
            SELECT ord INTO v_pos FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord) WHERE id = v_hl;
            v_order := (SELECT jsonb_agg(id ORDER BY ord) FROM (
                SELECT to_jsonb(id) AS id, ord::numeric AS ord FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord)
                UNION ALL SELECT to_jsonb(v_id), v_pos + 0.5) s);
        END IF;
    END IF;

    UPDATE home_layouts SET items = v_items, mobile_order = v_order, updated_at = v_now WHERE theme = 'irobit';
END
$homescheduleeconomy$;
