package com.community.irobittalk.controller;

import com.community.auth.dto.AuthUser;
import com.community.irobittalk.dto.request.IrobitTalkSuggestionRequest;
import com.community.irobittalk.dto.response.IrobitTalkSuggestionView;
import com.community.irobittalk.service.IrobitTalkSuggestionService;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ErrorCode;
import com.community.zconfiguration.response.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 「IROBIT 한 줄 토크」 공개 API(irobit-talk-contract).
 * <ul>
 *   <li>{@code POST /api/irobit-talk/suggestions {body, postId?}} — 회원의 질문 제안. 201 {@code {id}} · 400 {@code VALIDATION}(fields.body) · 401 · 429 {@code IROBIT_TALK_SUGGESTION_LIMIT}</li>
 * </ul>
 * 홈 가젯 데이터는 홈 가젯 응답({@code IROBIT_TALK}), 답하기는 기존 댓글 쓰기 API(100자 검사는 서버)다.
 */
@RestController
@RequestMapping("/api/irobit-talk")
public class IrobitTalkController {

    private final IrobitTalkSuggestionService suggestions;

    public IrobitTalkController(IrobitTalkSuggestionService suggestions) {
        this.suggestions = suggestions;
    }

    @PostMapping("/suggestions")
    public ResponseEntity<ApiResponse<IrobitTalkSuggestionView>> suggest(@RequestBody(required = false) IrobitTalkSuggestionRequest body, Authentication authentication) {
        long id = suggestions.suggest(user(authentication), body == null ? null : body.body(), body == null ? null : body.postId());
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(ApiResponse.success(new IrobitTalkSuggestionView(Long.toString(id))));
    }

    private static long user(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof AuthUser principal) {
            return principal.id();
        }
        throw new CommonException(ErrorCode.UNAUTHENTICATED);
    }
}
