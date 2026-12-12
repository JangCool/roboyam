-- 주식 채팅 강퇴 · 영구 차단(stock-page-contract 「채팅 강퇴·차단」, 사용자 2026-12-13).
-- 강퇴(KICK) = 10분 · 1시간 · 24시간 쓰기 금지(끝 시각이 지나면 저절로 풀림) · 영구 차단(BAN) = 끝 시각 없음. 막힌 사람은 읽기는 그대로, 쓰기(메시지 · 이미지)만 막힌다.
-- 대상은 회원(user_id) 또는 손님 IP(ip_hash — stock_chat_messages.ip_hash 와 같은 BlindIndex HMAC, 용도 stock.chat.ip) 중 하나. 손님 코드(쿠키)는 기준이 아니다.
-- 한 대상에 유효한 줄은 하나만 둔다 — 이미 막혀 있으면 새 줄 대신 더 긴 쪽으로 고친다(api 가 대상 잠금 아래에서). 해제(관리자)는 lifted_at · lifted_by 를 채운다.
-- 보내기 때마다 「지금 유효한 제한」을 찾으므로 풀지 않은 줄만 담는 부분 색인을 둔다(api 서버 여러 대 — 서버 메모리가 아니라 DB 로 판단).
CREATE TABLE stock_chat_restrictions (
    id          bigint       PRIMARY KEY,
    user_id     bigint       NULL,
    ip_hash     varchar(64)  NULL,
    -- 관리자 목록 표시용(손님 — 근거 메시지의 손님 코드 · 가린 IP 앞자리)
    guest_code  varchar(4)   NULL,
    guest_ip    varchar(24)  NULL,
    kind        varchar(8)   NOT NULL CHECK (kind IN ('KICK', 'BAN')),
    ends_at     timestamptz  NULL,
    -- 누른 회원(운영진 · 주식 게시판 스텝) — 공개 사이트에서 막는다
    created_by  bigint       NOT NULL,
    created_at  timestamptz  NOT NULL,
    updated_at  timestamptz  NOT NULL,
    -- 근거 메시지(30일 뒤 메시지가 정리돼도 남는다 — FK 없음)
    message_id  bigint       NULL,
    lifted_at   timestamptz  NULL,
    -- 해제한 운영자(관리자 서버)
    lifted_by   bigint       NULL,
    CHECK ((user_id IS NULL) <> (ip_hash IS NULL)),
    CHECK ((kind = 'BAN') = (ends_at IS NULL)),
    CHECK ((lifted_at IS NULL) = (lifted_by IS NULL))
);
CREATE INDEX ix_stock_chat_restrictions_user ON stock_chat_restrictions (user_id, ends_at) WHERE lifted_at IS NULL AND user_id IS NOT NULL;
CREATE INDEX ix_stock_chat_restrictions_ip ON stock_chat_restrictions (ip_hash, ends_at) WHERE lifted_at IS NULL AND ip_hash IS NOT NULL;
-- 관리자 「유효한 강퇴 · 차단」 목록(새것부터)
CREATE INDEX ix_stock_chat_restrictions_open ON stock_chat_restrictions (created_at, id) WHERE lifted_at IS NULL;
