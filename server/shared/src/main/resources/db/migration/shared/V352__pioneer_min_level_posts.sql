-- 개척자 줄 서기 자격을 설정값으로 — docs/features/pioneer-history-contract.md 규칙 2 「세션 결정 2026-12-14」.
-- 고정돼 있던 「견습 등급 이상」(코드의 등급 서열 2) 검사를 없애고 두 설정으로 바꾼다(사용자 결정: 레벨 1부터, 글은 최소 3개).
--   min_level: 줄을 설 수 있는 최소 레벨(profiles.level). 1 = 레벨 조건 없음.
--   min_posts: 줄을 서는 글을 포함해 그 회원의 살아 있는 글(지우지 않았고 공개 · 신고 숨김 아님)이 이만큼 있어야 한다. 0·1 = 글 수 조건 없음.
ALTER TABLE pioneer_settings
    ADD COLUMN min_level  integer NOT NULL DEFAULT 1,
    ADD COLUMN min_posts  integer NOT NULL DEFAULT 3,
    ADD CONSTRAINT ck_pioneer_settings_eligibility CHECK (min_level BETWEEN 1 AND 1000 AND min_posts BETWEEN 0 AND 1000);
