-- 주식 채팅 「채팅에 인용」(사용자 2026-12-09 — 야선지지 뉴스의 「채팅에 인용」처럼): 메시지에 글 · 공시 하나를 카드로 붙인다.
-- 보낼 때 서버가 대상을 확인하고(공개 글 · 모은 공시) 그때의 제목 · 출처 · 주소를 적어 둔다 — 읽을 때마다 글을 다시 읽지 않는다(SSE 스레드도 그대로).
-- quote_kind: POST(글 — quote_ref = 글 ID, quote_url = /posts/{id}) · DISCLOSURE(공시 — quote_ref = 접수번호, quote_url = DART 원문)
--   · EVENT(경제 일정) · MARKET(시세·지수 — 보낼 때의 값) · FEARGREED(공포·탐욕) · VOTE(오늘의 투표) — quote_url = /stock
-- quote_tone: 카드 왼쪽 줄 · 출처 글자 색 — 대상의 뱃지 색을 따른다(사용자 2026-12-09 「뱃지 색상에 따라 다르게」).
--   RED(속보 · 중요 일정 · 오름 · 탐욕) · AMBER(말머리 글) · BLUE(내림 · 공포) · GRAY(공시 · 휴장 · 보합 · 중립) · NULL(기본 — 사이트 주 색)
-- 운영자가 메시지를 가리면 인용도 함께 비운다.
ALTER TABLE stock_chat_messages
    ADD COLUMN quote_kind   varchar(16)  NULL CHECK (quote_kind IN ('POST', 'DISCLOSURE', 'EVENT', 'MARKET', 'FEARGREED', 'VOTE')),
    ADD COLUMN quote_ref    varchar(40)  NULL,
    ADD COLUMN quote_title  varchar(300) NULL,
    ADD COLUMN quote_source varchar(100) NULL,
    ADD COLUMN quote_url    varchar(500) NULL,
    ADD COLUMN quote_tone   varchar(8)   NULL CHECK (quote_tone IN ('RED', 'AMBER', 'BLUE', 'GRAY')),
    ADD CONSTRAINT stock_chat_messages_quote_ck CHECK ((quote_kind IS NULL) = (quote_ref IS NULL) AND (quote_kind IS NULL) = (quote_title IS NULL) AND (quote_kind IS NULL) = (quote_url IS NULL));
