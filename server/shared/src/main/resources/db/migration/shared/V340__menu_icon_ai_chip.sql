-- AI 게시판 메뉴 아이콘 뇌(brain) → AI 칩(ai-chip)(사용자 2026-12-13 「AI 게시판 아이콘이 너무 뇌 모습이라 이질감 — 컴퓨터 AI 느낌의 아이콘으로」).
-- 칩 틀 안에 「AI」 글자 — IT 게시판의 cpu · 상단 그룹 「AI·로봇」의 ai-robot 과 겹치지 않는다(검사는 서버 MenuItemIcons).
-- V333 이 넣은 brain 그대로인 항목만 바꾼다 — 운영자가 다른 아이콘을 골랐으면 그대로 둔다.
UPDATE menu_nodes n SET icon = 'ai-chip'
FROM boards b
WHERE b.slug = 'ai' AND n.kind = 'ITEM' AND n.target_type = 'BOARD' AND n.target_id = b.id::text AND n.icon = 'brain';
