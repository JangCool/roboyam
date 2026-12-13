-- 홈 「AI·로봇 일정」·「경제 일정」 가젯을 3줄로(사용자 2026-12-14 「다가오는 일정목록 경제일정 빼고 3줄로 … 새로추가되는 경제일정도 3줄로표현해」).
--
-- 기본 테마(irobit) 홈의 두 가젯(LAB_SCHEDULE · ECONOMY_SCHEDULE)마다:
--   ① config.count = 3
--   ② PC 배치: 5줄 높이(8칸)였으면 3줄 높이(6칸 — V338 의 3줄 높이)로 줄이고, 그 가젯 칸 범위 안(x 가 가젯 안에 다 드는 것)에서 아래에 있던 가젯은 줄인 만큼 올린다.
--      이미 6칸 이하면 높이는 그대로. 모바일 차례는 그대로.
DO $homeschedulesthree$
DECLARE
    v_items  jsonb;
    v_now    timestamptz := now();
    v_new_h  int := 6;
    r        record;
    v_cut    int;
BEGIN
    SELECT items INTO v_items FROM home_layouts WHERE theme = 'irobit';
    IF v_items IS NULL THEN
        RETURN;
    END IF;

    FOR r IN
        SELECT e ->> 'gadgetId' AS id, (e ->> 'x')::int AS x, (e ->> 'y')::int AS y, (e ->> 'w')::int AS w, (e ->> 'h')::int AS h
        FROM jsonb_array_elements(v_items) e
        JOIN home_gadgets g ON g.id::text = e ->> 'gadgetId'
        WHERE g.type IN ('LAB_SCHEDULE', 'ECONOMY_SCHEDULE')
    LOOP
        UPDATE home_gadgets SET config = coalesce(config, '{}'::jsonb) || '{"count": 3}'::jsonb WHERE id::text = r.id;
        IF r.h > v_new_h THEN
            v_cut := r.h - v_new_h;
            SELECT jsonb_agg(CASE
                       WHEN e ->> 'gadgetId' = r.id THEN jsonb_set(e, '{h}', to_jsonb(v_new_h))
                       WHEN (e ->> 'y')::int >= r.y + r.h AND (e ->> 'x')::int >= r.x AND (e ->> 'x')::int + (e ->> 'w')::int <= r.x + r.w
                           THEN jsonb_set(e, '{y}', to_jsonb((e ->> 'y')::int - v_cut))
                       ELSE e END)
            INTO v_items FROM jsonb_array_elements(v_items) e;
        END IF;
    END LOOP;

    UPDATE home_layouts SET items = v_items, updated_at = v_now WHERE theme = 'irobit';
END
$homeschedulesthree$;
