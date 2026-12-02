-- 데모 팩 패치 0008 — 사용기 게시판(review) 없애기 · 팁·강좌 나누기 맞추기
-- (docs/features/tips-contract.md 「팁·강좌 나누기」 · trial-group-contract.md 「체험단 기본 후기 게시판」, 사용자 결정 2026-12-02 — 운영은 관리자 API 로 먼저 적용)
--
-- 변수: :'demo_now' · :demo_id_base — 이 패치는 새 행 ID 를 만들지 않는다.
-- 게시판·말머리는 구조(설치 프리셋 irobit.structure.json — 같은 날 손으로 고침)라 팩에 담기지 않고, 글은 그 ID 를 가리킨다 — ID 를 적지 않고 slug·말머리 이름으로 찾는다.
-- 프리셋에서 사용기 게시판이 빠졌다. 그런데 이 패치 앞의 팩은 사용기 게시판을 가리킨다(체험단 모집 trials.review_board_id 는 외래 키라 그 게시판이 없으면 복원이 실패한다) —
-- 그래서 이 패치를 돌릴 때만 「다리 프리셋」(지금 프리셋 + 사용기 게시판 줄과 그 말머리 줄)이 든 api jar 로 빌드 서버를 띄운다. 이 패치를 거친 팩은 사용기 게시판을 가리키지 않으므로
-- 다음 갱신부터는 보통 jar 로 된다. 끝에서 빌드 DB 의 사용기 게시판·말머리를 지워(운영과 같게) 남은 참조가 없는지 확인한다.
-- 원고도 같은 내용으로 고쳤다: seed/demo/content/review.json 을 지우고 글을 주제 게시판 원고(ai·robot·it·appliance·life·game·car·entertainment)로 옮김,
-- seed/demo/ai-members.json(쓰는 게시판·AI 글), notice·bugs·requests 원고의 옛 이름. 패치 0002·0003 의 slug review 도 appliance 로(이미 적용한 팩에는 다시 돌지 않는다).
--
-- 고치는 것
--  1) 사용기 글 옮기기(제목으로 찾음 — 표는 원고 옮기기와 같다, 글의 updated_at 은 그대로 — 처음부터 그 게시판이었던 것으로). 말머리는 받는 게시판의 「사용기」
--     (2026-12-02 ai·robot·it·appliance·life·pet·game 의 「기타」 앞에 생김). 연예·자동차 글은 그 게시판에 「사용기」가 없어 드라마·영화·시승·리뷰·정비·관리.
--     AI 회원 새벽러너의 사용기 글(스마트워치) → IT·하드웨어 「사용기」. 체험단 사용기 글 3개(0002·0003) → 스마트 가전 「체험단」(공통 TRIAL).
--     댓글·구매 인증·AI 회원 초안의 board_id 도 같이 옮긴다. 태그 집계 날 표시(post_tag_dirty_days)는 옮긴 글의 날·새 게시판으로 다시 단다.
--  2) 체험단 모집 셋의 사용기 게시판 = 스마트 가전(appliance — 체험단 기본 후기 게시판), 끝난 모집 설명의 「사용기 게시판에」 → 「스마트 가전 게시판에」.
--  3) AI 회원 쓰는 게시판(ai_member_profiles.board_ids): 살림고수는 review 빼기(appliance 는 이미 있음) · 새벽러너 review → it · 집사3년차 review 빼기.
--     구조 설치용 irobit.ai-members.json 과 같다.
--  4) /tips(팁·강좌) 하이라이트 중 묶음 밖으로 나간 글(사용기 둘)은 지운다 — 운영자가 고른 글은 묶음 밖이어도 보이므로 남기면 팁·강좌 머리에 사용기가 선다.
--     그 하이라이트 그림 파일 줄도 지운다(팩 파일에서 빠진다). 남은 tips 하이라이트 차례는 빈칸 없이 다시 매긴다.
--  5) 글·댓글 문구의 옛 이름(이용 안내 공지·그 공지 댓글 둘·버그 신고 글·기능 요청 글 둘) — 원고와 같은 글자로. 글의 updated_at 은 그대로.
--  6) 빌드 DB 정리: 팩 밖 집계(board_activity_daily·post_tag_daily)의 사용기 줄 지우기 → 사용기 게시판을 가리키는 줄이 남았는지 모든 board_id 칸에서 확인 → 사용기 말머리·게시판 지우기.
--  리뷰어 칭호(titles reviewer)의 조건 「사용기(slug review) 3편」은 그대로 둔다 — 조건 게시판은 미확정(trial-group-contract 「체험단 기본 후기 게시판」).

DO $$
DECLARE
    v_review bigint; v_app bigint; v_trial_prefix bigint;
    v_n integer;
    v_total integer := 0;
    v_bad text;
    m record;
