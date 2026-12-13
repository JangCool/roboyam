package com.community.pioneer.controller;

import com.community.auth.dto.AuthUser;
import com.community.pioneer.dto.response.BoardPioneersView;
import com.community.pioneer.dto.response.MyPioneersView;
import com.community.pioneer.dto.response.PioneerEligibilityView;
import com.community.pioneer.dto.response.PioneerHighlightStartedView;
import com.community.pioneer.dto.response.PioneerHighlightStatusView;
import com.community.pioneer.dto.response.PioneerRecruitingView;
import com.community.pioneer.service.PioneerHighlightService;
import com.community.pioneer.service.PublicPioneerService;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ErrorCode;
import com.community.zconfiguration.response.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 개척자(pioneer-history-contract 「API」) — 게시판 띠 · 줄 서기 안내 · 홈 모집 가젯 · 내 개척자 · 내려놓기 · 글 강조.
 * 표시 방식 바꾸기({@code PUT /api/me/titles/pioneer-display})는 칭호 컨트롤러에 있다.
 */
@RestController
public class PioneerController {

    private final PublicPioneerService pioneers;
    private final PioneerHighlightService highlights;

    public PioneerController(PublicPioneerService pioneers, PioneerHighlightService highlights) {
        this.pioneers = pioneers;
        this.highlights = highlights;
    }

    @GetMapping("/api/boards/{slug}/pioneers")
    public ResponseEntity<ApiResponse<BoardPioneersView>> board(@PathVariable String slug) {
        return noStore(pioneers.board(slug));
    }

    /** 비회원도 부른다(reason GUEST) */
    @GetMapping("/api/boards/{slug}/pioneer-eligibility")
    public ResponseEntity<ApiResponse<PioneerEligibilityView>> eligibility(@PathVariable String slug, Authentication authentication) {
        return noStore(pioneers.eligibility(slug, optionalUserId(authentication)));
    }

    @GetMapping("/api/pioneers/recruiting")
    public ResponseEntity<ApiResponse<PioneerRecruitingView>> recruiting(@RequestParam(required = false) Integer limit) {
        return noStore(pioneers.recruiting(limit));
    }

    @GetMapping("/api/me/pioneers")
    public ResponseEntity<ApiResponse<MyPioneersView>> mine(Authentication authentication) {
        return noStore(pioneers.mine(userId(authentication)));
    }

    @PostMapping("/api/me/pioneers/{entryId}/step-down")
    public ResponseEntity<Void> stepDown(@PathVariable String entryId, Authentication authentication) {
        pioneers.stepDown(userId(authentication), entryId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/posts/{id}/pioneer-highlight")
    public ResponseEntity<ApiResponse<PioneerHighlightStatusView>> highlight(@PathVariable String id, Authentication authentication) {
        return noStore(highlights.status(id, optionalUserId(authentication)));
    }

    @PostMapping("/api/posts/{id}/pioneer-highlight")
    public ResponseEntity<ApiResponse<PioneerHighlightStartedView>> startHighlight(@PathVariable String id, Authentication authentication) {
        return noStore(highlights.start(id, userId(authentication)));
    }

    @DeleteMapping("/api/posts/{id}/pioneer-highlight")
    public ResponseEntity<Void> stopHighlight(@PathVariable String id, Authentication authentication) {
        highlights.stop(id, userId(authentication));
        return ResponseEntity.noContent().build();
    }

    private static Long optionalUserId(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof AuthUser p ? p.id() : null;
    }

    private static long userId(Authentication authentication) {
        if (!(authentication != null && authentication.getPrincipal() instanceof AuthUser principal)) {
            throw new CommonException(ErrorCode.UNAUTHENTICATED);
        }
        return principal.id();
    }

    private static <T> ResponseEntity<ApiResponse<T>> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(body));
    }
}
