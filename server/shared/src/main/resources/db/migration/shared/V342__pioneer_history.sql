-- 개척자 칭호 · 아이로빗 역사관(docs/features/pioneer-history-contract.md — 시안 확정·구현 2026-12-13)
--
-- 개척자: 게시판마다 「자격 있는 첫 글」을 쓴 순서로 줄을 세워 앞 3자리(설정 slots)를 개척자로 남긴다. 줄 순서는 앱이 게시판 단위 어드바이저리 잠금 아래에서 정한다(API 서버 2~3대).
-- 역사관: 사이트에 일어난 일을 시간순으로 남기는 실록 — 지우지 않고(정정을 덧붙임) 숨김은 운영자만.
-- 새 표는 users 에 외래키를 걸지 않는다(포인트·칭호 새 표 규칙 — 탈퇴 정리는 회원 쪽이 한다). 게시판도 외래키를 걸지 않는다 — 게시판이 지워져도 줄·기록은 남고
-- 「사라진 게시판」으로 보인다(이름 사본 board_name_snapshot).

-- ── 1) 개척자 설정(행 하나) ────────────────────────────────────────────────────
-- enabled: 기능 켬(기본 꺼짐 — 설치·데모 팩도 꺼진 채). go_live_at: 이 시각 뒤에 쓴 글만 줄을 선다(처음 켤 때 비어 있으면 앱이 그때로 채운다).
-- slots 자리 수(1~10, 기본 3) · hold_days 확정까지 일수(1~60, 기본 7) · min_body_chars 확정 본문 최소 글자(태그 뺀 글자, 0~5000, 기본 100) ·
-- highlight_per_month 한 달 강조 횟수(0~31, 기본 2 — 1일 KST 리필) · highlight_days 강조 일수(1~30, 기본 3) · max_boards_per_member 한 사람 최대 자리(1~100, 기본 3) ·
-- point_multiplier 포인트 배수(1~10, 기본 3 — 글쓰기 포인트 × (배수 − 1) 을 보너스로 보류).
CREATE TABLE pioneer_settings (
    id                     integer      PRIMARY KEY,
    enabled                boolean      NOT NULL DEFAULT false,
    go_live_at             timestamptz,
    slots                  integer      NOT NULL DEFAULT 3,
    hold_days              integer      NOT NULL DEFAULT 7,
    min_body_chars         integer      NOT NULL DEFAULT 100,
    highlight_per_month    integer      NOT NULL DEFAULT 2,
    highlight_days         integer      NOT NULL DEFAULT 3,
    max_boards_per_member  integer      NOT NULL DEFAULT 3,
    point_multiplier       integer      NOT NULL DEFAULT 3,
    updated_at             timestamptz  NOT NULL DEFAULT now(),
    updated_by             bigint,
    CONSTRAINT ck_pioneer_settings_one CHECK (id = 1),
    CONSTRAINT ck_pioneer_settings_values CHECK (slots BETWEEN 1 AND 10 AND hold_days BETWEEN 1 AND 60 AND min_body_chars BETWEEN 0 AND 5000
        AND highlight_per_month BETWEEN 0 AND 31 AND highlight_days BETWEEN 1 AND 30 AND max_boards_per_member BETWEEN 1 AND 100 AND point_multiplier BETWEEN 1 AND 10)
);
INSERT INTO pioneer_settings (id) VALUES (1);

-- ── 2) 게시판 「개척자 대상」 ────────────────────────────────────────────────────
-- 일반 게시판만 켤 수 있다(공지·운영·비밀·익명·19금·핫딜·홍보·소모임은 앱이 409 로 막는다). 기본 꺼짐.
ALTER TABLE boards ADD COLUMN pioneer_enabled boolean NOT NULL DEFAULT false;

