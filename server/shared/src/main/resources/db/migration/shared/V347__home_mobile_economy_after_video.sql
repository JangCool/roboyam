-- 휴대폰 홈: 「경제 일정」(ECONOMY_SCHEDULE)을 영상·짤 갤러리(대상 게시판 video) 바로 다음으로(사용자 2026-12-14 「경제일정은 영상짤가젯 밑으로나와야지」).
-- PC 배치는 이미 영상·짤 바로 아래(V345)라 그대로. 「AI·로봇 일정」은 아추! 아래 그대로. 차례 목록이 없거나 둘 중 하나가 없으면 아무것도 하지 않는다.
DO $homemobileeconomy$
DECLARE
    v_order  jsonb;
    v_eco    text;
    v_video  text;
    v_pos    int;
BEGIN
    SELECT mobile_order INTO v_order FROM home_layouts WHERE theme = 'irobit';
    IF v_order IS NULL THEN
        RETURN;
    END IF;
    SELECT t.id INTO v_eco FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord)
    JOIN home_gadgets g ON g.id::text = t.id WHERE g.type = 'ECONOMY_SCHEDULE' ORDER BY t.ord LIMIT 1;
    SELECT t.id INTO v_video FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord)
    JOIN home_gadgets g ON g.id::text = t.id WHERE g.type = 'GALLERY' AND g.config -> 'boardIds' ? 'video' ORDER BY t.ord LIMIT 1;
    IF v_eco IS NULL OR v_video IS NULL THEN
        RETURN;
    END IF;

    v_order := (SELECT coalesce(jsonb_agg(to_jsonb(id) ORDER BY ord), '[]'::jsonb)
                FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord) WHERE id <> v_eco);
    SELECT ord INTO v_pos FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord) WHERE id = v_video;
    v_order := (SELECT jsonb_agg(id ORDER BY ord) FROM (
        SELECT to_jsonb(id) AS id, ord::numeric AS ord FROM jsonb_array_elements_text(v_order) WITH ORDINALITY AS t(id, ord)
        UNION ALL SELECT to_jsonb(v_eco), v_pos + 0.5) s);

    UPDATE home_layouts SET mobile_order = v_order, updated_at = now() WHERE theme = 'irobit';
END
$homemobileeconomy$;
