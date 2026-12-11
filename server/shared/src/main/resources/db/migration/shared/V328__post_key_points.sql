-- 뉴스 글 핵심 포인트(2026-12-12 — ai-news-reporter-contract 「핵심 포인트」): AI 기자가 뉴스 글을 만들 때 같은 AI 호출에서 한 문장짜리 핵심 사실 3개를 함께 받아
-- 글에 붙인다. 글 보기는 제목 아래·본문 위 「KEY POINTS / 핵심 포인트」 상자로 그린다(값이 없으면 상자를 숨긴다).
--
-- 1) posts.key_points: 문자열 JSON 배열 ["…했다.","…이다.","…밝혔다."] — NULL = 없음(사람이 쓴 글 · 다른 AI 글 · 이 칸 전에 올라간 뉴스 글).
--    규칙(서버 PostKeyPoints): 정확히 3개 · 한 줄 80자 이하. posts 는 파티션 표 — 부모에 더하면 모든 파티션에 생긴다(상수 기본값 없는 NULL 칸이라 표를 다시 쓰지 않는다).
ALTER TABLE posts ADD COLUMN key_points jsonb;

-- 2) ai_member_drafts.key_points: AI 기자 뉴스 글 생성 줄의 핵심 포인트(같은 모양) — 검수 대기함 승인·바로 게시 때 글의 key_points 로 싣는다.
ALTER TABLE ai_member_drafts ADD COLUMN key_points jsonb;

COMMENT ON COLUMN posts.key_points IS '뉴스 글 핵심 포인트 ["문장",…] 3개, NULL = 없음 — V328';
COMMENT ON COLUMN ai_member_drafts.key_points IS 'AI 뉴스 글 핵심 포인트 ["문장",…] 3개, NULL = 없음 — V328';
