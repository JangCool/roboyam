-- 「모바일 상단에서 로고 캐릭터 숨기기」 처음 값을 다시 끔 — docs/features/menu-logo-side-contract.md(사용자 2026-12-02 「로고 안 보이니 어색하다」 → 「끔으로 되돌려」).
-- V293 이 켰던 것을 되돌린다(운영은 같은 날 관리자 화면에서 이미 끔). 새 행의 기본값도, 지금 행의 값도 끔. 관리자 설정 › 로고에서 켤 수 있다.

ALTER TABLE site_settings ALTER COLUMN logo_mobile_text_only SET DEFAULT false;

UPDATE site_settings SET logo_mobile_text_only = false;
