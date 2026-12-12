-- AI·로봇 메뉴에서 「영상·짤」 항목 빼기(사용자 2026-12-13 「AI·로봇 게시판 목록 메뉴에서 영상·짤은 빼 — 가젯만 유지, 가젯에서 누르면 커뮤니티로 간다」).
-- 주 메뉴(main)에서 부모 폴더가 「AI·로봇」이고 /boards/video 로 가는 PATH 항목만 지운다. 연구소 페이지의 영상·짤 가젯은 그대로.
DELETE FROM menu_nodes n
USING menu_nodes p
WHERE p.id = n.parent_id
  AND n.set_key = 'main' AND n.kind = 'ITEM' AND n.target_type = 'PATH'
  AND n.settings ->> 'path' = '/boards/video'
  AND p.label LIKE '%AI·로봇%';
