-- 뉴스형 목록 카드의 「링크 복사」 단추를 게시판마다 보이기/숨기기(news-board-contract, 사용자 2026-12-11 「옵션으로 보일지 말지 지정」).
-- 기본 끔 — 지금 뉴스형 게시판도 숨김으로 시작한다(관리자 게시판 설정 「기본 정보 → 목록 모양」 아래 토글로 켠다).
ALTER TABLE boards ADD COLUMN news_copy_link boolean NOT NULL DEFAULT false;
COMMENT ON COLUMN boards.news_copy_link IS '뉴스형 목록 카드에 링크 복사 단추 보이기(V323) — 기본 끔';
