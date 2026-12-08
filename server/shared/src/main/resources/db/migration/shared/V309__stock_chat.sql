-- 주식 페이지 실시간 채팅(stock-page-contract 「3차 실시간 채팅 서버」, 사용자 2026-12-08) — /stock 의 공용 채팅 한 방(방 나누기 없음).
-- 회원·비회원 모두 쓴다(비회원 쓰기는 운영자가 끌 수 있다). 이미지는 회원만. 실시간은 api 서버의 SSE + PostgreSQL LISTEN/NOTIFY(채널 stock_chat,
-- 페이로드는 「종류:ID」뿐 — 받은 서버가 표를 읽어 자기 연결에 보낸다). 보관: 메시지 30일 · 메시지에 안 붙은 이미지 1일(관리자 배치 stock-daily 의 chat-cleanup 단계 —
-- 저장소 파일도 함께 지워야 해서 Java 단계다).

-- 운영자 설정 칸(관리자 「주식 페이지 관리 › 설정」) — 비회원 쓰기 · 이미지 한도(회원당 n분에 m번, DB 로 센다) · 홍보 낱말(줄바꿈 목록, 들어 있으면 400 CHAT_BLOCKED_WORD)
ALTER TABLE stock_settings
    ADD COLUMN chat_guest_write_enabled  boolean       NOT NULL DEFAULT true,
    ADD COLUMN chat_image_limit_enabled  boolean       NOT NULL DEFAULT true,
    ADD COLUMN chat_image_window_minutes smallint      NOT NULL DEFAULT 5 CHECK (chat_image_window_minutes BETWEEN 1 AND 1440),
    ADD COLUMN chat_image_count          smallint      NOT NULL DEFAULT 2 CHECK (chat_image_count BETWEEN 1 AND 100),
    ADD COLUMN chat_blocked_words        varchar(2000) NOT NULL DEFAULT '리딩방';

-- 채팅 메시지 — 작성자는 회원(author_id) 또는 비회원(guest_id · guest_code) 중 하나. 내용은 서버가 허용 목록(굵게 · 팔레트 글자색)으로 다시 정화한 HTML 과 태그를 뗀 글자.
-- 운영자가 가리면 내용 · 이미지를 비우고 hidden 을 켠다(되돌리기 없음). ip_hash = BlindIndex(용도 stock.chat.ip) HMAC — 원본 IP 는 두지 않는다(키가 없으면 NULL).
-- author_id 는 FK 를 두지 않는다(30일 보관 — 회원 정리 흐름과 묶이지 않게, 표시 때 profiles 를 왼쪽 조인한다).
CREATE TABLE stock_chat_messages (
    id            bigint       PRIMARY KEY,
    author_id     bigint       NULL,
    guest_id      varchar(12)  NULL CHECK (guest_id ~ '^[A-Za-z0-9]{12}$'),
    guest_code    varchar(4)   NULL,
    stock_key     varchar(40)  NULL,
    html          text         NOT NULL DEFAULT '',
    text          text         NOT NULL DEFAULT '',
    image_id      bigint       NULL,
    hidden        boolean      NOT NULL DEFAULT false,
    hidden_reason varchar(200) NULL,
    hidden_by     bigint       NULL,
    hidden_at     timestamptz  NULL,
    ip_hash       varchar(64)  NULL,
    created_at    timestamptz  NOT NULL,
    CHECK ((author_id IS NULL) <> (guest_id IS NULL)),
    CHECK ((guest_id IS NULL) = (guest_code IS NULL))
);
-- 최근 목록 · before/after 이어 받기 · 30일 정리
CREATE INDEX ix_stock_chat_messages_created ON stock_chat_messages (created_at, id);
-- 보내기 간격(DB 의 마지막 시각 — 서버 여러 대)
CREATE INDEX ix_stock_chat_messages_author ON stock_chat_messages (author_id, created_at) WHERE author_id IS NOT NULL;
CREATE INDEX ix_stock_chat_messages_guest ON stock_chat_messages (guest_id, created_at) WHERE guest_id IS NOT NULL;
CREATE INDEX ix_stock_chat_messages_guest_ip ON stock_chat_messages (ip_hash, created_at) WHERE author_id IS NULL AND ip_hash IS NOT NULL;
-- 최근 24시간 태그된 종목
CREATE INDEX ix_stock_chat_messages_stock ON stock_chat_messages (created_at, stock_key) WHERE stock_key IS NOT NULL;
-- after 조회의 「그사이 가려진 ID」
CREATE INDEX ix_stock_chat_messages_hidden ON stock_chat_messages (hidden_at) WHERE hidden;

-- 채팅 이미지 올리기(회원만) — 올린 뒤 보내기에서 message_id 가 붙는다. 한도(n분에 m번)는 이 표의 올린 시각으로 센다.
-- 안 붙은 채 하루가 지나거나 붙은 메시지가 정리되면 파일과 함께 지운다. 운영자가 메시지를 가리면 바로 지운다.
CREATE TABLE stock_chat_images (
    id           bigint       PRIMARY KEY,
    user_id      bigint       NOT NULL,
    storage_key  varchar(200) NOT NULL,
    content_type varchar(30)  NOT NULL,
    bytes        int          NOT NULL CHECK (bytes > 0),
    width        int          NOT NULL CHECK (width > 0),
    height       int          NOT NULL CHECK (height > 0),
    message_id   bigint       NULL,
    created_at   timestamptz  NOT NULL
);
CREATE INDEX ix_stock_chat_images_user ON stock_chat_images (user_id, created_at);
CREATE INDEX ix_stock_chat_images_orphan ON stock_chat_images (created_at) WHERE message_id IS NULL;
CREATE INDEX ix_stock_chat_images_message ON stock_chat_images (message_id) WHERE message_id IS NOT NULL;

-- 접속 수 — api 서버(프로세스)마다 한 줄, 자기 SSE 연결 수를 15초마다 덮어쓴다. 접속 수 = 최근 60초 안에 적힌 줄의 합. 오래된 줄은 chat-cleanup 단계가 지운다.
CREATE TABLE stock_chat_presence (
    instance_id varchar(64) PRIMARY KEY,
    connections int         NOT NULL CHECK (connections >= 0),
    updated_at  timestamptz NOT NULL
);
