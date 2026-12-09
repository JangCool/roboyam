-- 게시판 목록 모양에 「뉴스형(NEWS)」을 더한다(news-board-contract, 사용자 2026-12-09).
-- 뉴스형 = 글마다 [말머리 · 출처 · 시각] → 제목 → 한 줄 요약(본문 첫 문장) → [원문 보기 · 링크 복사 …… 태그 · 댓글] 카드. 허용 값의 원천은 서버 BoardFields.LAYOUTS.
ALTER TABLE boards DROP CONSTRAINT ck_boards_layout;
ALTER TABLE boards ADD CONSTRAINT ck_boards_layout CHECK (layout IN ('LIST', 'CARD', 'GALLERY', 'NEWS'));

-- 뉴스 게시판(slug news)이 아직 기본 목록형이면 뉴스형으로 — 운영자가 이미 카드형·갤러리형으로 바꿨으면 그대로 둔다
UPDATE boards SET layout = 'NEWS' WHERE slug = 'news' AND layout = 'LIST';
