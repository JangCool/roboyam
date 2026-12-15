-- 불장연구소 채팅 스티커(docs/features/stock-chat-sticker-contract.md, 사용자 2026-12-15 「확정, 개발해」).
-- 회원이 상품(스티커)을 골라 보내면 채팅 메시지 한 줄이 된다 — 기록 · 이전/이후 조회 · SSE · 가리기/삭제 · 인용이 보통 메시지와 같은 길을 탄다.
-- 지금은 무료(가격 0) — 가격 칸은 유료 전환 때 화면 · 표를 다시 만들지 않게 처음부터 둔다. 포인트 차감은 없다(결제 기능 때 같은 보내기 거래 안에 넣는다).

-- 1) 설정 칸(관리자 「주식 페이지 › 채팅 스티커」) — 회원마다 보내기 간격(초) · 위 띠에 머무는 시간(초)
ALTER TABLE stock_settings
    ADD COLUMN sticker_send_interval_sec smallint NOT NULL DEFAULT 30 CHECK (sticker_send_interval_sec BETWEEN 10 AND 600),
    ADD COLUMN sticker_pin_sec           smallint NOT NULL DEFAULT 300 CHECK (sticker_pin_sec BETWEEN 30 AND 3600);

-- 2) 상품 — image_path 는 화면 정적 경로(「/」로 시작 — 처음 상품의 불장콘 · 동전 그림) 또는 관리자가 올린 그림의 저장소 키(chat-sticker/{버전}/sticker.{확장자} —
--    주소는 읽을 때 저장소가 만든다). 보낸 적 있는 상품은 지우지 않고 끈다(관리자 서비스).
CREATE TABLE stock_chat_stickers (
    id           bigint       PRIMARY KEY,
    name         varchar(12)  NOT NULL CHECK (char_length(btrim(name)) BETWEEN 1 AND 12),
    image_path   varchar(300) NOT NULL,
    price_points integer      NOT NULL DEFAULT 0 CHECK (price_points >= 0),
    enabled      boolean      NOT NULL DEFAULT true,
    sort_order   integer      NOT NULL,
    created_at   timestamptz  NOT NULL,
    updated_at   timestamptz  NOT NULL,
    updated_by   bigint       NULL
);
CREATE INDEX ix_stock_chat_stickers_order ON stock_chat_stickers (sort_order, id);

-- 3) 스티커 메시지 칸 — 보낸 때의 상품 이름 · 그림 · 가격 × 수량 스냅숏(상품을 나중에 바꿔도 지난 메시지는 그대로). 스티커 메시지인가 = sticker_name 이 있다.
--    sticker_id 는 상품이 지워지면 비운다(보낸 적 있으면 지우지 않으니 경쟁 상황 대비). sticker_message = 함께 보낸 한 마디(30자, 가리면 비운다).
--    html · text 는 「🎁 상품명 x3 한 마디」 — 스티커를 모르는 화면(홈 가젯)에도 한 줄로 보인다.
ALTER TABLE stock_chat_messages
    ADD COLUMN sticker_id           bigint       NULL REFERENCES stock_chat_stickers (id) ON DELETE SET NULL,
    ADD COLUMN sticker_name         varchar(12)  NULL,
    ADD COLUMN sticker_image        varchar(300) NULL,
    ADD COLUMN sticker_qty          smallint     NULL CHECK (sticker_qty IN (1, 3, 5, 10)),
    ADD COLUMN sticker_points       integer      NULL CHECK (sticker_points >= 0),
    ADD COLUMN sticker_message      varchar(30)  NULL,
    ADD COLUMN sticker_pinned_until timestamptz  NULL,
    ADD CONSTRAINT ck_stock_chat_messages_sticker CHECK (
        (sticker_name IS NULL) = (sticker_image IS NULL)
        AND (sticker_name IS NULL) = (sticker_qty IS NULL)
        AND (sticker_name IS NULL) = (sticker_points IS NULL)
        AND (sticker_name IS NULL) = (sticker_pinned_until IS NULL)
        AND (sticker_name IS NULL OR author_id IS NOT NULL));
