-- 주식 채팅 메시지 삭제(stock-page-contract 「채팅 메시지 삭제」, 사용자 2026-12-13).
-- 삭제는 기존 가리기(hidden — 내용 · 이미지 · 인용을 비운다, 되돌리기 없음)를 그대로 쓰고, 누가 지웠는지를 따로 적는다 —
-- 화면이 「삭제된 메시지」(본인)와 「운영자가 가린 메시지」(운영진)를 가른다.
--   hidden_kind    ADMIN  = 관리자 서버의 가리기(hidden_by = 운영자 ID, operators)
--                  AUTHOR = 쓴 사람이 지움(회원 · 손님 — 보낸 지 1시간 안)
--                  STAFF  = 공개 사이트의 운영진(힘이 살아 있는 운영자 회원 계정)이 남의 메시지를 지움
--   hidden_by_user 공개 사이트에서 지운 회원 ID(AUTHOR 회원 · STAFF) — 손님 본인 삭제 · ADMIN 은 NULL.
--                  hidden_by 는 운영자 ID 전용이라(관리자 목록이 operators 에서 이름을 찾는다) 회원 ID 를 넣지 않는다.
-- 예전에 가린 줄은 모두 관리자 가리기였다(ADMIN 으로 채운다).
ALTER TABLE stock_chat_messages
    ADD COLUMN hidden_kind    varchar(10) NULL,
    ADD COLUMN hidden_by_user bigint      NULL;

UPDATE stock_chat_messages SET hidden_kind = 'ADMIN' WHERE hidden AND hidden_kind IS NULL;

ALTER TABLE stock_chat_messages
    ADD CONSTRAINT ck_stock_chat_messages_hidden_kind CHECK (hidden_kind IS NULL OR hidden_kind IN ('ADMIN', 'AUTHOR', 'STAFF'));
