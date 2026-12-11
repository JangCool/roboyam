package com.community.boardfavorite.controller;

import com.community.auth.dto.AuthUser;
import com.community.boardfavorite.dto.request.BoardFavoritesReplaceRequest;
import com.community.boardfavorite.dto.response.BoardFavoritesResponse;
import com.community.boardfavorite.service.BoardFavoriteService;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ErrorCode;
import com.community.zconfiguration.response.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 내 게시판 즐겨찾기(board-favorites-contract) — 로그인한 본인 것만(경로·본문에 회원 id 를 받지 않는다). 로그인 필요(401)·CSRF({@code PUT})는 {@code SecurityConfig} 가 건다.
 * 두 요청 모두 {@code { items: [{ kind: 'BOARD', boardId, slug } | { kind: 'LINK', menuNodeId, label, ... }] }}(200, {@code no-store}).
 */
@RestController
@RequestMapping("/api/me/board-favorites")
public class BoardFavoriteController {

    private final BoardFavoriteService service;

    public BoardFavoriteController(BoardFavoriteService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<BoardFavoritesResponse>> mine(Authentication authentication) {
        return noStore(service.mine(userId(authentication)));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<BoardFavoritesResponse>> replace(@RequestBody(required = false) BoardFavoritesReplaceRequest body,
                                                                       Authentication authentication) {
        return noStore(service.replace(userId(authentication), body));
    }

    private static ResponseEntity<ApiResponse<BoardFavoritesResponse>> noStore(BoardFavoritesResponse body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(body));
    }

    private static long userId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof AuthUser principal) {
            return principal.id();
        }
        throw new CommonException(ErrorCode.UNAUTHENTICATED);
    }
}
