-- 데모 팩 패치 0009 — 칭호 「리뷰어」 조건을 사용기 게시판 없이(사용자 결정 2026-12-02 — 운영은 관리자 API, 이미 설치된 DB 는 shared V290)
-- (docs/features/trial-group-contract.md 「체험단 기본 후기 게시판」)
--
-- 변수: :'demo_now' · :demo_id_base — 이 패치는 새 행을 만들지 않는다.
-- 팩에는 titles 표가 담겨 있어 복원이 마이그레이션(V290)이 고친 값을 옛 값(연결 게시판 slug review · 글 조건 boardSlug review · 구매 인증 1편)으로 덮어쓴다 — 팩의 행을 같은 값으로 고친다.
-- 심사 = 운영자만, 연결 게시판 없음, 조건 = [정식(REGULAR) 이상, 글 3편(게시판 무관)]. 단계(TRIAL_KEPT 3/10/30)·나머지 그대로.
-- 이미 받은 리뷰어 칭호·신청(패치 0002)은 그대로 둔다(그때 조건을 채운 기록).

DO $$
DECLARE
    v_n integer;
BEGIN
    UPDATE titles
       SET reviewer = 'OPERATOR', board_id = NULL, board_slug = NULL,
           conditions = '[{"type":"GRADE_AT_LEAST","gradeKey":"REGULAR"},{"type":"POSTS","value":3}]'::jsonb
     WHERE title_key = 'reviewer';
    GET DIAGNOSTICS v_n = ROW_COUNT;
    IF v_n <> 1 THEN
        RAISE EXCEPTION '리뷰어 칭호(title_key reviewer) % 개 — 1개여야 한다', v_n;
    END IF;
END $$;
