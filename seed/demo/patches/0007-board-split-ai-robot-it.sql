-- 데모 팩 패치 0007 — 기술 게시판 넷으로 나누기(AI · 로봇 · IT·하드웨어 · 스마트 가전) 맞추기
-- (docs/features/board-lineup-contract.md 2-1절, 사용자 결정 2026-11-30)
--
-- 변수: :'demo_now' · :demo_id_base — 이 패치는 새 행 ID 를 만들지 않는다.
-- 게시판·말머리는 구조(설치 프리셋 irobit.structure.json — 2026-11-30 운영 구조로 다시 내보냄)라 팩에 담기지 않고, 글은 그 ID 를 가리킨다.
-- 프리셋에서 AI 게시판의 「IT기기·하드웨어」 말머리가 빠지고 로봇(robot)·IT·하드웨어(it) 게시판이 생겼다 — ID 를 적지 않고 slug·말머리 이름으로 찾는다.
-- 원고(seed/demo/content/ai.json · it.json, seed/demo/ai-members.json)도 같은 내용으로 고쳤다.
--
-- 고치는 것
--  1) AI 게시판 글 옮기기(제목으로 찾음, 글의 updated_at 은 그대로 — 처음부터 그 게시판이었던 것으로):
--     · 「IT기기·하드웨어」 글 셋 → IT·하드웨어: 그래픽카드 가격 → PC 부품·조립 · NPU 노트북 → 노트북·PC · 스마트안경 → 태블릿·웨어러블
--     · 같은 말머리의 「맥미니로 로컬 LLM」 글은 AI 에 남기고 말머리만 생성형AI·LLM(쓰는 법·모델 이야기 — 계약의 경계)
--     · AI 회원의 말머리 없는 로봇 글 셋 → 로봇: 로봇청소기 범퍼(3D 프린터) → 로봇 제작·DIY · 산업용 로봇 감속기 → 산업·물류 로봇 · 로봇이 넘어지는 영상 → 휴머노이드
--     댓글의 board_id 도 같이 옮긴다.
--  2) AI 회원 쓰는 게시판(ai_member_profiles.board_ids): 주말목수·로봇덕후아재·대학원생K 의 ai → robot, 코딩하는햄찌에 it 더함,
--     살림고수의 ai → appliance(가전 사용기 페르소나). 구조 설치용 irobit.ai-members.json 과 같다.
--  3) 글·댓글·팝업 문구의 옛 게시판 이름 「AI·로봇·테크」(이용 안내 공지·그 공지 댓글·버그 신고 글·환영 팝업) — 원고와 같은 글자로 바꾼다.
--     글의 updated_at 은 그대로.

DO $$
DECLARE
    v_ai bigint; v_robot bigint; v_it bigint; v_app bigint;
    v_n integer;
    v_total integer := 0;
    m record;
