-- 영상·짤 메뉴 아이콘을 필름(movie)에서 비디오 카메라(video)로(사용자 2026-12-13 「영상짤 아이콘은 Tabler video 가 어울린다」).
-- 고를 수 있는 목록(MenuItemIcons)에서도 movie 를 video 로 바꿨으므로 movie 로 저장된 항목은 모두 옮긴다.
UPDATE menu_nodes SET icon = 'video' WHERE icon = 'movie';