-- ── 3) 개척자 줄 ─────────────────────────────────────────────────────────────
-- status: PENDING 확정 대기(글 뒤 hold_days) · CONFIRMED 확정 · VOID 무효(확정 전 지움·숨김·짧음·탈퇴 — 다시 설 수 있다) · STEPPED_DOWN 내려놓음 ·
--         DISQUALIFIED 박탈(운영자, 사유 필수) · DEAD 전설(확정 자리 주인의 탈퇴 — 자리를 그대로 두고 닉네임을 박제).
-- rank: 살아 있는 줄(PENDING·CONFIRMED·DEAD)을 (queued_at, id) 차례로 센 자리(1부터). 1~slots 가 자리 주인, 그 뒤는 대기 명단. 끝난 줄·무효는 NULL.
-- end_reason: 무효·내려놓기·박탈·사망의 까닭(박탈은 운영자가 쓴 사유, 그 밖은 코드). ended_by: 박탈한 운영자.
-- nickname_snapshot: 사망 때의 닉네임(그 닉네임은 다른 사람이 가입·닉네임 바꾸기에 쓰지 못한다). board_name_snapshot: 게시판 이름 사본(배치가 지금 이름으로 맞춘다).
-- 같은 게시판·같은 회원의 살아 있는 줄(VOID 제외 — 내려놓기·박탈·사망 포함)은 하나: 내려놓거나 박탈된 게시판에는 다시 서지 못한다.
CREATE TABLE pioneer_entries (
    id                   bigint        PRIMARY KEY,
    board_id             bigint        NOT NULL,
    user_id              bigint        NOT NULL,
    post_id              bigint        NOT NULL,
    queued_at            timestamptz   NOT NULL,
    status               varchar(16)   NOT NULL DEFAULT 'PENDING',
    rank                 integer,
    confirmed_at         timestamptz,
    ended_at             timestamptz,
    end_reason           varchar(500),
    ended_by             bigint,
    nickname_snapshot    varchar(40),
    board_name_snapshot  varchar(100)  NOT NULL,
    created_at           timestamptz   NOT NULL,
    CONSTRAINT ck_pioneer_entries_status CHECK (status IN ('PENDING', 'CONFIRMED', 'VOID', 'STEPPED_DOWN', 'DISQUALIFIED', 'DEAD')),
    CONSTRAINT ck_pioneer_entries_rank CHECK ((status IN ('PENDING', 'CONFIRMED', 'DEAD')) = (rank IS NOT NULL) AND (rank IS NULL OR rank >= 1)),
    CONSTRAINT ck_pioneer_entries_ended CHECK ((status IN ('PENDING', 'CONFIRMED')) = (ended_at IS NULL)),
    CONSTRAINT ck_pioneer_entries_disqualified CHECK (status <> 'DISQUALIFIED' OR end_reason IS NOT NULL)
);
CREATE UNIQUE INDEX ux_pioneer_entries_alive ON pioneer_entries (board_id, user_id) WHERE status <> 'VOID';
-- 게시판 띠·순위 다시 세기(살아 있는 줄) · 내 개척자(회원) · 확정·무효 배치(대기) · 글로 찾기(강조·삭제)
CREATE INDEX ix_pioneer_entries_board ON pioneer_entries (board_id, queued_at, id) WHERE status IN ('PENDING', 'CONFIRMED', 'DEAD');
CREATE INDEX ix_pioneer_entries_user ON pioneer_entries (user_id, board_id);
CREATE INDEX ix_pioneer_entries_pending ON pioneer_entries (queued_at, id) WHERE status = 'PENDING';
CREATE INDEX ix_pioneer_entries_post ON pioneer_entries (post_id);
-- 사망 박제 닉네임(가입·닉네임 바꾸기 검사 — 대소문자 무시)
CREATE INDEX ix_pioneer_entries_dead_nickname ON pioneer_entries (lower(nickname_snapshot)) WHERE status = 'DEAD';

