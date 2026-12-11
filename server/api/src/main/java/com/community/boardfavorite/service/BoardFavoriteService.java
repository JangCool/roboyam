package com.community.boardfavorite.service;

import com.community.boardfavorite.dto.BoardFavoriteTarget;
import com.community.boardfavorite.dto.request.BoardFavoritesReplaceRequest;
import com.community.boardfavorite.dto.response.BoardFavoriteItemResponse;
import com.community.boardfavorite.dto.response.BoardFavoritesResponse;
import com.community.menu.dto.response.MenuItemNodeView;
import com.community.menu.dto.response.MenuResponse;
import com.community.menu.service.MenuLimits;
import com.community.menu.service.PublicMenuService;
import com.community.user.repository.master.UserRepository;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ErrorCode;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * 내 즐겨찾기 {@code GET}·{@code PUT /api/me/board-favorites}(board-favorites-contract 「API」·「메뉴 링크 항목 즐겨찾기」).
 *
 * <ul>
 *   <li>즐겨찾기 하나 = 게시판 또는 공개 메뉴 {@code main} 의 링크 항목(사이트 안 주소 {@code PATH}, 노드 ID 로 기억 — V327). 둘이 한 차례·한 한도({@value BoardFavoriteRules#MAX}개)를 나눈다.</li>
 *   <li>「보이는 것」은 그 회원 기준 공개 메뉴 {@code main}({@link PublicMenuService} — 공개 {@code GET /api/menu} 와 같은 판정·캐시)에 보이는 게시판 항목·링크 항목이다
 *       ({@link BoardFavoriteRules#visibleBoards}·{@link BoardFavoriteRules#visibleLinks}). 응답은 저장 차례에서 보이지 않는 것을 뺀다(줄은 남긴다).</li>
 *   <li>조회: 채운 적 없는 회원(상태 행 없음 — 기능 이전 가입·AI 회원)은 그 사람 기준 기본 목록(게시판만)을 넣고 돌려준다. 동시 요청에도 한 번만({@link BoardFavoriteWriter#seedIfAbsent}).</li>
 *   <li>저장: 차례 전체 교체. 400 {@code VALIDATION} {@code fields.items}(예전 모양 {@code boardIds} 요청이면 {@code fields.boardIds}) — 목록 없음 · {@value BoardFavoriteRules#MAX}개 초과 ·
 *       잘못된 종류·ID · 중복 · 없거나 안 보이는 게시판·링크 항목. 빈 배열은 「모두 뺌」이고 기본 목록으로 다시 채우지 않는다.</li>
 * </ul>
 * 클래스 트랜잭션은 두지 않는다 — 메뉴 조립(읽기)과 줄 쓰기는 각자 짧은 트랜잭션이다.
 */
@Service
public class BoardFavoriteService {

    private static final Pattern ID = Pattern.compile("[0-9]{1,19}");

    private final PublicMenuService menus;
    private final BoardFavoriteDefaults defaults;
    private final BoardFavoriteWriter writer;
    private final UserRepository users;

    public BoardFavoriteService(PublicMenuService menus, BoardFavoriteDefaults defaults, BoardFavoriteWriter writer, UserRepository users) {
        this.menus = menus;
        this.defaults = defaults;
        this.writer = writer;
        this.users = users;
    }

    /** 내 즐겨찾기(차례대로) — 채운 적 없으면 기본 목록을 넣고 돌려준다 */
    public BoardFavoritesResponse mine(long userId) {
        assertMember(userId);
        MenuResponse menu = menus.menu(MenuLimits.MAIN_SET, userId);
        Visible visible = Visible.of(menu);
        if (!writer.filled(userId)) {
            writer.seedIfAbsent(userId, BoardFavoriteRules.defaults(menu, defaults.barGroupIds()));
        }
        return response(writer.targets(userId), visible);
    }

    /** 차례 전체 바꾸기 — 응답은 조회와 같은 모양 */
    public BoardFavoritesResponse replace(long userId, BoardFavoritesReplaceRequest body) {
        assertMember(userId);
        Visible visible = Visible.of(menus.menu(MenuLimits.MAIN_SET, userId));
        List<BoardFavoriteTarget> targets = check(body, visible);
        writer.replace(userId, targets);
        return response(targets, visible);
    }

    /** 그 회원이 담을 수 있는 것 — 게시판 ID → slug, 링크 항목 노드 ID → 항목 */
    private record Visible(Map<Long, String> boards, Map<Long, MenuItemNodeView> links) {

        static Visible of(MenuResponse menu) {
            return new Visible(BoardFavoriteRules.visibleBoards(menu), BoardFavoriteRules.visibleLinks(menu));
        }

        boolean contains(BoardFavoriteTarget target) {
            return target.isBoard() ? boards.containsKey(target.boardId()) : links.containsKey(target.menuNodeId());
        }
    }

    /** 요청이 읽힌 모양 — 오류를 걸 칸과 문구 키 머리 */
    private record Shape(String field, String keyPrefix) {

        static final Shape ITEMS = new Shape("items", "boardFavorite.items.");
        static final Shape LEGACY = new Shape("boardIds", "boardFavorite.boardIds.");

        ValidationException invalid(String reason) {
            return ValidationException.of(field, new MessageRef(keyPrefix + reason));
        }

        ValidationException tooMany() {
            return ValidationException.of(field, new MessageRef(keyPrefix + "max", String.valueOf(BoardFavoriteRules.MAX)));
        }
    }

    /** 요청 검사 — 칸 하나라 처음 걸린 까닭 하나만 */
    private static List<BoardFavoriteTarget> check(BoardFavoritesReplaceRequest body, Visible visible) {
        if (body == null || (body.items() == null && body.boardIds() == null)) {
            throw Shape.ITEMS.invalid("required");
        }
        Shape shape = body.items() != null ? Shape.ITEMS : Shape.LEGACY;
        List<BoardFavoritesReplaceRequest.Item> raw = body.items() != null ? body.items()
                : body.boardIds().stream().map(id -> new BoardFavoritesReplaceRequest.Item(BoardFavoriteItemResponse.KIND_BOARD, id, null)).toList();
        if (raw.size() > BoardFavoriteRules.MAX) {
            throw shape.tooMany();
        }
        List<BoardFavoriteTarget> out = new ArrayList<>(raw.size());
        Set<BoardFavoriteTarget> seen = new HashSet<>();
        for (BoardFavoritesReplaceRequest.Item item : raw) {
            BoardFavoriteTarget target = target(item);
            if (target == null) {
                throw shape.invalid("unavailable");
            }
            if (!seen.add(target)) {
                throw shape.invalid("duplicate");
            }
            out.add(target);
        }
        for (BoardFavoriteTarget target : out) {
            if (!visible.contains(target)) {
                throw shape.invalid("unavailable");
            }
        }
        return out;
    }

    /** 요청 항목 → 가리키는 것(종류·ID 가 틀리면 null) */
    private static BoardFavoriteTarget target(BoardFavoritesReplaceRequest.Item item) {
        if (item == null || item.kind() == null) {
            return null;
        }
        return switch (item.kind()) {
            case BoardFavoriteItemResponse.KIND_BOARD -> {
                Long id = parse(item.boardId());
                yield id == null ? null : BoardFavoriteTarget.board(id);
            }
            case BoardFavoriteItemResponse.KIND_LINK -> {
                Long id = parse(item.menuNodeId());
                yield id == null ? null : BoardFavoriteTarget.link(id);
            }
            default -> null;
        };
    }

    /** 숫자 ID 글자 → long(형식이 틀리거나 범위 밖이면 null) */
    private static Long parse(String id) {
        if (id == null || !ID.matcher(id).matches()) {
            return null;
        }
        try {
            return Long.parseLong(id);
        } catch (NumberFormatException e) {
            return null; // 19자리지만 long 범위 밖
        }
    }

    private static BoardFavoritesResponse response(List<BoardFavoriteTarget> targets, Visible visible) {
        List<BoardFavoriteItemResponse> items = new ArrayList<>();
        for (BoardFavoriteTarget target : targets) {
            if (target.isBoard()) {
                String slug = visible.boards().get(target.boardId());
                if (slug != null) {
                    items.add(BoardFavoriteItemResponse.Board.of(target.boardId(), slug));
                }
            } else {
                MenuItemNodeView link = visible.links().get(target.menuNodeId());
                if (link != null) {
                    items.add(BoardFavoriteItemResponse.Link.of(link.id(), link.label(), link.nameEn(), link.path(), link.matchPrefix(), link.newTab(), link.icon(),
                            link.dotColor()));
                }
            }
        }
        return new BoardFavoritesResponse(List.copyOf(items));
    }

    /** 탈퇴·지운 회원이면 로그인 안 한 것과 같다(401) */
    private void assertMember(long userId) {
        if (users.findById(userId).filter(user -> !user.isGone()).isEmpty()) {
            throw new CommonException(ErrorCode.UNAUTHENTICATED);
        }
    }
}
