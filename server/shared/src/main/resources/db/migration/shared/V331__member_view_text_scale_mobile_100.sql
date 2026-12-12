-- 휴대폰 글자 크기 기본값 110 → 100(사용자 2026-12-12 「모바일 기본 크기를 100으로」). 행이 없는 회원의 기본값은 서버 코드 MemberViewSettingEntity.DEFAULT_TEXT_SCALE_MOBILE.
-- 저장된 110 은 대부분 V185 가 기존 회원에게 일괄로 넣은 옛 기본값이라 함께 100 으로 맞춘다.
ALTER TABLE member_view_settings ALTER COLUMN text_scale_mobile SET DEFAULT 100;
UPDATE member_view_settings SET text_scale_mobile = 100 WHERE text_scale_mobile = 110;
