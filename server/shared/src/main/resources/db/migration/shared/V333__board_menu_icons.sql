-- 게시판 메뉴 아이콘 · 게시판 표시색 채우기(사용자 2026-12-13 「게시판 심볼 숨기고 아이콘으로, 게시판 색으로 아이콘 표현, 색 없는 것은 어울리는 색으로」).
--
-- ① 표시색이 없는 게시판에 어울리는 색(BoardFields.COLORS 중) — 이미 색이 있으면 그대로 둔다.
-- ② 주 메뉴(main)의 게시판 항목 중 아이콘이 없는 것에 게시판에 맞는 Tabler 선 아이콘(MenuItemIcons) — 화면은 점 대신 아이콘을 게시판 표시색으로 칠한다.
--    운영자가 이미 고른 아이콘은 그대로 둔다. 목록에 없는 게시판(새로 만든 게시판 등)은 점 그대로.
UPDATE boards b SET color = v.color
FROM (VALUES ('video', 'RED'), ('free', 'SKY'), ('humor', 'AMBER'), ('life', 'EMERALD'), ('entertainment', 'INDIGO'), ('car', 'BLUE'),
             ('pet', 'BROWN'), ('toon', 'PINK'), ('tip', 'AMBER'), ('lecture', 'INDIGO'), ('hotdeal', 'RED'), ('market', 'TEAL')) AS v(slug, color)
WHERE b.slug = v.slug AND b.color IS NULL;

UPDATE menu_nodes n SET icon = v.icon
FROM boards b
JOIN (VALUES ('video', 'movie'), ('free', 'messages'), ('humor', 'mood-xd'), ('life', 'home'), ('entertainment', 'device-tv'), ('car', 'car'),
             ('pet', 'paw'), ('toon', 'layout-board-split'), ('it', 'cpu'), ('appliance', 'plug'), ('game', 'device-gamepad-2'), ('sports', 'ball-football'),
             ('love', 'hearts'), ('job', 'briefcase'), ('issue', 'news'), ('frontback', 'barbell'), ('anonymous', 'mask'), ('ai', 'brain'),
             ('robot', 'robot'), ('verify', 'help-circle'), ('team', 'users-group'), ('tip', 'bulb'), ('lecture', 'school'),
             ('hotdeal', 'rosette-discount'), ('market', 'building-store')) AS v(slug, icon) ON v.slug = b.slug
WHERE n.set_key = 'main' AND n.kind = 'ITEM' AND n.target_type = 'BOARD' AND n.target_id = b.id::text AND n.icon IS NULL;
