-- 멘탈회복센터(stock-rest) 운영 방식(사용자 2026-12-08 정책 확정) — 19금 없이 운영(allow_adult 그대로 false), 코스프레·비키니·화보는 일반 글.
-- 주식 페이지 휴게소 카드는 멘탈회복센터 + 영상·짤(video) 을 섞어 보여 준다. 모두 「운영자가 바꾸지 않은 경우만」.
--
-- ① 말머리 — 고유 말머리가 V301 기본(사진·일상·유머·인증) 그대로일 때만 아래 차례로 바꾼다.
--    코스프레(PURPLE) · 화보(INDIGO) · 패션(TEAL) · 유머(PINK) · 일상(GREEN) · 명상(SKY — 차분한 색) · 후방주의(AMBER) · 전방주의(ORANGE — 둘 다 주의 색).
--    · 유머·일상은 그 줄을 그대로 두고 차례만 옮긴다(글의 말머리가 이어진다).
--    · 사진·인증은 관리자 게시판 저장과 같은 규칙 — 쓰는 글이 없으면 지우고(BoardService 의 「빠진 기존 말머리는 지운다」),
--      쓰는 글이 있으면 지우지 않고 끈다(active = false — 글쓰기에서 고를 수 없고, 이미 단 글은 말머리를 그대로 보인다. 관리자 화면의 「사용 안 함」과 같다).
--      posts.prefix_id 는 FK 가 없어 지우면 글이 없는 말머리 ID 를 가리키게 되므로 지우지 않는다.
-- ② 게시판 안내(intro_text, 500자까지 — BoardFields.TEXT_MAX) — 비어 있을 때만 운영 규칙을 넣는다. 글자 칸(줄바꿈 그대로 보임)이라 ✅·🚫·📌 머리와 · 줄로 나눠 읽기 쉽게. 설명(description)은 사용자 문장이라 그대로.
-- ④ 목록 모양 — 갤러리형(GALLERY, V301 기본)이면 게시판형(LIST)으로(사용자 「목록은 게시판형으로 기본을 두고」). 보기 바꾸기(view_toggle)는 켠 채로 둬 갤러리로 바꿔 볼 수 있다.
--    주식 페이지 휴게소 카드는 목록 모양과 상관없이 사진이 있는 글만 고른다(StockRestService).
-- ⑤ 게시판 표시색 — ORANGE(V301 기본)면 GREEN 으로(회복·안정 느낌 — 메뉴 아이콘(V306 heartbeat)이 이 색으로 칠해진다).
-- ③ stock_settings.rest_board_slugs — 'stock-rest' 그대로면 'stock-rest,video'(video 게시판이 있을 때, 또는 설치 전 빈 DB — 설치 프리셋이 video 를 만든다).
--    칸 기본값도 'stock-rest,video'. 없는·꺼진·성인 전용 게시판은 휴게소 API(StockRestService)가 건너뛴다.
-- 빈 DB 의 게시판·말머리는 설치 프리셋(install-presets/irobit.structure.json · irobit.json)이 만든다. 서버는 이 마이그레이션 뒤에 뜨므로 게시판 캐시는 비어 있다.
-- ID 는 그 시각의 Snowflake(EPOCH 2026-01-01 UTC, 노드 1023 — 마이그레이션용 노드, V211·V301 과 같은 방식) + 순번(이미 있으면 건너뛴다).

ALTER TABLE stock_settings ALTER COLUMN rest_board_slugs SET DEFAULT 'stock-rest,video';
UPDATE stock_settings SET rest_board_slugs = 'stock-rest,video'
 WHERE rest_board_slugs = 'stock-rest'
   AND (EXISTS (SELECT 1 FROM boards WHERE slug = 'video')
        OR NOT EXISTS (SELECT 1 FROM installation WHERE id = 1 AND status = 'COMPLETED'));

UPDATE boards SET layout = 'LIST', updated_at = now() WHERE slug = 'stock-rest' AND layout = 'GALLERY';
UPDATE boards SET color = 'GREEN', updated_at = now() WHERE slug = 'stock-rest' AND color = 'ORANGE';

