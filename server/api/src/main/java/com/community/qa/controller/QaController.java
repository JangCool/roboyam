package com.community.qa.controller;

import com.community.auth.dto.AuthUser;
import com.community.qa.dto.request.QaPickRequest;
import com.community.qa.dto.request.QaVoteRequest;
import com.community.qa.dto.response.PostQaView;
import com.community.qa.service.QaService;
import com.community.zconfiguration.response.ApiResponse;
import com.community.zconfiguration.web.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 질문·답변 질문 칸(ai-robot-lab-contract 「질문·답변」). 접근 규칙은 {@code SecurityConfig}: 읽기({@code /api/posts/**} GET)는 로그인 없이, 채택·「해 봤더니」는 로그인 필요(없으면 401) + CSRF.
 * 응답은 모두 바뀐 질문 칸이고 {@code Cache-Control: no-store}(보는 사람마다 다른 칸 — {@code canPick}·{@code myVote}).
 */
@RestController
public class QaController {

    private final QaService qa;
    private final ClientIpResolver ipResolver;

    public QaController(QaService qa, ClientIpResolver ipResolver) {
        this.qa = qa;
        this.ipResolver = ipResolver;
    }

    /** 질문 칸 — 404 {@code POST_NOT_FOUND} · {@code QA_NOT_FOUND}(질문 글 아님), 403 {@code POST_HIDDEN} 등 글 보기와 같은 오류 */
    @GetMapping("/api/posts/{id}/qa")
    public ResponseEntity<ApiResponse<PostQaView>> view(@PathVariable String id, Authentication authentication, HttpServletRequest request) {
        return ok(qa.view(id, userId(authentication), ipResolver.resolve(request)));
    }

    /**
     * 채택(처음 고르기 · 24시간 안 한 번 바꾸기) — 400 {@code VALIDATION}(commentId) · 403 {@code QA_PICK_FORBIDDEN} · 404 {@code COMMENT_NOT_FOUND}·{@code QA_NOT_FOUND} ·
     * 409 {@code QA_PICK_UNAVAILABLE}·{@code QA_PICK_OWN}·{@code QA_PICK_LOCKED}
     */
    @PutMapping("/api/posts/{id}/qa/pick")
    public ResponseEntity<ApiResponse<PostQaView>> pick(@PathVariable String id, @RequestBody(required = false) QaPickRequest body, Authentication authentication,
                                                        HttpServletRequest request) {
        return ok(qa.pick(id, body == null ? null : body.commentId(), userId(authentication), ipResolver.resolve(request)));
    }

    /** 채택 취소(24시간 안 한 번) — 403 {@code QA_PICK_FORBIDDEN} · 404 {@code QA_NOT_FOUND} · 409 {@code QA_NOT_PICKED}·{@code QA_PICK_LOCKED} */
    @DeleteMapping("/api/posts/{id}/qa/pick")
    public ResponseEntity<ApiResponse<PostQaView>> unpick(@PathVariable String id, Authentication authentication, HttpServletRequest request) {
        return ok(qa.unpick(id, userId(authentication), ipResolver.resolve(request)));
    }

    /** 「해 봤더니」 됐어요 · 안 됐어요(AI 첫 답에만, 한 사람 한 표 — 바꾸기) — 400 {@code VALIDATION}(value) · 404 {@code QA_NOT_FOUND} · 409 {@code QA_VOTE_UNAVAILABLE} */
    @PutMapping("/api/posts/{id}/qa/vote")
    public ResponseEntity<ApiResponse<PostQaView>> vote(@PathVariable String id, @RequestBody(required = false) QaVoteRequest body, Authentication authentication,
                                                        HttpServletRequest request) {
        return ok(qa.vote(id, body == null ? null : body.value(), userId(authentication), ipResolver.resolve(request)));
    }

    /** 내 표 취소(없으면 그대로) — 404 {@code QA_NOT_FOUND} · 409 {@code QA_VOTE_UNAVAILABLE} */
    @DeleteMapping("/api/posts/{id}/qa/vote")
    public ResponseEntity<ApiResponse<PostQaView>> unvote(@PathVariable String id, Authentication authentication, HttpServletRequest request) {
        return ok(qa.unvote(id, userId(authentication), ipResolver.resolve(request)));
    }

    private static ResponseEntity<ApiResponse<PostQaView>> ok(PostQaView view) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(view));
    }

    private static Long userId(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof AuthUser principal ? principal.id() : null;
    }
}
