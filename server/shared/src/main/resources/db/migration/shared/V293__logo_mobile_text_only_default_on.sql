-- 「모바일 상단에서 로고 캐릭터 숨기기」를 처음부터 켠다 — docs/features/menu-logo-side-contract.md(사용자 2026-12-02 「로고 캐릭터 안 보여야」).
-- V292 는 꺼진 값으로 넣었다(로컬 DB 에 이미 적용돼 고치지 않고 새 번호로). 새 행의 기본값도, 지금 행의 값도 켬. 관리자 설정 › 로고에서 끌 수 있다.

ALTER TABLE site_settings ALTER COLUMN logo_mobile_text_only SET DEFAULT true;

UPDATE site_settings SET logo_mobile_text_only = true;