BEGIN
    SELECT id INTO v_review FROM boards WHERE slug = 'review';
    IF v_review IS NULL THEN
        RAISE EXCEPTION '사용기 게시판(slug review)이 빌드 DB 에 없다 — 다리 프리셋(지금 프리셋 + 사용기 게시판·말머리 줄)이 든 api jar 로 빌드 서버를 띄울 것';
    END IF;
    SELECT id INTO v_app FROM boards WHERE slug = 'appliance';
    SELECT id INTO v_trial_prefix FROM board_prefixes WHERE board_id = v_app AND common_key = 'TRIAL' AND active;
    IF v_app IS NULL OR v_trial_prefix IS NULL THEN
        RAISE EXCEPTION '스마트 가전 게시판 또는 그 체험단 말머리(TRIAL)가 없다 — 2026-12-02 프리셋이 든 jar 로 띄울 것';
    END IF;

    -- 1) 글 옮기기 — (제목, 갈 게시판 slug, 말머리 이름)
    FOR m IN SELECT * FROM (VALUES
        ('한 달 써 본 노이즈캔슬링 무선 이어폰 후기', 'it', '사용기'),
        ('『로봇과 함께 사는 법』 읽고 남기는 짧은 후기', 'robot', '사용기'),
        ('교육용 휴머노이드 키트 조립 2주 사용기', 'robot', '사용기'),
        ('AI 코딩 어시스턴트 3개월 써 본 솔직 후기', 'ai', '사용기'),
        ('회사 근처 24시 국밥집 한 달 출석 후기', 'life', '사용기'),
        ('무선 청소기에서 로봇청소기로 넘어간 2주 후기', 'appliance', '사용기'),
        ('스위치 2 반년 써 본 직장인 게이머 후기', 'game', '사용기'),
        ('한 달 써 본 폴더블폰, 바 형태로 다시 못 돌아갈 듯', 'it', '사용기'),
        ('드라마 「야간 정비소」 완주 후기 (스포 없음)', 'entertainment', '드라마'),
        ('전기차로 처음 맞는 겨울, 한 달 체감 후기', 'car', '시승·리뷰'),
        ('책상 위 로봇팔 키트 한 달 갖고 논 후기', 'robot', '사용기'),
        ('AI 음성 녹음기 한 달 써 보니 회의록이 사라졌다', 'ai', '사용기'),
        ('『처음 만나는 강화학습』 3주 완독 후기', 'ai', '사용기'),
        ('3만 원대 무선 충전 거치대 2주 사용기', 'it', '사용기'),
        ('한 달 써 본 저소음 기계식 키보드 후기', 'it', '사용기'),
        ('성수동 디저트 카페 두 군데 비교 후기', 'life', '사용기'),
        ('한 달 같이 산 가정용 로봇 펫 솔직 후기', 'appliance', '사용기'),
        ('인디 게임 「작은 등대의 밤」 엔딩 본 후기', 'game', '사용기'),
        ('블랙박스 2채널로 교체하고 한 달 후기', 'car', '정비·관리'),
        ('온수매트에서 전기요로 바꾼 겨울 첫 주 후기', 'life', '사용기'),
        ('캠핑 의자 세 개 써 보고 정착한 후기', 'life', '사용기'),
        ('스마트워치 수면 측정 두 달 써 보고 생활이 바뀐 점', 'it', '사용기'),
        ('극장판 「달의 뒷면 우편국」 보고 온 후기', 'entertainment', '영화'),
        ('AI 사진 정리 앱 2주 써 본 후기 (사진 3만 장 정리기)', 'ai', '사용기'),
        ('보온 텀블러 1년 써 본 짧은 후기', 'life', '사용기'),
        ('스마트워치 세 개째, 결국 남은 기능은 하나', 'it', '사용기')      -- AI 회원 새벽러너
    ) AS t(title, slug, prefix_name) LOOP
        DECLARE v_board bigint; v_prefix bigint;
        BEGIN
            SELECT id INTO v_board FROM boards WHERE slug = m.slug AND kind = 'GENERAL';
            SELECT id INTO v_prefix FROM board_prefixes WHERE board_id = v_board AND name = m.prefix_name AND common_key IS NULL;
            IF v_board IS NULL OR v_prefix IS NULL THEN
                RAISE EXCEPTION '게시판 % 또는 그 말머리 「%」가 없다', m.slug, m.prefix_name;
            END IF;
            UPDATE comments c SET board_id = v_board
              FROM posts p WHERE c.post_id = p.id AND p.board_id = v_review AND p.title = m.title AND p.trial_participant_id IS NULL AND c.board_id IS DISTINCT FROM v_board;
            UPDATE posts SET board_id = v_board, prefix_id = v_prefix WHERE board_id = v_review AND title = m.title AND trial_participant_id IS NULL;
            GET DIAGNOSTICS v_n = ROW_COUNT;
            IF v_n <> 1 THEN
                RAISE EXCEPTION '글 「%」 % 개 — 1개여야 한다', m.title, v_n;
            END IF;
            v_total := v_total + v_n;
        END;
    END LOOP;
    -- 체험단 사용기 글 → 스마트 가전 「체험단」
    UPDATE comments c SET board_id = v_app FROM posts p WHERE c.post_id = p.id AND p.board_id = v_review AND p.trial_participant_id IS NOT NULL;
    UPDATE posts SET board_id = v_app, prefix_id = v_trial_prefix WHERE board_id = v_review AND trial_participant_id IS NOT NULL;
    GET DIAGNOSTICS v_n = ROW_COUNT;
    IF v_n <> 3 THEN
        RAISE EXCEPTION '체험단 사용기 글 % 개 — 3개여야 한다(패치 0002)', v_n;
    END IF;
    v_total := v_total + v_n;
    SELECT count(*) INTO v_n FROM posts WHERE board_id = v_review;
    IF v_n > 0 THEN
        RAISE EXCEPTION '사용기 게시판에 옮기지 못한 글 % 개(표에 없는 제목)', v_n;
    END IF;
    RAISE NOTICE '글 % 개 옮김·말머리 바꿈', v_total;

    -- 옮긴 글을 따라가는 줄
    UPDATE comments c SET board_id = p.board_id FROM posts p WHERE c.post_id = p.id AND c.board_id = v_review;
    UPDATE purchase_proofs pp SET board_id = p.board_id FROM posts p WHERE pp.post_id = p.id AND pp.board_id = v_review;
    UPDATE ai_member_drafts d SET board_id = p.board_id FROM posts p WHERE p.id = coalesce(d.post_id, d.published_post_id) AND d.board_id = v_review;
    DELETE FROM post_tag_dirty_days WHERE board_id = v_review; -- 옮긴 글의 날·새 게시판으로 다시 다는 것은 이 블록 뒤(psql 변수 demo_now 가 DO 안에서는 안 풀린다)

    -- 2) 체험단 모집의 사용기 게시판
    UPDATE trials SET review_board_id = v_app WHERE review_board_id = v_review;
    UPDATE trials SET description = replace(description, '사용기 게시판에 사용기를 남겨 주세요', '스마트 가전 게시판에 사용기를 남겨 주세요')
     WHERE description LIKE '%사용기 게시판에 사용기를 남겨 주세요%';

    -- 3) AI 회원 쓰는 게시판
    UPDATE ai_member_profiles a SET board_ids = array_remove(a.board_ids, v_review)
      FROM profiles p WHERE p.user_id = a.user_id AND p.nickname IN ('살림고수', '집사3년차') AND v_review = ANY (a.board_ids);
    UPDATE ai_member_profiles a SET board_ids = array_replace(a.board_ids, v_review, (SELECT id FROM boards WHERE slug = 'it'))
      FROM profiles p WHERE p.user_id = a.user_id AND p.nickname = '새벽러너' AND v_review = ANY (a.board_ids);
    IF EXISTS (SELECT 1 FROM profiles p JOIN ai_member_profiles a ON a.user_id = p.user_id WHERE p.nickname = '살림고수' AND NOT (v_app = ANY (a.board_ids))) THEN
        RAISE EXCEPTION '살림고수의 쓰는 게시판에 스마트 가전이 없다';
    END IF;

    -- 4) /tips 하이라이트 — 묶음(tip·lecture) 밖 글은 지운다
    CREATE TEMP TABLE gone ON COMMIT DROP AS
    SELECT h.id, h.image_file_id FROM highlights h JOIN posts p ON p.id = h.post_id JOIN boards b ON b.id = p.board_id
     WHERE h.place = 'tips' AND b.slug NOT IN ('tip', 'lecture');
    DELETE FROM highlights WHERE id IN (SELECT id FROM gone);
    GET DIAGNOSTICS v_n = ROW_COUNT;
    DELETE FROM files f WHERE f.id IN (SELECT image_file_id FROM gone) AND f.purpose = 'HIGHLIGHT_IMAGE'
       AND NOT EXISTS (SELECT 1 FROM highlights h WHERE h.image_file_id = f.id);
    UPDATE highlights h SET sort_order = r.n
      FROM (SELECT id, (row_number() OVER (ORDER BY sort_order, id) - 1)::int + min(sort_order) OVER () AS n FROM highlights WHERE place = 'tips') r
     WHERE h.id = r.id AND h.sort_order IS DISTINCT FROM r.n;
    RAISE NOTICE 'tips 하이라이트 % 개 지움', v_n;

    -- 5) 옛 이름 문구
    FOR m IN SELECT * FROM (VALUES
        ('팁과강좌·사용기는 「팁·강좌·사용기」 페이지에서 한 번에 모아 볼 수 있습니다.', '팁과 강좌는 「팁·강좌」 페이지에서 한 번에 모아 볼 수 있습니다.'),
        ('정리 깔끔하네요. 팁·강좌·사용기 모아 보는 페이지 좋아요', '정리 깔끔하네요. 팁·강좌 모아 보는 페이지 좋아요'),
        ('팁·강좌·사용기 페이지 너무 좋아요. 사용기 많이 올라왔으면!', '팁·강좌 페이지 너무 좋아요. 강좌 많이 올라왔으면!'),
        ('/write (사용기 게시판 글쓰기)', '/write (스마트 가전 게시판 사용기 글쓰기)'),
        ('(전체 / 팁과강좌 / 사용기 …)', '(전체 / 팁 / 강좌 …)'),
        ('팁과강좌 글의 코드 블록', '팁·강좌 글의 코드 블록')
    ) AS t(old_text, new_text) LOOP
        UPDATE posts SET content = replace(content, m.old_text, m.new_text), content_text = replace(content_text, m.old_text, m.new_text)
         WHERE content LIKE '%' || m.old_text || '%' OR content_text LIKE '%' || m.old_text || '%';
        GET DIAGNOSTICS v_n = ROW_COUNT;
        UPDATE comments SET content = replace(content, m.old_text, m.new_text) WHERE content LIKE '%' || m.old_text || '%';
        GET DIAGNOSTICS v_total = ROW_COUNT;
        IF v_n + v_total = 0 THEN
            RAISE EXCEPTION '문구 「%」가 든 글·댓글이 없다', m.old_text;
        END IF;
    END LOOP;
    SELECT (SELECT count(*) FROM posts WHERE content LIKE '%팁·강좌·사용기%' OR content LIKE '%팁과강좌%' OR content LIKE '%사용기 게시판%')
         + (SELECT count(*) FROM comments WHERE content LIKE '%팁·강좌·사용기%' OR content LIKE '%팁과강좌%') INTO v_n;
    IF v_n > 0 THEN
        RAISE EXCEPTION '옛 이름이 남은 글·댓글 % 개', v_n;
    END IF;

    -- 6) 빌드 DB 정리 — 팩 밖 집계 줄 · 남은 참조 확인 · 사용기 게시판 지우기
    DELETE FROM board_activity_daily WHERE board_id = v_review;
    DELETE FROM post_tag_daily WHERE board_id = v_review;
    FOR m IN SELECT c.table_name, c.column_name, c.data_type
               FROM information_schema.columns c
               JOIN information_schema.tables t ON t.table_schema = c.table_schema AND t.table_name = c.table_name AND t.table_type = 'BASE TABLE'
              WHERE c.table_schema = 'public' AND c.table_name NOT IN ('boards', 'board_prefixes')
                AND (c.column_name ~ '(^|_)board_id$' OR c.column_name ~ 'board_ids$') AND c.data_type IN ('bigint', 'ARRAY') LOOP
        IF m.data_type = 'bigint' THEN
            EXECUTE format('SELECT count(*) FROM %I WHERE %I = $1', m.table_name, m.column_name) INTO v_n USING v_review;
        ELSE
            EXECUTE format('SELECT count(*) FROM %I WHERE $1 = ANY (%I)', m.table_name, m.column_name) INTO v_n USING v_review;
        END IF;
        IF v_n > 0 THEN
            v_bad := concat_ws(', ', v_bad, format('%s.%s(%s)', m.table_name, m.column_name, v_n));
        END IF;
    END LOOP;
    IF v_bad IS NOT NULL THEN
        RAISE EXCEPTION '사용기 게시판을 아직 가리키는 칸: %', v_bad;
    END IF;
    DELETE FROM board_prefixes WHERE board_id = v_review;
    DELETE FROM boards WHERE id = v_review;
    RAISE NOTICE '빌드 DB 의 사용기 게시판·말머리를 지움(남은 참조 없음)';
END $$;

-- 1) 끝 — 태그 집계 날 표시: 옮긴 사용기 글(구입 경로가 있는 글 · 새벽러너 글)의 작성일(한국 날짜) · 새 게시판
INSERT INTO post_tag_dirty_days (day, board_id, created_at)
SELECT DISTINCT (p.created_at AT TIME ZONE 'Asia/Seoul')::date, p.board_id, :'demo_now'::timestamptz
  FROM posts p
 WHERE p.group_id IS NULL AND (p.purchase_source IS NOT NULL OR p.title = '스마트워치 세 개째, 결국 남은 기능은 하나')
   AND EXISTS (SELECT 1 FROM post_tags t WHERE t.post_id = p.id);