-- ── 4) 개척자 강조 ───────────────────────────────────────────────────────────
-- 확정 자리 주인이 자기가 개척자인 게시판의 자기 글 하나를 highlight_days 동안 목록에서 색으로 강조한다. 끈 것도 한 번 쓴 것으로 센다(한 달 highlight_per_month 번).
-- end_reason: OFF 회원이 끔 · EXPIRED 기간 끝 · HIDDEN 신고로 숨겨짐·지워짐 · ENDED 자리를 잃음(내려놓기·박탈). 한 줄(entry)에 살아 있는 강조는 하나.
CREATE TABLE pioneer_highlights (
    id          bigint       PRIMARY KEY,
    entry_id    bigint       NOT NULL REFERENCES pioneer_entries (id) ON DELETE CASCADE,
    user_id     bigint       NOT NULL,
    board_id    bigint       NOT NULL,
    post_id     bigint       NOT NULL,
    started_at  timestamptz  NOT NULL,
    ends_at     timestamptz  NOT NULL,
    ended_at    timestamptz,
    end_reason  varchar(16),
    CONSTRAINT ck_pioneer_highlights_end CHECK ((ended_at IS NULL) = (end_reason IS NULL) AND (end_reason IS NULL OR end_reason IN ('OFF', 'EXPIRED', 'HIDDEN', 'ENDED'))),
    CONSTRAINT ck_pioneer_highlights_period CHECK (ends_at > started_at)
);
CREATE UNIQUE INDEX ux_pioneer_highlights_active ON pioneer_highlights (entry_id) WHERE ended_at IS NULL;
CREATE INDEX ix_pioneer_highlights_post ON pioneer_highlights (post_id) WHERE ended_at IS NULL;
CREATE INDEX ix_pioneer_highlights_user ON pioneer_highlights (user_id, started_at DESC);
CREATE INDEX ix_pioneer_highlights_due ON pioneer_highlights (ends_at) WHERE ended_at IS NULL;

-- ── 5) 대표 칭호와의 관계(내 칭호 「개척자 표시」) ─────────────────────────────────
-- PIONEER_ONLY(기본 — 그 게시판 안에서는 대표 칭호 대신 깃발) · BOTH · TITLE_ONLY(깃발·새싹 숨김). 대표 칭호 「안 보이기」면 깃발·새싹도 숨김(앱).
ALTER TABLE member_title_prefs ADD COLUMN pioneer_display varchar(16) NOT NULL DEFAULT 'PIONEER_ONLY';
ALTER TABLE member_title_prefs ADD CONSTRAINT ck_member_title_prefs_pioneer_display CHECK (pioneer_display IN ('PIONEER_ONLY', 'BOTH', 'TITLE_ONLY'));

-- ── 6) 역사관 ────────────────────────────────────────────────────────────────
-- kind: BOARD_OPEN 게시판 열림(같은 날 여러 곳은 한 줄 — milestone_key 'board-open:YYYY-MM-DD') · FIRST_POST 게시판 첫 글('first-post:{board}') ·
--       PIONEER_CONFIRMED 개척자 확정 · PIONEER_PASSED 이어받음(사유는 적지 않음) · PIONEER_DEAD 전설이 됨 · MILESTONE 이정표('milestone:<키>') · OPS 운영자가 쓴 기록.
-- title·title_en: 기록할 때의 문장(회원 이름은 넣지 않는다 — 회원은 data.members 로 두고 읽을 때 비공개·탈퇴를 가린다). board_id: 대표 게시판(사본 이름 board_name_snapshot).
-- data: {members:[{userId,rank,first,nickname?}], postId, postTitle, boardIds:[...]} 등 종류별 덧붙임. milestone_key: 한 번만 남길 기록의 열쇠(유일).
-- 실록 원칙: 지우지 않는다. 숨김은 운영자만(hidden_reason 필수 + 감사). 고칠 때는 history_corrections 에 정정을 덧붙인다(원문 그대로).
CREATE TABLE history_entries (
    id                   bigint        PRIMARY KEY,
    kind                 varchar(24)   NOT NULL,
    occurred_at          timestamptz   NOT NULL,
    board_id             bigint,
    board_name_snapshot  varchar(100),
    title                varchar(500)  NOT NULL,
    title_en             varchar(500),
    data                 jsonb         NOT NULL DEFAULT '{}'::jsonb,
    milestone_key        varchar(80),
    hidden               boolean       NOT NULL DEFAULT false,
    hidden_reason        varchar(500),
    hidden_at            timestamptz,
    hidden_by            bigint,
    created_by           bigint,
    created_at           timestamptz   NOT NULL,
    CONSTRAINT ux_history_entries_milestone UNIQUE (milestone_key),
    CONSTRAINT ck_history_entries_kind CHECK (kind IN ('BOARD_OPEN', 'FIRST_POST', 'PIONEER_CONFIRMED', 'PIONEER_PASSED', 'PIONEER_DEAD', 'MILESTONE', 'OPS')),
    CONSTRAINT ck_history_entries_data CHECK (jsonb_typeof(data) = 'object'),
    CONSTRAINT ck_history_entries_hidden CHECK (NOT hidden OR hidden_reason IS NOT NULL)
);
CREATE INDEX ix_history_entries_timeline ON history_entries (occurred_at DESC, id DESC);
CREATE INDEX ix_history_entries_kind ON history_entries (kind, occurred_at DESC, id DESC);

