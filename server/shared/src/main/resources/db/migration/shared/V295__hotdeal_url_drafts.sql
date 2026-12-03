-- 주소로 핫딜 쓰기(docs/features/hotdeal-url-draft-contract.md) — 운영자가 붙인 상품 주소 한 줄 = 초안 한 건.
-- 관리자 서버가 비동기로 링크 판정 → 페이지 읽기(그림 사본·제목·가격) → AI 소개 초안을 만들고(GENERATING → PENDING / FAILED), 운영자가 고쳐 게시하면
-- 설정한 운영자 회원 계정 이름으로 핫딜 게시판에 핫딜 글(post_deals 포함)이 생긴다(PUBLISHED). 버림은 DISCARDED.
--
-- · 딜 칸은 회원 핫딜(post_deals)과 같은 뜻 — 딜가 = 쿠폰 적용 뒤 실제 결제가(배송비 제외) · null = 아직 모름(게시 전에 운영자가 적는다).
-- · chain_hosts: 초안을 만들 때 따라간 리디렉션 체인의 호스트(처음 → 최종). 게시 때 이 호스트를 지금 링크 규칙으로 다시 판정한다.
-- · og_image_id: 우리 서버 OG 사본(deal_og_images) — 검수 대기 초안이 가리키는 사본은 OG 사본 정리 배치가 지우지 않는다.
-- · claimed_at·attempts: 만드는 일을 집은 시각(서버 여러 대 — 조건부 UPDATE 로 한 곳만 집는다, 오래된 집기는 다른 서버가 다시 집는다) · 집은 횟수.
-- · publish_checks: 게시 전 확인 셋 {lowestPrice, finalPrice, endsAt} · published_by: 게시한 운영자 · author_member_id: 게시한 글쓴이(운영자 회원 계정) — 회원에게 보이지 않는다.
-- 오래된 초안 정리는 아직 없다(계약 「미확정」).
CREATE TABLE hotdeal_url_drafts (
    id                bigint        PRIMARY KEY,
    status            varchar(12)   NOT NULL,
    source_url        varchar(1000) NOT NULL,
    product_host      varchar(253),
    final_host        varchar(253),
    chain_hosts       text[]        NOT NULL DEFAULT '{}',
    affiliate         boolean       NOT NULL DEFAULT false,
    board_id          bigint        NOT NULL,
    title             varchar(300)  NOT NULL DEFAULT '',
    store_name        varchar(100)  NOT NULL DEFAULT '',
    deal_price        bigint,
    normal_price      bigint,
    shipping_fee      bigint,
    ends_at           timestamptz,
    stock_state       varchar(10)   NOT NULL DEFAULT 'UNKNOWN',
    price_basis_kind  varchar(10),
    duty_included     boolean       NOT NULL DEFAULT false,
    price_basis       varchar(300),
    coupon_note       varchar(300),
    prefix_id         bigint,
    body              text          NOT NULL DEFAULT '',
    image_url         varchar(1000),
    og_image_id       bigint,
    failure_code      varchar(30),
    attempts          int           NOT NULL DEFAULT 0,
    claimed_at        timestamptz,
    created_by        bigint        NOT NULL,
    created_at        timestamptz   NOT NULL,
    updated_at        timestamptz   NOT NULL,
    published_post_id bigint,
    published_at      timestamptz,
    published_by      bigint,
    author_member_id  bigint,
    publish_checks    jsonb,
    CONSTRAINT ck_hotdeal_url_drafts_status CHECK (status IN ('GENERATING', 'PENDING', 'PUBLISHED', 'FAILED', 'DISCARDED')),
    CONSTRAINT ck_hotdeal_url_drafts_failure CHECK (failure_code IS NULL OR failure_code IN ('SHORTENER_BLOCKED', 'BLOCKED_DOMAIN', 'FETCH_FAILED', 'NOT_PRODUCT')),
    CONSTRAINT ck_hotdeal_url_drafts_published CHECK (status <> 'PUBLISHED' OR (published_post_id IS NOT NULL AND published_at IS NOT NULL))
);
-- 목록(최근 만든 순)
CREATE INDEX ix_hotdeal_url_drafts_created ON hotdeal_url_drafts (created_at DESC, id DESC);
-- 만드는 일 집기
CREATE INDEX ix_hotdeal_url_drafts_generating ON hotdeal_url_drafts (created_at) WHERE status = 'GENERATING';
-- 오늘 게시 수(하루 상한)
CREATE INDEX ix_hotdeal_url_drafts_published ON hotdeal_url_drafts (published_at) WHERE status = 'PUBLISHED';
-- OG 사본 정리 배치가 검수 대기 초안의 사본을 지키는지 보는 자리
CREATE INDEX ix_hotdeal_url_drafts_og ON hotdeal_url_drafts (og_image_id) WHERE status = 'PENDING' AND og_image_id IS NOT NULL;

-- 핫딜 설정 › 주소로 핫딜 쓰기 — 글쓴이(운영자 회원 계정, 비면 게시할 수 없다) · 이 화면의 하루 게시 상한(한국 시각 하루, 1~200, 기본 50)
ALTER TABLE deal_settings
    ADD COLUMN url_draft_author_member_id bigint,
    ADD COLUMN url_draft_daily_limit      int NOT NULL DEFAULT 50,
    ADD CONSTRAINT ck_deal_settings_url_draft CHECK (url_draft_daily_limit BETWEEN 1 AND 200);
