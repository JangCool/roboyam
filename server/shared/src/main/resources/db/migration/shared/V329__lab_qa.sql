-- 질문·답변 게시판 — AI 첫 답 + 채택(docs/features/ai-robot-lab-contract.md 「질문·답변」, 사용자 결정 2026-12-12). 본보기는 AI 연애상담소(V274).
--
--   · boards.qa_enabled               「질문·답변 쓰기」(일반 게시판만 — 관리자 게시판 저장 qaEnabled). 켜진 게시판의 새 글에 AI 도우미가 첫 답(원댓글)을 달고, 글쓴이가 답 하나를 채택한다.
--                                     slug verify 게시판이 있으면 켠다(없으면 아무것도 하지 않는다 — 설치마다 다르다).
--   · ai_member_profiles.qa_helper    질문 답 전용 AI 계정(도우미 — 사이트에 하나). 활동 시간대·「글 쓰는 때」와 무관하게 질문 첫 답만 쓴다(보통 AI 회원 실행기는 건너뛴다). 상담사와 겹치지 않는다.
--   · ai_member_settings.qa_member_daily  회원 한 명이 하루(한국 날짜) AI 첫 답을 받는 질문 수(기본 3, 0 = 달지 않음). 넘으면 AI 답 없이 글만 올라간다(글쓰기는 막지 않는다).
--   · ai_member_settings.qa_site_daily    사이트 전체 하루 AI 첫 답 상한(기본 300, 0 = 달지 않음) — 비용 보호(질문 하나에 제공사 호출 1번 남짓).
--   · installation.qa_seeded_at       설치 구성의 도우미 계정(「AI 도우미」 — 꺼진 채)을 넣은 시각(공개 서버 QaPresetInstaller — 한 번만).
--   · qa_posts                        질문 하나(글 1:1) — AI 첫 답 차례(관리자 서버 실행기 AiMemberScheduler → QaRunner) · 「해 봤더니」 수 · 채택.
--                                     줄은 실행기가 판정할 때나 글쓴이가 처음 채택할 때 생긴다. 줄이 없거나 ai_state 가 비면 아직 판정 전.
--   · qa_votes                        AI 첫 답의 「해 봤더니」 한 표(회원 한 명 하나 — 됐어요 WORKED · 안 됐어요 FAILED, 바꾸기·취소 가능). 수는 qa_posts 에 같이 쌓는다(질문 줄 잠금 아래).
-- 순수 expand — 칸·표 추가뿐이라 이전 버전 앱은 그대로 돈다.

ALTER TABLE boards ADD COLUMN qa_enabled boolean NOT NULL DEFAULT false;
COMMENT ON COLUMN boards.qa_enabled IS '질문·답변 쓰기(V329) — 일반 게시판만, AI 첫 답 + 채택';
UPDATE boards SET qa_enabled = true, updated_at = now() WHERE slug = 'verify' AND kind = 'GENERAL';

ALTER TABLE ai_member_profiles ADD COLUMN qa_helper boolean NOT NULL DEFAULT false;
ALTER TABLE ai_member_profiles ADD CONSTRAINT ck_ai_member_profiles_qa_helper CHECK (NOT (qa_helper AND counselor));
-- 도우미는 사이트에 하나
CREATE UNIQUE INDEX ux_ai_member_profiles_qa_helper ON ai_member_profiles (qa_helper) WHERE qa_helper;
COMMENT ON COLUMN ai_member_profiles.qa_helper IS '질문·답변 AI 도우미(V329) — 질문 첫 답만 쓴다, 사이트에 하나';

ALTER TABLE ai_member_settings
    ADD COLUMN qa_member_daily smallint NOT NULL DEFAULT 3,
    ADD COLUMN qa_site_daily integer NOT NULL DEFAULT 300,
    ADD CONSTRAINT ck_ai_member_settings_qa_member CHECK (qa_member_daily BETWEEN 0 AND 20),
    ADD CONSTRAINT ck_ai_member_settings_qa_site CHECK (qa_site_daily BETWEEN 0 AND 5000);

