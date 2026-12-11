-- 가젯 페이지 「PC 에서도 모바일 모양」(사용자 2026-12-11 「PC 데스크톱일 때 AI·로봇 페이지를 모바일하고 동일하게」) —
-- 켜면 PC 에서도 그 페이지를 휴대폰처럼 그린다: 가운데 좁은 한 열 · 모바일 노출 · 모바일 순서 · 카드 모양. 기본 꺼짐(지금 모양 그대로)
ALTER TABLE gadget_pages ADD COLUMN mobile_look boolean NOT NULL DEFAULT false;
COMMENT ON COLUMN gadget_pages.mobile_look IS 'PC 에서도 모바일 모양(가운데 한 열 · 모바일 노출·순서 · 카드)';
