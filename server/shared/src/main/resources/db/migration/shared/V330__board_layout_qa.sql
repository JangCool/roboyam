-- 게시판 목록 모양에 「질문·답변형(QA)」을 더한다(ai-robot-lab-contract, 사용자 2026-12-12 「뉴스 유형처럼 질문·답변 유형을 따로」).
-- 질문·답변형 = 줄마다 [미해결/해결됨 칩] 제목 → 말머리 · 작성자 …… 답 n · 시각. 이 모양이면 질문·답변 쓰기(qa_enabled)가 켜진다. 허용 값의 원천은 서버 BoardFields.LAYOUTS.
ALTER TABLE boards DROP CONSTRAINT ck_boards_layout;
ALTER TABLE boards ADD CONSTRAINT ck_boards_layout CHECK (layout IN ('LIST', 'CARD', 'GALLERY', 'NEWS', 'QA'));

-- 이미 질문·답변을 켠 일반 게시판(V329 의 verify)은 질문·답변형으로 — 보기 전환은 끈다(고정 모양)
UPDATE boards SET layout = 'QA', view_toggle = false WHERE qa_enabled AND kind = 'GENERAL';
