package com.community.boardfavorite.service;

import com.community.menu.dto.response.MenuBoardView;
import com.community.menu.dto.response.MenuGroupNodeView;
import com.community.menu.dto.response.MenuItemNodeView;
import com.community.menu.dto.response.MenuNodeView;
import com.community.menu.dto.response.MenuResponse;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 게시판 즐겨찾기의 규칙(board-favorites-contract 「API」) — 보는 사람 기준으로 이미 걸러진 공개 메뉴 트리({@code GET /api/menu?set=main} 과 같은 {@link MenuResponse})를 받아 계산한다.
 *
 * <ul>
 *   <li><b>담을 수 있는 게시판</b>({@link #visibleBoards}) = 그 트리에 보이는 게시판 항목 전부(모든 그룹·깊이, 바로가기 포함 — 같은 게시판은 한 번).</li>
 *   <li><b>기본 목록</b>({@link #defaults}) = 기본 즐겨찾기 그룹(사이트 테마 메뉴 설정 {@code barGroupIds})의 게시판 항목을 메뉴 차례(깊이 우선)대로, 같은 게시판은 한 번,
 *       최대 {@value #MAX}개. 고른 그룹이 비었거나 그 사람의 트리에 없는 그룹뿐이면 <b>첫 최상위 그룹 하나</b> — user-web {@code UtilMenu.split} 의 상단 막대 그룹 고르기와 같은 규칙.</li>
 * </ul>
 */
public final class BoardFavoriteRules {

    /** 회원당 즐겨찾기 한도(user-web {@code BOARD_FAVORITES_MAX}) */
    public static final int MAX = 20;

    private BoardFavoriteRules() {
    }

    /** 그 사람이 담을 수 있는 게시판 — 게시판 ID → slug(트리 차례) */
    public static Map<Long, String> visibleBoards(MenuResponse menu) {
        Map<Long, String> out = new LinkedHashMap<>();
        if (menu != null) {
            collect(menu.nodes(), board -> out.putIfAbsent(Long.parseLong(board.id()), board.slug()));
        }
        return out;
    }

    /** 기본 목록 — 게시판 ID(메뉴 차례, 최대 {@value #MAX}개) */
    public static List<Long> defaults(MenuResponse menu, List<String> barGroupIds) {
        if (menu == null) {
            return List.of();
        }
        List<MenuGroupNodeView> groups = new ArrayList<>();
        for (MenuNodeView node : menu.nodes()) {
            if (node instanceof MenuGroupNodeView group) {
                groups.add(group);
            }
        }
        Set<String> wanted = barGroupIds == null ? Set.of() : new HashSet<>(barGroupIds);
        List<MenuGroupNodeView> picked = groups.stream().filter(group -> wanted.contains(group.id())).toList();
        if (picked.isEmpty()) {
            picked = groups.isEmpty() ? List.of() : List.of(groups.getFirst());
        }
        Set<Long> out = new LinkedHashSet<>();
        for (MenuGroupNodeView group : picked) {
            collect(group.children(), board -> {
                if (out.size() < MAX) {
                    out.add(Long.parseLong(board.id()));
                }
            });
        }
        return List.copyOf(out);
    }

    private static void collect(List<MenuNodeView> nodes, java.util.function.Consumer<MenuBoardView> sink) {
        for (MenuNodeView node : nodes) {
            if (node instanceof MenuItemNodeView item) {
                if ("BOARD".equals(item.type()) && item.board() != null) {
                    sink.accept(item.board());
                }
            } else if (node instanceof MenuGroupNodeView group) {
                collect(group.children(), sink);
            }
        }
    }
}