UPDATE boards
   SET intro_text = '✅ 올려도 돼요' || chr(10)
                 || '· 코스프레 · 잡지·공식 화보 · 수영복·비키니 · 패션' || chr(10)
                 || '· 행사·모델 공식 사진' || chr(10)
                 || '' || chr(10)
                 || '🚫 안 돼요' || chr(10)
                 || '· 성기·유두 노출, 성적인 자세 강조, 특정 부위 클로즈업·몰카 구도, 비치는 노출' || chr(10)
                 || '· 미성년자(또는 미성년으로 보이는 사람)의 선정적 사진' || chr(10)
                 || '· 일반인 무단 사진·도촬, 합성(딥페이크)' || chr(10)
                 || '· 성적 비하 댓글, 성인 사이트·성매매 홍보 링크' || chr(10)
                 || '' || chr(10)
                 || '📌 꼭 지켜 주세요' || chr(10)
                 || '· 화보는 출처를 꼭 적어 주세요. 권리자 신고가 오면 임시조치합니다.' || chr(10)
                 || '· 노출이 있어 주변 눈치가 보이는 사진은 「후방주의」나 「전방주의」 말머리를 골라 주세요.' || chr(10)
                 || '· 어기면 숨김·삭제, 반복하면 제재됩니다.',
       updated_at = now()
 WHERE slug = 'stock-rest' AND (intro_text IS NULL OR btrim(intro_text) = '');

DO $stockrestprefix$
DECLARE
    v_board  bigint;
    v_base   bigint := ((greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000)) << 22) | (1023::bigint << 12);
    v_seq    int := 0;
    v_now    timestamptz := now();
    v_names  text[];
    v_row    record;
    v_id     bigint;
    v_off    int := 90;
BEGIN
    SELECT id INTO v_board FROM boards WHERE slug = 'stock-rest';
    IF NOT FOUND THEN
        RETURN;
    END IF;
    SELECT coalesce(array_agg(name ORDER BY name), '{}') INTO v_names FROM board_prefixes WHERE board_id = v_board AND common_key IS NULL;
    IF v_names IS DISTINCT FROM (SELECT array_agg(n ORDER BY n) FROM unnest(ARRAY['사진', '일상', '유머', '인증']) AS n) THEN
        RETURN; -- 운영자가 말머리를 바꿨다
    END IF;

    -- 사진·인증 — 쓰는 글이 없으면 지우고, 있으면 끈다(뒤로 보낸다)
    FOR v_row IN SELECT p.id, p.name FROM board_prefixes p WHERE p.board_id = v_board AND p.common_key IS NULL AND p.name IN ('사진', '인증') ORDER BY p.sort_order LOOP
        IF EXISTS (SELECT 1 FROM posts WHERE board_id = v_board AND prefix_id = v_row.id) THEN
            UPDATE board_prefixes SET active = false, sort_order = v_off, updated_at = v_now WHERE id = v_row.id;
            v_off := v_off + 1;
        ELSE
            DELETE FROM board_prefixes WHERE id = v_row.id;
        END IF;
    END LOOP;

    -- 유머·일상 — 그 줄 그대로 차례만
    UPDATE board_prefixes SET sort_order = 13, updated_at = v_now WHERE board_id = v_board AND common_key IS NULL AND name = '유머';
    UPDATE board_prefixes SET sort_order = 14, updated_at = v_now WHERE board_id = v_board AND common_key IS NULL AND name = '일상';

    FOR v_row IN
        SELECT * FROM (VALUES (10, '코스프레', 'PURPLE'), (11, '화보', 'INDIGO'), (12, '패션', 'TEAL'), (15, '명상', 'SKY'), (16, '후방주의', 'AMBER'), (17, '전방주의', 'ORANGE'))
            AS t (ord, name, color)
        ORDER BY ord
    LOOP
        LOOP
            v_seq := v_seq + 1;
            v_id := v_base | v_seq;
            EXIT WHEN NOT EXISTS (SELECT 1 FROM board_prefixes WHERE id = v_id);
        END LOOP;
        INSERT INTO board_prefixes (id, board_id, common_key, name, staff_only, color, active, sort_order, created_at, updated_at)
        VALUES (v_id, v_board, NULL, v_row.name, false, v_row.color, true, v_row.ord, v_now, v_now);
    END LOOP;
END
$stockrestprefix$;
