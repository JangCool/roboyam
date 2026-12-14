-- 홈 PC 왼쪽 열: 아추!(HIGHLIGHT)를 위로, 뉴스(POST_LIST, 대상 news)를 그 아래로 자리 바꿈(사용자 2026-12-14).
-- HomeLayoutDefaults.irobit() · 설치 프리셋(irobit.structure.json)과 같은 자리.
--
-- 기본 테마(irobit) 홈 배치를 저장한 설치에서, 뉴스 바로 아래(같은 x·같은 폭)에 아추!가 붙어 있을 때만 두 칸의 y 를 맞바꾼다.
-- 높이가 달라도 왼쪽 열 전체 높이는 같다(아추! y = 뉴스 y, 뉴스 y = 뉴스 y + 아추! 높이). 이미 바꾼 배치·운영자가 옮긴 배치는 건드리지 않는다(다시 돌려도 안전).
DO $homeachuabovenews$
DECLARE
    v_items  jsonb;
    v_news   text;
    v_nx     int;
    v_ny     int;
    v_nw     int;
    v_nh     int;
    v_achu   text;
    v_ah     int;
BEGIN
    SELECT items INTO v_items FROM home_layouts WHERE theme = 'irobit';
    IF v_items IS NULL THEN
        RETURN; -- 저장한 배치가 없다 — 서버가 HomeLayoutDefaults 를 쓴다(새 설치는 설치 프리셋)
    END IF;

    SELECT e ->> 'gadgetId', (e ->> 'x')::int, (e ->> 'y')::int, (e ->> 'w')::int, (e ->> 'h')::int
      INTO v_news, v_nx, v_ny, v_nw, v_nh
      FROM jsonb_array_elements(v_items) e
      JOIN home_gadgets g ON g.id::text = e ->> 'gadgetId'
     WHERE g.type = 'POST_LIST' AND g.config -> 'boardIds' ? 'news'
     ORDER BY (e ->> 'y')::int, (e ->> 'x')::int
     LIMIT 1;
    IF v_news IS NULL THEN
        RETURN;
    END IF;

    SELECT e ->> 'gadgetId', (e ->> 'h')::int
      INTO v_achu, v_ah
      FROM jsonb_array_elements(v_items) e
      JOIN home_gadgets g ON g.id::text = e ->> 'gadgetId'
     WHERE g.type = 'HIGHLIGHT' AND g.desktop
       AND (e ->> 'x')::int = v_nx AND (e ->> 'w')::int = v_nw AND (e ->> 'y')::int = v_ny + v_nh
     LIMIT 1;
    IF v_achu IS NULL THEN
        RETURN;
    END IF;

    SELECT jsonb_agg(CASE
               WHEN e ->> 'gadgetId' = v_achu THEN jsonb_set(e, '{y}', to_jsonb(v_ny))
               WHEN e ->> 'gadgetId' = v_news THEN jsonb_set(e, '{y}', to_jsonb(v_ny + v_ah))
               ELSE e END)
      INTO v_items FROM jsonb_array_elements(v_items) e;

    UPDATE home_layouts SET items = v_items, updated_at = now() WHERE theme = 'irobit';
END
$homeachuabovenews$;
