package com.community.captcha.dto.response;

/**
 * 자동입력 방지 문제(ALTCHA v1 — {@code GET /api/captcha/challenge} 의 {@code data}). 칸 이름은 ALTCHA 규격 그대로({@code maxnumber} 소문자).
 *
 * @param algorithm 늘 {@code "SHA-256"}
 * @param challenge hex(SHA-256(salt + number)) — 화면이 {@code [0, maxnumber]} 에서 {@code number} 를 찾는다
 * @param maxnumber 찾을 수의 최댓값
 * @param salt      {@code <무작위 hex 24자>?expires=<유닉스 초>&issued=<유닉스 밀리초>}
 * @param signature hex(HMAC-SHA256(서버 키, challenge)) — 토큰에 그대로 돌려보낸다
 */
public record CaptchaChallengeResponse(String algorithm, String challenge, long maxnumber, String salt, String signature) {
}
