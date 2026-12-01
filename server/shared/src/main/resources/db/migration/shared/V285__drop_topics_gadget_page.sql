-- 핫 로토픽 가젯 페이지(page_key topics, /p/topics) 삭제(사용자 2026-12-02 「페이지 날려. 쓰지 않으니까」 — 메뉴 둘째 줄이 게시판 즐겨찾기로 바뀌어 들어갈 길이 없어졌다).
-- 관리자 화면의 가젯 페이지 지우기(GadgetPageAdminService#delete + MenuBoardLinker#pageDeleted)와 같은 결과:
--   그 페이지를 가리키는 메뉴 항목은 지우고, 폴더는 연결만 비우고(폴더 「핫 로토픽」 자체는 남긴다 — 기본 즐겨찾기 그룹으로 쓴다), 바뀐 메뉴 그룹 버전을 올린다.
--   배치(gadget_page_layouts)·가젯(home_gadgets)은 FK CASCADE 로 함께 지워지고, 그 곳(place = topics)의 하이라이트도 지운다(하이라이트 곳 목록은 남은 가젯 페이지로 만들어져 자동으로 빠진다).
-- 새 설치는 설치 프리셋(irobit.structure.json, 같은 커밋)에서 같은 줄을 뺐다. 페이지가 없거나 시스템 페이지면 아무것도 하지 않는다.
DO $drop_topics$
DECLARE
    v_page bigint;
BEGIN
    SELECT id INTO v_page FROM gadget_pages WHERE page_key = 'topics' AND system_page IS NULL;
    IF v_page IS NULL THEN
        RETURN;
    END IF;

    UPDATE menu_sets SET version = version + 1
     WHERE set_key IN (SELECT DISTINCT set_key FROM menu_nodes WHERE target_type = 'GADGET_PAGE' AND target_id = v_page::text);
    DELETE FROM menu_nodes WHERE kind = 'ITEM' AND target_type = 'GADGET_PAGE' AND target_id = v_page::text;
    UPDATE menu_nodes
       SET target_type = NULL, target_id = NULL, target_key = NULL, settings = NULL, link_click = NULL
     WHERE kind = 'FOLDER' AND target_type = 'GADGET_PAGE' AND target_id = v_page::text;

    DELETE FROM highlights WHERE place = 'topics';
    DELETE FROM gadget_pages WHERE id = v_page;
END
$drop_topics$;
