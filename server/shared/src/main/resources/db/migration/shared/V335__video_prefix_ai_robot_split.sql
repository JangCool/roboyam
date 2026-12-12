-- 영상·짤 말머리 「AI·로봇」을 「AI」와 「로봇」으로 나눔(사용자 2026-12-13 「영상짤 말머리 AI·로봇 하나로 하지 말고 구분해」).
--
-- ① 있던 「AI·로봇」 줄은 이름만 「AI」로(같은 ID — AI·자율주행 글은 그대로 AI).
-- ② 바로 뒤 차례에 「로봇」 말머리를 새로 만들고(같은 색·켜짐), 뒤 말머리들은 한 칸씩 민다.
-- ③ 로봇이 주인공인 글(제목에 로봇 · 보스턴 다이나믹스·다이내믹스(띄어쓰기 무관) · 아틀라스 · 옵티머스)은 「로봇」으로 옮긴다.
-- 운영자가 이미 이름을 바꿨거나 「로봇」 말머리가 이미 있으면 아무것도 하지 않는다.
DO $videoprefixsplit$
DECLARE
    v_board  bigint;
    v_old    board_prefixes%ROWTYPE;
    v_now    timestamptz := now();
    v_base   bigint := ((greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000)) << 22) | (1023::bigint << 12);
    v_seq    int := 0;
    v_id     bigint;
BEGIN
    SELECT id INTO v_board FROM boards WHERE slug = 'video';
    IF v_board IS NULL THEN
        RETURN;
    END IF;
    SELECT * INTO v_old FROM board_prefixes WHERE board_id = v_board AND common_key IS NULL AND name = 'AI·로봇';
    IF v_old.id IS NULL OR EXISTS (SELECT 1 FROM board_prefixes WHERE board_id = v_board AND name IN ('AI', '로봇')) THEN
        RETURN;
    END IF;

    UPDATE board_prefixes SET sort_order = sort_order + 1, updated_at = v_now WHERE board_id = v_board AND sort_order > v_old.sort_order;
    UPDATE board_prefixes SET name = 'AI', updated_at = v_now WHERE id = v_old.id;

    LOOP
        v_seq := v_seq + 1;
        v_id := v_base | v_seq;
        EXIT WHEN NOT EXISTS (SELECT 1 FROM board_prefixes WHERE id = v_id);
    END LOOP;
    INSERT INTO board_prefixes (id, board_id, common_key, name, staff_only, color, active, sort_order, adult_only, counsel, template_key, created_at, updated_at)
    VALUES (v_id, v_board, NULL, '로봇', v_old.staff_only, v_old.color, v_old.active, v_old.sort_order + 1, v_old.adult_only, false, v_old.template_key, v_now, v_now);

    UPDATE posts SET prefix_id = v_id
    WHERE board_id = v_board AND prefix_id = v_old.id
      AND (title LIKE '%로봇%' OR title LIKE '%보스턴%다이%믹스%' OR title LIKE '%아틀라스%' OR title LIKE '%옵티머스%');
END
$videoprefixsplit$;
