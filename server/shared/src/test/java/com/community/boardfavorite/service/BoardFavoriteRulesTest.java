package com.community.boardfavorite.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.community.menu.dto.response.MenuBoardView;
import com.community.menu.dto.response.MenuGroupNodeView;
import com.community.menu.dto.response.MenuItemNodeView;
import com.community.menu.dto.response.MenuNodeView;
import com.community.menu.dto.response.MenuResponse;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 게시판 즐겨찾기 기본 목록·담을 수 있는 게시판(board-favorites-contract 「API」) — 보는 사람 기준으로 걸러진 공개 메뉴 트리에서 계산한다. DB 없이 순수하게 본다.
 */
class BoardFavoriteRulesTest {

    @Test
    void 기본_목록은_고른_그룹의_게시판을_메뉴_차례대로_같은_게시판은_한_번() {
        MenuResponse menu = menu(
                group("10", board("1", "free"), group("11", board("2", "humor")), board("1", "free")),
                group("20", board("3", "news")));

        assertThat(BoardFavoriteRules.defaults(menu, List.of("10"))).containsExactly(1L, 2L);
        assertThat(BoardFavoriteRules.defaults(menu, List.of("20", "10"))).containsExactly(1L, 2L, 3L); // 그룹 차례는 트리 차례
    }

    @Test
    void 고른_그룹이_비었거나_트리에_없으면_첫_최상위_그룹() {
        MenuResponse menu = menu(item("100", "/"), group("10", board("1", "free")), group("20", board("3", "news")));

        assertThat(BoardFavoriteRules.defaults(menu, List.of())).containsExactly(1L);
        assertThat(BoardFavoriteRules.defaults(menu, List.of("999"))).containsExactly(1L);
        assertThat(BoardFavoriteRules.defaults(menu(), List.of())).isEmpty();
    }

    @Test
    void 기본_목록은_최대_20개() {
        List<MenuNodeView> boards = new ArrayList<>();
        for (int i = 1; i <= 25; i++) {
            boards.add(board(String.valueOf(i), "b" + i));
        }
        MenuResponse menu = menu(group("10", boards.toArray(MenuNodeView[]::new)));

        assertThat(BoardFavoriteRules.defaults(menu, List.of("10"))).hasSize(BoardFavoriteRules.MAX).startsWith(1L).endsWith(20L);
    }

    @Test
    void 담을_수_있는_게시판은_트리의_모든_게시판_항목() {
        MenuResponse menu = menu(item("100", "/"), group("10", board("1", "free")), group("20", group("21", board("3", "news"))));

        assertThat(BoardFavoriteRules.visibleBoards(menu)).containsOnlyKeys(1L, 3L).containsEntry(3L, "news");
    }

    private static MenuResponse menu(MenuNodeView... nodes) {
        return new MenuResponse(List.of(nodes), List.of(), "1");
    }

    private static MenuGroupNodeView group(String id, MenuNodeView... children) {
        return MenuGroupNodeView.of(id, "g" + id, null, false, false, "NONE", List.of(children), null, false, null, null);
    }

    private static MenuItemNodeView board(String boardId, String slug) {
        return new MenuItemNodeView("n" + boardId, "ITEM", "BOARD", null, slug, null, "/boards/" + slug, true, false, false,
                new MenuBoardView(boardId, slug, null, false), null, "NONE", false, null, false, null, null, null, null, null);
    }

    private static MenuItemNodeView item(String id, String path) {
        return new MenuItemNodeView(id, "ITEM", "PATH", null, "home", null, path, false, false, false, null, null, "NONE", false, null, false, null, null, null, null, null);
    }
}
