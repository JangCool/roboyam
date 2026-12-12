-- 메뉴 그룹(폴더)도 아이콘(menu_nodes.icon)을 가질 수 있게 하고, 상단 그룹 「🤖AI·로봇」의 🤖 를 아이로빗 AI 로봇 아이콘(ai-robot)으로 바꾼다
-- (사용자 2026-12-13 「로봇 이모지 안 어울림 — AI·로봇 아우르는 아이콘, 직접 그린 D2 로 운영 배포」).
-- 칸은 V306 그대로(검사는 서버 MenuItemIcons · MenuTreeValidator). 화면은 그룹 이름 앞 그림 글자 자리에 아이콘을 그린다.
UPDATE menu_nodes
SET icon = 'ai-robot', label = regexp_replace(label, '^🤖\s*', '')
WHERE set_key = 'main' AND kind = 'FOLDER' AND label LIKE '🤖%' AND label LIKE '%AI·로봇%' AND icon IS NULL;
