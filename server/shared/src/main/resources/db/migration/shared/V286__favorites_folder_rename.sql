-- 공개 메뉴 폴더 「핫 로토픽」 → 「즐겨찾기」(사용자 2026-12-02 「그럼 즐겨찾기로 이름 바꿔야지」).
-- 이 폴더는 게시판 즐겨찾기의 기본 목록(기본 즐겨찾기 그룹 = 사이트 테마 메뉴 설정 barGroupIds)이라 남기고 이름만 바꾼다(board-favorites-contract). 가젯 페이지는 V285 에서 지웠다.
-- 이름이 설치 기본값 그대로일 때만(운영자가 고친 이름은 그대로). 바꿨으면 main 메뉴 버전을 올린다. 새 설치는 설치 프리셋(irobit.structure.json, 같은 커밋).
DO $favorites_folder$
DECLARE
    v_n int;
BEGIN
    UPDATE menu_nodes SET label = '즐겨찾기', name_en = 'Favorites'
     WHERE set_key = 'main' AND kind = 'FOLDER' AND label = '핫 로토픽';
    GET DIAGNOSTICS v_n = ROW_COUNT;
    IF v_n > 0 THEN
        UPDATE menu_sets SET version = version + 1 WHERE set_key = 'main';
    END IF;
END
$favorites_folder$;
