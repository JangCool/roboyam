package com.community.captcha.controller;

import com.community.captcha.PowCaptchaChallenges;
import com.community.captcha.dto.response.CaptchaChallengeResponse;
import com.community.zconfiguration.response.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 자동입력 방지 문제(docs/features/guest-captcha-contract.md) — 비회원·회원 모두 받는다({@code SecurityConfig} 공개 GET, 공개 사이트 서버(api)에만 있는 주소).
 *
 * <ul>
 *   <li>{@code GET /api/captcha/challenge} → {@code { algorithm: "SHA-256", challenge, maxnumber, salt, signature, text: null | { image, hash } }} — 화면이 Web Worker 에서 풀어
 *       쓰기 요청의 {@code guest.captchaToken} 으로 보낸다. 매번 새 문제라 {@code Cache-Control: no-store}.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/captcha")
public class CaptchaController {

    private final PowCaptchaChallenges challenges;

    public CaptchaController(PowCaptchaChallenges challenges) {
        this.challenges = challenges;
    }

    @GetMapping("/challenge")
    public ResponseEntity<ApiResponse<CaptchaChallengeResponse>> challenge() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(challenges.issue()));
    }
}
