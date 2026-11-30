-- 비회원 자동입력 방지 — 작업 증명 문제 사용 기록(docs/features/guest-captcha-contract.md 검증 7단계 「한 번만」).
-- 검증이 통과하기 직전에 challenge 를 넣는다(INSERT … ON CONFLICT DO NOTHING — 0행이면 이미 쓴 문제라 거절). API 서버 여러 대가 같은 표를 본다.
-- expires_at = 문제 만료 시각(salt 의 expires). 만료가 지난 줄은 넣을 때 같은 요청이 100줄까지 지운다(CaptchaRedemptionQueries — 따로 배치 없음).
-- 순수 expand — 표 추가뿐이라 이전 버전 앱은 그대로 돈다.
CREATE TABLE captcha_redemptions (
    challenge   varchar(64) PRIMARY KEY,
    expires_at  timestamptz NOT NULL
);
CREATE INDEX ix_captcha_redemptions_expires ON captcha_redemptions (expires_at);
COMMENT ON TABLE captcha_redemptions IS '자동입력 방지 작업 증명 문제 사용 기록(V276) — 한 번만 쓰기';
