-- 주식 채팅 접속 수를 「열린 연결(탭) 수」에서 「실제 사람 수」로(사용자 2026-12-12 「새로고침 할 때마다 늘어난다 — 실제 참여자를 세야지」).
-- 예전(V309): api 서버마다 한 줄 · 자기 SSE 연결 수의 합 — 새로고침하면 끊긴 옛 연결이 하트비트(25초)에 걸릴 때까지 남아 같은 사람이 두 번 세졌다.
-- 이제: 사람마다 한 줄(viewer_key = 회원 「m:회원ID」 · 비회원 「g:브라우저ID」 · 둘 다 없으면 「c:연결ID」). api 서버가 자기 연결의 사람들을 15초마다 덮어쓰고
-- (자기 줄 중 이제 없는 사람은 지운다), 접속 수 = 최근 60초 안에 적힌 줄 수. 한 사람이 탭 여러 개·서버 여러 대에 붙어도 한 줄이다.
-- 줄은 잠깐 쓰는 값이라 옮기지 않는다(다음 15초에 다시 채워진다).
DROP TABLE stock_chat_presence;

CREATE TABLE stock_chat_presence (
    viewer_key  varchar(40) PRIMARY KEY,
    instance_id varchar(64) NOT NULL,
    seen_at     timestamptz NOT NULL
);

CREATE INDEX ix_stock_chat_presence_seen ON stock_chat_presence (seen_at);
CREATE INDEX ix_stock_chat_presence_instance ON stock_chat_presence (instance_id);
