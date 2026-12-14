-- IROBIT 한 줄 토크(docs/features/irobit-talk-contract.md 「구현 계약」) — 공통 말머리 IROBIT_TALK · 질문 후보 표 · 관리자 권한.
--
--   ① 공통 말머리 키 IROBIT_TALK(「IROBIT 한 줄 토크」, 운영진 전용). common_key 칸은 10자라 20자로 넓히고 허용 값에 더한다.
--      모든 게시판에 붙이지 않는다(게시판 만들기의 공통 말머리 목록 COMMON_PREFIXES 에 넣지 않음) — 자유 게시판(free) · AI(ai) · 로봇(robot) · 개미 광장(stock)에만,
--      말머리 맨 앞(sort_order 0)에 넣는다. 게시판이 없거나 이미 있으면 건너뛴다(새 설치는 설치 프리셋이 같은 줄을 넣는다).
--   ② 질문 후보 irobit_talk_candidates — AI 초안 · 회원 제안. 게시판·회원·글은 FK 를 걸지 않는다(지워져도 후보 기록은 남는다).
--   ③ 권한 irobit-talk.read · irobit-talk.manage — 하이라이트를 보는(highlight.read)·바꾸는(highlight.manage) 운영자 역할에 함께 준다(하이라이트와 같은 묶음, 선례 V342).

-- ── ① 공통 말머리 ─────────────────────────────────────────────────────────────
ALTER TABLE board_prefixes ALTER COLUMN common_key TYPE varchar(20);
ALTER TABLE board_prefixes DROP CONSTRAINT ck_board_prefixes_common;
ALTER TABLE board_prefixes ADD CONSTRAINT ck_board_prefixes_common
    CHECK (common_key IS NULL OR common_key IN ('QUESTION', 'REVIEW', 'CHAT', 'NOTICE', 'TRIAL', 'IROBIT_TALK'));

DO $irobittalkprefix$
DECLARE
    v_base   bigint := ((greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000)) << 22) | (1023::bigint << 12);
    v_seq    int := 0;
    v_now    timestamptz := now();
    v_id     bigint;
    r        record;
BEGIN
    FOR r IN
        SELECT b.id FROM boards b
         WHERE b.slug IN ('free', 'ai', 'robot', 'stock') AND b.kind = 'GENERAL'
           AND NOT EXISTS (SELECT 1 FROM board_prefixes p WHERE p.board_id = b.id AND p.common_key = 'IROBIT_TALK')
         ORDER BY b.sort_order, b.id
    LOOP
        LOOP
            v_seq := v_seq + 1;
            v_id := v_base | v_seq;
            EXIT WHEN NOT EXISTS (SELECT 1 FROM board_prefixes WHERE id = v_id);
        END LOOP;
        INSERT INTO board_prefixes (id, board_id, common_key, name, staff_only, color, active, sort_order, created_at, updated_at)
        VALUES (v_id, r.id, 'IROBIT_TALK', 'IROBIT 한 줄 토크', true, NULL, true, 0, v_now, v_now);
    END LOOP;
END
$irobittalkprefix$;

-- ── ② 질문 후보 ───────────────────────────────────────────────────────────────
CREATE TABLE irobit_talk_candidates (
    id          bigint        PRIMARY KEY,
    source      varchar(10)   NOT NULL,
    topic       varchar(10),
    body        varchar(100)  NOT NULL,
    board_id    bigint,
    evidence    jsonb         NOT NULL DEFAULT '[]'::jsonb,
    member_id   bigint,
    status      varchar(10)   NOT NULL DEFAULT 'PENDING',
    post_id     bigint,
    created_at  timestamptz   NOT NULL,
    updated_at  timestamptz   NOT NULL,
    CONSTRAINT ck_irobit_talk_candidates_source CHECK (source IN ('AI', 'MEMBER')),
    CONSTRAINT ck_irobit_talk_candidates_topic CHECK (topic IS NULL OR topic IN ('COMMUNITY', 'AI_ROBOT', 'STOCK')),
    CONSTRAINT ck_irobit_talk_candidates_body CHECK (char_length(body) BETWEEN 1 AND 100),
    CONSTRAINT ck_irobit_talk_candidates_status CHECK (status IN ('PENDING', 'HIDDEN', 'PUBLISHED')),
    CONSTRAINT ck_irobit_talk_candidates_member CHECK (source <> 'MEMBER' OR member_id IS NOT NULL),
    CONSTRAINT ck_irobit_talk_candidates_post CHECK ((status = 'PUBLISHED') = (post_id IS NOT NULL)),
    CONSTRAINT ck_irobit_talk_candidates_evidence CHECK (jsonb_typeof(evidence) = 'array')
);
-- 후보함 목록(상태 · 최신순) · 회원 하루 제안 수
CREATE INDEX ix_irobit_talk_candidates_status ON irobit_talk_candidates (status, id DESC);
CREATE INDEX ix_irobit_talk_candidates_member ON irobit_talk_candidates (member_id, created_at) WHERE member_id IS NOT NULL;
COMMENT ON TABLE irobit_talk_candidates IS 'IROBIT 한 줄 토크 질문 후보(AI 초안 · 회원 제안) — V348 irobit-talk-contract';

-- ── ③ 권한 ────────────────────────────────────────────────────────────────────
-- 권한 행은 admin 의 PermissionCatalogSynchronizer 가 맞추지만 이 파일이 먼저 돌 수 있어 여기서도 넣는다(있으면 그대로). 선례 V342.
INSERT INTO permissions (code, axis, type_id, category, feature_ready, synced_at)
SELECT c.code, p.axis, p.type_id, p.category, true, now()
  FROM permissions p
  CROSS JOIN (VALUES ('irobit-talk.read', 'highlight.read'), ('irobit-talk.manage', 'highlight.manage')) AS c (code, base)
 WHERE p.code = c.base
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, role_id, permission_code, granted_at)
SELECT ((greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000)) << 22) | (1023::bigint << 12) | (300 + row_number() OVER (ORDER BY rp.role_id, c.code))::bigint,
       rp.role_id, c.code, now()
  FROM role_permissions rp
  JOIN roles r ON r.role_id = rp.role_id AND r.axis = 'OPERATOR'
  JOIN (VALUES ('irobit-talk.read', 'highlight.read'), ('irobit-talk.manage', 'highlight.manage')) AS c (code, base)
    ON c.base = rp.permission_code
 WHERE NOT EXISTS (SELECT 1 FROM role_permissions x WHERE x.role_id = rp.role_id AND x.permission_code = c.code);
