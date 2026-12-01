-- 메뉴 설정 칸 정리 1단계 — docs/features/board-favorites-contract.md 「설정 정리」.
-- 게시판 즐겨찾기 배포로 화면이 더 쓰지 않는 칸을 서버 코드에서 뺐다:
--   · site_theme_menus.menu_group_style(TABS·INLINE) · site_theme_menus.menu_description(ON·OFF) — V105, NOT NULL
--   · menu_nodes.description(메뉴 항목 설명) — V105, 원래 nullable(+ ck_menu_nodes_description)
-- 롤링 배포(WAS1 admin → WAS1 api → WAS2 api) 동안 옛 jar 와 새 jar 가 같은 DB 를 쓴다. 옛 jar 는 값을 계속 써도 되고,
-- 새 jar 는 두 칸을 넣지 않아도 행을 만들 수 있게 NOT NULL 만 푼다. 칸·CHECK 삭제는 모든 서버가 새 jar 가 된 뒤 2단계(V279)에서 한다.

ALTER TABLE site_theme_menus
    ALTER COLUMN menu_group_style DROP NOT NULL,
    ALTER COLUMN menu_description DROP NOT NULL;