-- 기록에 걸린 게시판(게시판 걸러 보기·게시판 연혁 카드의 기록 수) — 게시판 열림 한 줄이 여러 게시판을 가진다
CREATE TABLE history_entry_boards (
    entry_id  bigint  NOT NULL REFERENCES history_entries (id) ON DELETE CASCADE,
    board_id  bigint  NOT NULL,
    PRIMARY KEY (entry_id, board_id)
);
CREATE INDEX ix_history_entry_boards_board ON history_entry_boards (board_id, entry_id);

-- 정정(덧붙임만 — 고치거나 지우지 않는다)
CREATE TABLE history_corrections (
    id          bigint         PRIMARY KEY,
    entry_id    bigint         NOT NULL REFERENCES history_entries (id) ON DELETE CASCADE,
    body        varchar(1000)  NOT NULL,
    created_by  bigint,
    created_at  timestamptz    NOT NULL
);
CREATE INDEX ix_history_corrections_entry ON history_corrections (entry_id, created_at);

-- ── 7) 게시판 열림 백필 — 기존 게시판(소모임 게시판 제외)을 만든 날(한국 시간)별로 묶어 한 줄 ────────────────
-- 한 곳이면 「「이름」 게시판이 열렸어요」, 여러 곳이면 「게시판 N곳이 열렸어요: 가 · 나 · 다」. 대표 게시판 = 그날 가장 먼저 만든 게시판.
-- ID 는 그 시각의 Snowflake(EPOCH 2026-01-01 UTC, 노드 1023 — 마이그레이션용 노드) + 차례.
WITH days AS (
    SELECT (b.created_at AT TIME ZONE 'Asia/Seoul')::date AS day,
           min(b.created_at) AS first_at,
           count(*) AS n,
           (array_agg(b.id ORDER BY b.created_at, b.id))[1] AS first_board,
           (array_agg(b.name ORDER BY b.created_at, b.id))[1] AS first_name,
           string_agg(b.name, ' · ' ORDER BY b.created_at, b.id) AS names,
           string_agg(coalesce(b.name_en, b.name), ' · ' ORDER BY b.created_at, b.id) AS names_en,
           jsonb_agg(b.id::text ORDER BY b.created_at, b.id) AS board_ids
      FROM boards b
     WHERE b.kind <> 'GROUP'
     GROUP BY 1
), numbered AS (
    SELECT d.*, row_number() OVER (ORDER BY d.day) AS seq FROM days d
)
INSERT INTO history_entries (id, kind, occurred_at, board_id, board_name_snapshot, title, title_en, data, milestone_key, created_at)
SELECT ((floor(extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000) << 22) | (1023::bigint << 12) | (n.seq % 4096),
       'BOARD_OPEN', n.first_at, n.first_board, n.first_name,
       left(CASE WHEN n.n = 1 THEN '「' || n.first_name || '」 게시판이 열렸어요' ELSE '게시판 ' || n.n || '곳이 열렸어요: ' || n.names END, 500),
       left(CASE WHEN n.n = 1 THEN 'The "' || n.names_en || '" board opened' ELSE n.n || ' boards opened: ' || n.names_en END, 500),
       jsonb_build_object('boardIds', n.board_ids), 'board-open:' || to_char(n.day, 'YYYY-MM-DD'), now()
  FROM numbered n;

INSERT INTO history_entry_boards (entry_id, board_id)
SELECT h.id, (x.value #>> '{}')::bigint
  FROM history_entries h
  CROSS JOIN LATERAL jsonb_array_elements(h.data -> 'boardIds') AS x (value)
 WHERE h.kind = 'BOARD_OPEN'
ON CONFLICT DO NOTHING;

-- ── 8) 포인트: 보류 사유 · 원장 사유에 PIONEER_BONUS(개척자 포인트 보너스 — 대상 글) ─────────────────────
-- 보류: V238 목록 ∪ PIONEER_BONUS(대상 POST 만). 원장: V241 목록 ∪ PIONEER_BONUS(적립 EARN — ck_point_ledger_reason_kind 의 ELSE 갈래라 그대로 둔다).
-- ⚠ 합칠 때 합집합 확인 — 다른 세션도 이 CHECK 를 다시 만들 수 있다.
ALTER TABLE point_pending_grants DROP CONSTRAINT ck_point_pending_grants_reason;
ALTER TABLE point_pending_grants ADD CONSTRAINT ck_point_pending_grants_reason CHECK (reason IN ('LIKE_BONUS', 'POST_FEATURED', 'PIONEER_BONUS'));
ALTER TABLE point_pending_grants DROP CONSTRAINT ck_point_pending_grants_ref;
ALTER TABLE point_pending_grants ADD CONSTRAINT ck_point_pending_grants_ref CHECK (ref_type IN ('POST', 'COMMENT')
    AND (reason NOT IN ('POST_FEATURED', 'PIONEER_BONUS') OR ref_type = 'POST'));

ALTER TABLE point_ledger DROP CONSTRAINT ck_point_ledger_reason;
ALTER TABLE point_ledger ADD CONSTRAINT ck_point_ledger_reason CHECK (reason IN (
    'ATTENDANCE', 'ATTENDANCE_STREAK', 'POST', 'COMMENT', 'POPULAR', 'POST_REVOKE', 'COMMENT_REVOKE', 'POST_RESTORE', 'TICKET_PURCHASE', 'ADMIN_ADJUST',
    'DEAL_END_REQUEST', 'LIKE_BONUS', 'LIKE_BONUS_REVOKE', 'SIGNUP',
    'CHARGE', 'CHARGE_BONUS', 'CHARGE_BONUS_REVOKE', 'CHARGE_REFUND', 'CHARGE_REFUND_RESTORE', 'CHARGE_BONUS_RESTORE',
    'POINT_SHOP_PURCHASE', 'POINT_SHOP_REFUND', 'GB_POINT_USE', 'GB_POINT_RESTORE',
    'REVOKE_DEBT_OFFSET', 'EXPIRE', 'WITHDRAW_FORFEIT',
    'EMOTICON_CREATOR_REWARD',
    'EVENT_REWARD', 'EVENT_REWARD_REVOKE',
    'ROULETTE_SPIN', 'LOTTO_DRAW', 'ROULETTE_WIN',
    'POST_FEATURED', 'POST_FEATURED_REVOKE',
    'PURCHASE_PROOF',
    'PIONEER_BONUS'));

-- ── 9) 회원 알림 종류: V275 목록 ∪ 개척자 4종 ──────────────────────────────────────
-- ⚠ 합칠 때 합집합 확인 — 다른 세션도 이 CHECK 를 다시 만들 수 있다(나중에 적용되는 쪽이 모든 종류를 담아야 한다).
ALTER TABLE member_notifications DROP CONSTRAINT ck_member_notifications_type;
ALTER TABLE member_notifications ADD CONSTRAINT ck_member_notifications_type
    CHECK (type IN ('COMMENT', 'REPLY', 'POINTS_REVOKED', 'POST_HIDDEN', 'COMMENT_HIDDEN', 'DM', 'NICKNAME_IMAGE_REVIEWED', 'OPINION_PIN_REQUESTED',
                    'OPINION_PIN_REVIEWED', 'POST_REMOVED', 'COMMENT_REMOVED', 'REPORT_RESULT', 'FEATURE_RESTRICTED', 'POINTS_EXPIRING',
                    'POINT_SHOP_REFUND_APPROVED', 'POINT_SHOP_REFUND_REJECTED',
                    'GROUP_APPROVED', 'GROUP_REJECTED', 'GROUP_JOIN_REQUEST', 'GROUP_JOIN_APPROVED', 'GROUP_JOIN_REJECTED', 'GROUP_KICKED',
                    'GROUP_DISSOLVED', 'GROUP_LEADER_TRANSFERRED', 'GROUP_DEACTIVATED', 'GROUP_REACTIVATED',
                    'GROUP_POST_UNPUBLISHED',
                    'GROUP_MANAGER_APPOINTED', 'GROUP_MANAGER_PERMISSIONS_CHANGED', 'GROUP_MANAGER_REMOVED', 'GROUP_MANAGER_RESIGNED',
                    'GROUP_KICKED_BY_MANAGER',
                    'GROUP_EVENT',
                    'GROUP_PUBLISH_REQUESTED', 'GROUP_PUBLISH_APPROVED', 'GROUP_PUBLISH_REJECTED', 'GROUP_POST_PUBLISHED', 'GROUP_VISIBILITY_CHANGED',
                    'GROUP_POST_MEMBERS_ONLY', 'GROUP_POST_RELEASED',
                    'GROUP_BUY',
                    'BUSINESS',
                    'BIZ_APPLICATION',
                    'DEAL_FLAGGED', 'DEAL_AUTO_ENDED', 'DEAL_MANAGER_ENDED', 'DEAL_EXPIRED', 'DEAL_REOPENED_FIX_ENDS',
                    'SANCTION_ISSUED', 'SANCTION_LIFTED', 'APPEAL_ANSWERED',
                    'BOARD_SANCTION_ISSUED',
                    'EMOTICON_PACK',
                    'EMOTICON_PURCHASE',
                    'AVATAR_UPLOAD_REVIEWED',
                    'REWARD_EVENT_GRANTED', 'REWARD_EVENT_REVOKED',
                    'POST_STATUS_CHANGED',
                    'TITLE_GRANTED',
                    'TRIAL_SELECTED', 'TRIAL_NOT_SELECTED', 'TRIAL_SHIPPED', 'TRIAL_REVIEW_DUE', 'TRIAL_RETURN_DUE', 'TRIAL_UNRETURNED',
                    'TRIAL_DAMAGE_REPORTED', 'TRIAL_DAMAGE_DECIDED', 'TRIAL_CANCELLED_BY_OPERATOR', 'TRIAL_STOCK_SHORT',
                    'PURCHASE_PROOF_APPROVED', 'PURCHASE_PROOF_REJECTED',
                    'GROUP_CREATED_BY_OPERATOR',
                    'PIONEER_CONFIRMED', 'PIONEER_INHERITED', 'PIONEER_DISQUALIFIED', 'PIONEER_HIGHLIGHT_ENDED'));