-- 보내기 간격(그 회원의 마지막 스티커 시각 — 서버 여러 대)
CREATE INDEX ix_stock_chat_messages_sticker_author ON stock_chat_messages (author_id, created_at) WHERE sticker_name IS NOT NULL;
-- 위 띠(지금 머무는 것) · 순위(기간 안 합계)
CREATE INDEX ix_stock_chat_messages_sticker_created ON stock_chat_messages (created_at) WHERE sticker_name IS NOT NULL AND NOT hidden;
-- 관리자 「보낸 수」 · 상품 지우기 판단
CREATE INDEX ix_stock_chat_messages_sticker_id ON stock_chat_messages (sticker_id) WHERE sticker_id IS NOT NULL;

-- 4) 파일 용도 CHAT_STICKER — 관리자가 올린 스티커 그림(GIF · PNG · WEBP · SVG 1MB, 저장소 키 chat-sticker/{버전}/sticker.{확장자}).
--    올리면 PENDING, 상품 저장에 쓰이면 IN_USE. 쓰지 않고 둔 파일은 「올리다 만 파일 정리」(file-orphan-cleanup)가 지운다.
-- ⚠ 합칠 때 합집합 확인 — 다른 세션도 이 CHECK 를 다시 만들 수 있다(나중에 적용되는 쪽이 모든 용도를 담아야 한다). 직전 정의는 V287.
ALTER TABLE files DROP CONSTRAINT ck_files_purpose;
ALTER TABLE files ADD CONSTRAINT ck_files_purpose CHECK (purpose IN ('SITE_LOGO', 'POST_IMAGE', 'HIGHLIGHT_IMAGE', 'BIZ_AD_IMAGE', 'GROUP_IMAGE', 'SITE_POPUP_IMAGE', 'GADGET_ICON',
                                                                     'POST_THUMBNAIL', 'GADGET_IMAGE', 'CHAT_STICKER'));

-- 5) 처음 상품(계약 「처음 상품」) — 모두 0포인트 · 켬. 그림은 불장콘(user-web · admin-web public/emoticons/bulljang) 재사용 + 동전(public/stickers/point-coin.svg).
-- ID 는 앱 Snowflake 와 같은 모양(2026-01-01 기준 ms << 22 | 서버 번호 1023(마이그레이션 몫) << 12 | 순번).
DO $v354$
DECLARE
    v_ms   bigint := greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000);
    v_base bigint;
    v_now  timestamptz := now();
BEGIN
    v_base := (v_ms << 22) | (1023::bigint << 12);
    IF EXISTS (SELECT 1 FROM stock_chat_stickers) THEN
        RETURN;
    END IF;
    INSERT INTO stock_chat_stickers (id, name, image_path, price_points, enabled, sort_order, created_at, updated_at)
    SELECT v_base + s.no, s.name, s.path, 0, true, s.no, v_now, v_now
      FROM (VALUES (1, '상한가', '/emoticons/bulljang/09-v2.gif'),
                   (2, '가즈아', '/emoticons/bulljang/01.gif'),
                   (3, '떡상', '/emoticons/bulljang/02.gif'),
                   (4, '풀매수', '/emoticons/bulljang/08.gif'),
                   (5, '수익 인증', '/emoticons/bulljang/16.gif'),
                   (6, '부자 각', '/emoticons/bulljang/13.gif'),
                   (7, '세력 등장', '/emoticons/bulljang/21.gif'),
                   (8, '1,000P', '/stickers/point-coin.svg'),
                   (9, '5,000P', '/stickers/point-coin.svg'),
                   (10, '10,000P', '/stickers/point-coin.svg')) AS s (no, name, path);
END
$v354$;
