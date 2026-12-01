-- 메뉴 설정 칸 정리 2단계 — docs/features/board-favorites-contract.md 「설정 정리」.
-- 1단계(V278 NOT NULL 해제 + 코드 제거)가 모든 서버(admin·api 전부)에 배포된 뒤에만 적용한다. 그 전에 적용하면 옛 jar 의 엔티티가 없는 칸을 써서 실패한다.
ALTER TABLE menu_nodes
    DROP CONSTRAINT IF EXISTS ck_menu_nodes_description,
    DROP COLUMN IF EXISTS description;

ALTER TABLE site_theme_menus
    DROP COLUMN IF EXISTS menu_group_style,
    DROP COLUMN IF EXISTS menu_description;