-- ── 10) 권한: pioneer.read · pioneer.manage(회원 › 개척자) · history.read · history.manage(사이트 › 역사관) ───────────
-- 권한 행은 admin 의 PermissionCatalogSynchronizer 가 맞추지만 이 파일이 먼저 돌 수 있어 여기서도 넣는다(있으면 그대로). 선례 V240.
-- 칭호를 보는(title.read) 운영자 역할에 pioneer.read, 칭호를 바꾸는(title.manage) 역할에 pioneer.manage, 사이트를 보는(site.read) 역할에 history.read,
-- 사이트를 바꾸는(site.manage) 역할에 history.manage 를 함께 준다(가정).
INSERT INTO permissions (code, axis, type_id, category, feature_ready, synced_at)
SELECT c.code, p.axis, p.type_id, p.category, true, now()
  FROM permissions p
  CROSS JOIN (VALUES ('pioneer.read', 'title.read'), ('pioneer.manage', 'title.manage'), ('history.read', 'site.read'), ('history.manage', 'site.manage')) AS c (code, base)
 WHERE p.code = c.base
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, role_id, permission_code, granted_at)
SELECT ((greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000)) << 22) | (1023::bigint << 12) | (200 + row_number() OVER (ORDER BY rp.role_id, c.code))::bigint,
       rp.role_id, c.code, now()
  FROM role_permissions rp
  JOIN roles r ON r.role_id = rp.role_id AND r.axis = 'OPERATOR'
  JOIN (VALUES ('pioneer.read', 'title.read'), ('pioneer.manage', 'title.manage'), ('history.read', 'site.read'), ('history.manage', 'site.manage')) AS c (code, base)
    ON c.base = rp.permission_code
 WHERE NOT EXISTS (SELECT 1 FROM role_permissions x WHERE x.role_id = rp.role_id AND x.permission_code = c.code);

COMMENT ON TABLE pioneer_settings IS '개척자 설정(행 하나) — V342 pioneer-history-contract';
COMMENT ON TABLE pioneer_entries IS '개척자 줄(게시판마다 자격 있는 첫 글 순) — V342';
COMMENT ON TABLE pioneer_highlights IS '개척자 강조(목록 색) — V342';
COMMENT ON TABLE history_entries IS '아이로빗 역사관 기록(지우지 않는다) — V342';
COMMENT ON TABLE history_entry_boards IS '역사관 기록에 걸린 게시판 — V342';
COMMENT ON TABLE history_corrections IS '역사관 정정(덧붙임) — V342';