ALTER TABLE installation ADD COLUMN qa_seeded_at timestamptz;

CREATE TABLE qa_posts (
    post_id           bigint      PRIMARY KEY,
    board_id          bigint      NOT NULL,
    author_id         bigint      NOT NULL,
    -- AI 첫 답 차례 — NULL 판정 전 · WAITING 답을 만든다 · REVIEW 답이 검수 대기함에 있다 · ANSWERED 답을 달았다 · SKIPPED 달지 않는다(skip_reason)
    ai_state          varchar(10),
    -- 달지 않는 까닭 — RISK 위험 낱말 · MEMBER_LIMIT 회원 하루 상한 · SITE_LIMIT 사이트 하루 상한 · FAILED 끝내 못 만듦 · REJECTED 검수에서 버림 · UNAVAILABLE 글이 사라짐·숨김·비밀글 · OFF 도우미 없음
    skip_reason       varchar(20),
    -- 답할 도우미(ai_member_profiles.id)와 그 회원 ID — 판정 때 정한다(도우미를 바꿔도 이 글의 AI 답은 이 회원의 원댓글)
    helper_id         bigint,
    helper_user_id    bigint,
    -- 답 차례에 든 시각(하루 상한의 셈 — 회원당 · 사이트)
    queued_at         timestamptz,
    worked_count      integer     NOT NULL DEFAULT 0,
    failed_count      integer     NOT NULL DEFAULT 0,
    picked_comment_id bigint,
    picked_at         timestamptz,
    -- 처음 채택한 시각 — 이때부터 24시간 안에 한 번만 취소하거나 바꿀 수 있다
    first_picked_at   timestamptz,
    -- 그 한 번(취소 또는 다른 답으로 바꾸기)을 썼다 — 취소 뒤 다시 고르면 그대로 고정
    pick_changed      boolean     NOT NULL DEFAULT false,
    -- 글을 쓴 시각(posts.created_at) — 답 시한의 기준
    post_created_at   timestamptz NOT NULL,
    created_at        timestamptz NOT NULL,
    updated_at        timestamptz NOT NULL,
    CONSTRAINT ck_qa_posts_ai_state CHECK (ai_state IS NULL OR ai_state IN ('WAITING', 'REVIEW', 'ANSWERED', 'SKIPPED')),
    CONSTRAINT ck_qa_posts_skip CHECK ((ai_state = 'SKIPPED') = (skip_reason IS NOT NULL)),
    CONSTRAINT ck_qa_posts_pick CHECK ((picked_comment_id IS NULL) = (picked_at IS NULL)),
    CONSTRAINT ck_qa_posts_first_pick CHECK (picked_comment_id IS NULL OR first_picked_at IS NOT NULL),
    CONSTRAINT ck_qa_posts_changed CHECK (NOT pick_changed OR first_picked_at IS NOT NULL),
    CONSTRAINT ck_qa_posts_counts CHECK (worked_count >= 0 AND failed_count >= 0)
);
-- 실행기 — 답을 만들 질문
CREATE INDEX ix_qa_posts_waiting ON qa_posts (created_at) WHERE ai_state = 'WAITING';
-- 하루 상한(사이트 · 회원)
CREATE INDEX ix_qa_posts_queued ON qa_posts (queued_at) WHERE queued_at IS NOT NULL;
CREATE INDEX ix_qa_posts_author_queued ON qa_posts (author_id, queued_at) WHERE queued_at IS NOT NULL;
COMMENT ON TABLE qa_posts IS '질문·답변 질문(V329) — AI 첫 답 차례 · 해 봤더니 수 · 채택';

CREATE TABLE qa_votes (
    post_id    bigint      NOT NULL,
    user_id    bigint      NOT NULL,
    -- WORKED 됐어요 · FAILED 안 됐어요
    value      varchar(6)  NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    PRIMARY KEY (post_id, user_id),
    CONSTRAINT ck_qa_votes_value CHECK (value IN ('WORKED', 'FAILED'))
);
COMMENT ON TABLE qa_votes IS '질문·답변 AI 첫 답의 해 봤더니 한 표(V329) — 회원 한 명 하나';
