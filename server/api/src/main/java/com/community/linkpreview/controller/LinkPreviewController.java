package com.community.linkpreview.controller;

import com.community.auth.dto.AuthUser;
import com.community.linkpreview.dto.response.LinkPreviewView;
import com.community.linkpreview.service.LinkPreviewService;
import com.community.zconfiguration.response.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 편집기 링크 카드 미리보기(docs/features/editor-quick-insert-contract.md 「API」) — 로그인 회원만({@code SecurityConfig} 의 {@code /api/**}, 없으면 401).
 * 외부 페이지를 서버가 대신 받는 요청이라 브라우저 사본을 두지 않는다({@code no-store}).
 */
@RestController
public class LinkPreviewController {

    private final LinkPreviewService service;

    public LinkPreviewController(LinkPreviewService service) {
        this.service = service;
    }

    /** 200 {@code {url,title,description,imageUrl,siteName}} · 400 {@code VALIDATION}({@code fields.url}) · 429 {@code LINK_PREVIEW_TOO_MANY} */
    @GetMapping("/api/link-preview")
    public ResponseEntity<ApiResponse<LinkPreviewView>> preview(@RequestParam(required = false) String url, Authentication authentication) {
        Long userId = authentication != null && authentication.getPrincipal() instanceof AuthUser principal ? principal.id() : null;
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(service.preview(url, userId)));
    }
}