BEGIN
    SELECT id INTO v_ai FROM boards WHERE slug = 'ai';
    SELECT id INTO v_robot FROM boards WHERE slug = 'robot';
    SELECT id INTO v_it FROM boards WHERE slug = 'it';
    SELECT id INTO v_app FROM boards WHERE slug = 'appliance';
    IF v_ai IS NULL OR v_robot IS NULL OR v_it IS NULL OR v_app IS NULL THEN
        RAISE EXCEPTION '게시판 ai·robot·it·appliance 중 없는 것이 있다 — 2026-11-30 프리셋이 든 api jar 로 빌드 서버를 띄울 것';
    END IF;

    -- 1) 글 옮기기 — (제목, 갈 게시판, 말머리 이름)
    FOR m IN SELECT * FROM (VALUES
        ('아니 그래픽카드 가격 이거 실화냐', v_it, 'PC 부품·조립'),
        ('NPU 들어간 노트북 실사용해보니', v_it, '노트북·PC'),
        ('스마트안경 써보신 분?', v_it, '태블릿·웨어러블'),
        ('맥미니로 로컬 LLM 돌린 지 한 달 후기', v_ai, '생성형AI·LLM'),
        ('로봇청소기 범퍼, 3D 프린터로 직접 뽑아 봤어요', v_robot, '로봇 제작·DIY'),
        ('산업용 로봇 감속기, 현장에서 느낀 차이(제 경험 기준)', v_robot, '산업·물류 로봇'),
        ('로봇이 넘어지는 영상을 보며 드는 생각', v_robot, '휴머노이드')
    ) AS t(title, board_id, prefix_name) LOOP
        DECLARE v_prefix bigint;
        BEGIN
            SELECT id INTO v_prefix FROM board_prefixes WHERE board_id = m.board_id AND name = m.prefix_name AND common_key IS NULL;
            IF v_prefix IS NULL THEN
                RAISE EXCEPTION '말머리 「%」가 게시판 %에 없다', m.prefix_name, m.board_id;
            END IF;
            UPDATE comments c SET board_id = m.board_id
              FROM posts p WHERE c.post_id = p.id AND p.board_id = v_ai AND p.title = m.title AND c.board_id IS DISTINCT FROM m.board_id;
            UPDATE posts SET board_id = m.board_id, prefix_id = v_prefix WHERE board_id = v_ai AND title = m.title;
            GET DIAGNOSTICS v_n = ROW_COUNT;
            IF v_n <> 1 THEN
                RAISE EXCEPTION '글 「%」 % 개 — 1개여야 한다', m.title, v_n;
            END IF;
            v_total := v_total + v_n;
        END;
    END LOOP;
    RAISE NOTICE '글 % 개 옮김·말머리 바꿈', v_total;

    -- 세 게시판 글이 구조에 없는 말머리를 가리키면 멈춘다(구조와 팩이 어긋남 — 다른 게시판은 이 패치가 다루지 않는다)
    SELECT count(*) INTO v_n FROM posts p WHERE p.board_id IN (v_ai, v_robot, v_it) AND p.prefix_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM board_prefixes x WHERE x.id = p.prefix_id AND x.board_id = p.board_id);
    IF v_n > 0 THEN
        RAISE EXCEPTION '구조에 없는 말머리를 가리키는 글 % 개', v_n;
    END IF;

    -- 2) AI 회원 쓰는 게시판
    UPDATE ai_member_profiles a SET board_ids = array_replace(a.board_ids, v_ai, v_robot)
      FROM profiles p WHERE p.user_id = a.user_id AND p.nickname IN ('주말목수', '로봇덕후아재', '대학원생K') AND v_ai = ANY (a.board_ids);
    UPDATE ai_member_profiles a SET board_ids = array_replace(a.board_ids, v_ai, v_app)
      FROM profiles p WHERE p.user_id = a.user_id AND p.nickname = '살림고수' AND v_ai = ANY (a.board_ids);
    UPDATE ai_member_profiles a SET board_ids = array_append(a.board_ids, v_it)
      FROM profiles p WHERE p.user_id = a.user_id AND p.nickname = '코딩하는햄찌' AND NOT (v_it = ANY (a.board_ids));

    -- 3) 옛 게시판 이름 문구
    FOR m IN SELECT * FROM (VALUES
        ('2. AI·로봇·테크 게시판 목록으로 간다', '2. AI 게시판 목록으로 간다'),
        ('아이로빗은 AI·로봇·테크 이야기를 중심으로', '아이로빗은 AI·로봇·IT 이야기를 중심으로'),
        ('「핫 로토픽」에는 AI·로봇·테크, ', '「핫 로토픽」에는 AI, 로봇, 스마트 가전, '),
        ('로봇 이야기는 AI·로봇·테크 게시판에', '로봇 이야기는 로봇 게시판에'),
        ('AI·로봇·테크부터 게임', 'AI·로봇·IT부터 게임')
    ) AS t(old_text, new_text) LOOP
        UPDATE posts SET content = replace(content, m.old_text, m.new_text), content_text = replace(content_text, m.old_text, m.new_text)
         WHERE content LIKE '%' || m.old_text || '%' OR content_text LIKE '%' || m.old_text || '%';
        UPDATE comments SET content = replace(content, m.old_text, m.new_text) WHERE content LIKE '%' || m.old_text || '%';
        UPDATE site_popups SET body = replace(body, m.old_text, m.new_text) WHERE body LIKE '%' || m.old_text || '%';
    END LOOP;
    SELECT (SELECT count(*) FROM posts WHERE content LIKE '%AI·로봇·테크%' OR content_text LIKE '%AI·로봇·테크%')
         + (SELECT count(*) FROM comments WHERE content LIKE '%AI·로봇·테크%')
         + (SELECT count(*) FROM site_popups WHERE body LIKE '%AI·로봇·테크%') INTO v_n;
    IF v_n > 0 THEN
        RAISE EXCEPTION '옛 게시판 이름이 남은 글·댓글·팝업 % 개', v_n;
    END IF;
END $$;
