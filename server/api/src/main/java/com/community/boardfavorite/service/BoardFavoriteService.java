package com.community.boardfavorite.service;

import com.community.boardfavorite.dto.request.BoardFavoritesReplaceRequest;
import com.community.boardfavorite.dto.response.BoardFavoriteItemResponse;
import com.community.boardfavorite.dto.response.BoardFavoritesResponse;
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
 * 내 게시판 즐겨찾기 {@code GET}·{@code PUT /api/me/board-favorites}(board-favorites-contract 「API」).
 *
 * <ul>
 *   <li>「보이는 게시판」은 그 회원 기준 공개 메뉴 {@code main}({@link PublicMenuService} — 공개 {@code GET /api/menu} 와 같은 판정·캐시)에 보이는 게시판 항목이다
 *       ({@link BoardFavoriteRules#visibleBoards}). 응답은 저장 차례에서 보이지 않는 게시판을 뺀다(줄은 남긴다).</li>
 *   <li>조회: 채운 적 없는 회원(상태 행 없음 — 기능 이전 가입·AI 회원)은 그 사람 기준 기본 목록을 넣고 돌려준다. 동시 요청에도 한 번만({@link BoardFavoriteWriter#seedIfAbsent}).</li>
 *   <li>저장: 차례 전체 교체. 400 {@code VALIDATION} {@code fields.boardIds} — 목록 없음 · {@value BoardFavoriteRules#MAX}개 초과 · 잘못된 ID · 중복 · 없거나 안 보이는 게시판.
 *       빈 배열은 「모두 뺌」이고 기본 목록으로 다시 채우지 않는다.</li>
 * </ul>
 * 클래스 트랜잭션은 두지 않는다 — 메뉴 조립(읽기)과 줄 쓰기는 각자 짧은 트랜잭션이다.
 */
@Service
public class BoardFavoriteService {

    private static final Pattern ID = Pattern.compile("[0-9]{1,19}");
    private static final String FIELD = "boardIds";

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
        Map<Long, String> visible = BoardFavoriteRules.visibleBoards(menu);
        if (!writer.filled(userId)) {
            writer.seedIfAbsent(userId, BoardFavoriteRules.defaults(menu, defaults.barGroupIds()));
        }
        return response(writer.boardIds(userId), visible);
    }

    /** 차례 전체 바꾸기 — 응답은 조회와 같은 모양 */
    public BoardFavoritesResponse replace(long userId, BoardFavoritesReplaceRequest body) {
        assertMember(userId);
        Map<Long, String> visible = BoardFavoriteRules.visibleBoards(menus.menu(MenuLimits.MAIN_SET, userId));
        List<Long> boardIds = check(body, visible);
        writer.replace(userId, boardIds);
        return response(boardIds, visible);
    }

    /** 요청 검사 — 칸 하나({@code boardIds})라 처음 걸린 까닭 하나만 */
    private static List<Long> check(BoardFavoritesReplaceRequest body, Map<Long, String> visible) {
        if (body == null || body.boardIds() == null) {
            throw invalid("boardFavorite.boardIds.required");
        }
        List<String> raw = body.boardIds();
        if (raw.size() > BoardFavoriteRules.MAX) {
            throw ValidationException.of(FIELD, new MessageRef("boardFavorite.boardIds.max", String.valueOf(BoardFavoriteRules.MAX)));
        }
        List<Long> out = new ArrayList<>(raw.size());
        Set<Long> seen = new HashSet<>();
        for (String id : raw) {
            Long boardId = parse(id);
            if (boardId == null) {
                throw invalid("boardFavorite.boardIds.unavailable");
            }
            if (!seen.add(boardId)) {
                throw invalid("boardFavorite.boardIds.duplicate");
            }
            out.add(boardId);
        }
        for (Long boardId : out) {
            if (!visible.containsKey(boardId)) {
                throw invalid("boardFavorite.boardIds.unavailable");
            }
        }
        return out;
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

    private static ValidationException invalid(String key) {
        return ValidationException.of(FIELD, new MessageRef(key));
    }

    private static BoardFavoritesResponse response(List<Long> boardIds, Map<Long, String> visible) {
        List<BoardFavoriteItemResponse> items = new ArrayList<>();
        for (Long boardId : boardIds) {
            String slug = visible.get(boardId);
            if (slug != null) {
                items.add(new BoardFavoriteItemResponse(Long.toString(boardId), slug));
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
