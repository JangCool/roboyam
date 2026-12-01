-- 전방/후방 게시판 → 「몸스타그램」(사용자 2026-12-01 「몸매자랑 느낌, MZ 스럽게 · 설명도 알맞게 · 전방 후방 말머리도 · 비키니처럼 좀 선정적일 수 있는 것도 너무 티 나지 않게」).
-- 새 설치는 설치 프리셋(irobit.json · irobit.structure.json — 같은 커밋에서 고침)이 같은 값을 넣는다. 이 파일은 이미 설치된 DB 를 맞춘다.
-- 이미 설치된 DB 에서만(installation.status = COMPLETED 이고 board_preset_applied_at 이 있는 곳). 다시 돌아도 그대로다(조건마다 「아직 아니면」).
-- ① boards frontback: 이름이 설치 기본값(전방/후방)일 때만 이름·영문 이름을, 설명이 설치 기본값(V270)일 때만 새 설명 — 운영자가 고친 값은 그대로. slug 는 그대로(주소 유지).
-- ② 말머리: 같은 이름이 없을 때만 전방·후방·오운완·비포·애프터·바프·핏체크·썸머핏·식단을 기존 말머리(짤·움짤·영상·썰·정보, 차례 10~14) 앞(차례 1~8)에 넣는다. 기존 말머리는 그대로 둔다(이미 쓴 글 유지 — 사용자 「같이 남기거나」).
-- ③ 커뮤니티 가젯 페이지의 frontback 갤러리 가젯: 제목이 「전방/후방」이면 「몸스타그램」으로.
-- 바꾼 것이 있으면 공개 메뉴 main 트리 버전을 1 올린다(메뉴 항목 이름 = 게시판 이름). ID 는 Snowflake(EPOCH 2026-01-01 UTC, 노드 1023 — V259·V270 과 같은 방식) + 순번.
-- 서버는 이 마이그레이션 뒤에 뜨므로 게시판·메뉴·가젯 캐시는 비어 있다(따로 비울 것 없음).
DO $bodystagram$
DECLARE
    v_base    bigint := ((greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000)) << 22) | (1023::bigint << 12);
    v_seq     int := 0;
    v_id      bigint;
    v_board   bigint;
    v_changed boolean := false;
    v_n       int;
    v_name    text;
    v_order   int;
BEGIN
    PERFORM 1 FROM installation i WHERE i.id = 1 AND i.status = 'COMPLETED' AND i.board_preset_applied_at IS NOT NULL;
    IF NOT FOUND THEN
        RETURN;
    END IF;

    -- ── ① 이름·설명 ────────────────────────────────────────────────────────────
    UPDATE boards SET name = '몸스타그램', name_en = 'Bodystagram', updated_at = now()
     WHERE slug = 'frontback' AND name = '전방/후방';
    GET DIAGNOSTICS v_n = ROW_COUNT;
    v_changed := v_changed OR v_n > 0;
    UPDATE boards SET description = '운동으로 만든 몸, 여기서 자랑해요. 오운완 인증·바프·핏체크·썸머핏까지 모두 환영! 노출이 있는 사진도 올라오니 공공장소에서는 주변을 살피고 열어 주세요.', updated_at = now()
     WHERE slug = 'frontback' AND description = '주변을 살펴야 하는 짤·영상·썰을 나누는 게시판이에요. 공공장소에서는 주의해서 열어 주세요.';

    -- ── ② 말머리 ──────────────────────────────────────────────────────────────
    SELECT id INTO v_board FROM boards WHERE slug = 'frontback';
    IF v_board IS NOT NULL THEN
        v_order := 1;
        FOREACH v_name IN ARRAY ARRAY['전방', '후방', '오운완', '비포·애프터', '바프', '핏체크', '썸머핏', '식단'] LOOP
            IF NOT EXISTS (SELECT 1 FROM board_prefixes WHERE board_id = v_board AND lower(name) = lower(v_name)) THEN
                LOOP
                    v_seq := v_seq + 1;
                    v_id := v_base | v_seq;
                    EXIT WHEN NOT EXISTS (SELECT 1 FROM board_prefixes WHERE id = v_id);
                END LOOP;
                INSERT INTO board_prefixes (id, board_id, common_key, name, staff_only, color, active, sort_order, created_at, updated_at, adult_only)
                VALUES (v_id, v_board, NULL, v_name, false, NULL, true, v_order, now(), now(), false);
                v_changed := true;
            END IF;
            v_order := v_order + 1;
        END LOOP;
    END IF;

    -- ── ③ 커뮤니티 가젯 제목 ─────────────────────────────────────────────────
    UPDATE home_gadgets g
       SET title = '몸스타그램'
     WHERE g.title = '전방/후방'
       AND g.config -> 'boardIds' = '["frontback"]'::jsonb;
    GET DIAGNOSTICS v_n = ROW_COUNT;
    v_changed := v_changed OR v_n > 0;

    IF v_changed THEN
        UPDATE menu_sets SET version = version + 1 WHERE set_key = 'main';
    END IF;
END
$bodystagram$;
