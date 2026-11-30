package com.community.captcha;

import static org.assertj.core.api.Assertions.assertThat;

import com.community.captcha.dto.response.CaptchaChallengeResponse;
import com.community.zconfiguration.crypto.Digests;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 작업 증명 검증 1~7단계(docs/features/guest-captcha-contract.md) — 순수 로직(DB 없음, 사용 기록은 메모리 가짜). */
class PowCaptchaVerifierTest {

    private static final byte[] KEY = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII);
    private static final long MAX = 500;

    private MutableClock clock;
    private PowCaptchaChallenges challenges;
    private Set<String> used;
    private PowCaptchaVerifier verifier;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-11-30T00:00:00Z"));
        challenges = new PowCaptchaChallenges(KEY, MAX, Duration.ofMinutes(10), clock, new SecureRandom());
        used = new HashSet<>();
        verifier = new PowCaptchaVerifier(challenges, Duration.ofSeconds(3), (challenge, expiresAt) -> used.add(challenge), clock);
    }

    @Test
    void 푼_토큰은_한_번만_통과한다() {
        String token = token(solve(challenges.issue()), "");
        clock.advance(Duration.ofSeconds(4));
        assertThat(verifier.check(token)).isNull();
        assertThat(verifier.check(token)).isEqualTo(PowCaptchaVerifier.Rejection.REUSED);
    }

    @Test
    void 해석_못_하는_토큰은_거절() {
        assertThat(verifier.check("not-base64!!")).isEqualTo(PowCaptchaVerifier.Rejection.MALFORMED);
        assertThat(verifier.check(b64("{\"algorithm\":\"SHA-256\"}"))).isEqualTo(PowCaptchaVerifier.Rejection.MALFORMED);
        assertThat(verifier.check("x".repeat(PowCaptchaVerifier.TOKEN_MAX + 1))).isEqualTo(PowCaptchaVerifier.Rejection.MALFORMED);
    }

    @Test
    void 알고리즘이_다르면_거절() {
        Solved s = solve(challenges.issue());
        clock.advance(Duration.ofSeconds(4));
        assertThat(verifier.check(token("SHA-1", s.c.challenge(), s.number, s.c.salt(), s.c.signature(), ""))).isEqualTo(PowCaptchaVerifier.Rejection.ALGORITHM);
    }

    @Test
    void 서명이_다르면_거절() {
        Solved s = solve(challenges.issue());
        clock.advance(Duration.ofSeconds(4));
        String forged = new PowCaptchaChallenges("ffffffffffffffffffffffffffffffff".getBytes(StandardCharsets.US_ASCII), MAX, Duration.ofMinutes(10), clock, new SecureRandom())
                .sign(s.c.challenge());
        assertThat(verifier.check(token("SHA-256", s.c.challenge(), s.number, s.c.salt(), forged, ""))).isEqualTo(PowCaptchaVerifier.Rejection.SIGNATURE);
    }

    @Test
    void 답이_틀리면_거절() {
        Solved s = solve(challenges.issue());
        clock.advance(Duration.ofSeconds(4));
        long wrong = s.number == 0 ? 1 : s.number - 1;
        assertThat(verifier.check(token("SHA-256", s.c.challenge(), wrong, s.c.salt(), s.c.signature(), ""))).isEqualTo(PowCaptchaVerifier.Rejection.SOLUTION);
    }

    @Test
    void salt_를_고치면_답이_맞지_않아_거절() {
        Solved s = solve(challenges.issue());
        clock.advance(Duration.ofSeconds(4));
        String longer = s.c.salt().replaceFirst("expires=\\d+", "expires=9999999999");
        assertThat(verifier.check(token("SHA-256", s.c.challenge(), s.number, longer, s.c.signature(), ""))).isEqualTo(PowCaptchaVerifier.Rejection.SOLUTION);
    }

    @Test
    void 만료가_지나면_거절() {
        String token = token(solve(challenges.issue()), "");
        clock.advance(Duration.ofMinutes(10).plusSeconds(1));
        assertThat(verifier.check(token)).isEqualTo(PowCaptchaVerifier.Rejection.EXPIRED);
    }

    @Test
    void 삼초보다_빨리_내면_거절() {
        String token = token(solve(challenges.issue()), "");
        clock.advance(Duration.ofMillis(2_999));
        assertThat(verifier.check(token)).isEqualTo(PowCaptchaVerifier.Rejection.TOO_FAST);
        clock.advance(Duration.ofMillis(1));
        assertThat(verifier.check(token)).isNull();
    }

    @Test
    void 함정_칸에_값이_있으면_거절하고_사용_기록도_남기지_않는다() {
        Solved s = solve(challenges.issue());
        clock.advance(Duration.ofSeconds(4));
        assertThat(verifier.check(token(s, "http://spam.example"))).isEqualTo(PowCaptchaVerifier.Rejection.HONEYPOT);
        assertThat(used).isEmpty();
    }

    @Test
    void 사용_기록_저장이_실패하면_거절() {
        PowCaptchaVerifier failing = new PowCaptchaVerifier(challenges, Duration.ofSeconds(3), (challenge, expiresAt) -> {
            throw new IllegalStateException("db down");
        }, clock);
        String token = token(solve(challenges.issue()), "");
        clock.advance(Duration.ofSeconds(4));
        assertThat(failing.check(token)).isEqualTo(PowCaptchaVerifier.Rejection.STORE_FAILED);
        assertThat(failing.verify(token, null)).isFalse();
    }

    @Test
    void 문제_모양은_계약대로다() {
        CaptchaChallengeResponse c = challenges.issue();
        assertThat(c.algorithm()).isEqualTo("SHA-256");
        assertThat(c.maxnumber()).isEqualTo(MAX);
        assertThat(c.challenge()).matches("[0-9a-f]{64}");
        assertThat(c.signature()).matches("[0-9a-f]{64}");
        long now = clock.instant().getEpochSecond();
        assertThat(c.salt()).matches("[0-9a-f]{24}\\?expires=" + (now + 600) + "&issued=" + clock.instant().toEpochMilli());
    }

    // --- 도우미 ---

    private record Solved(CaptchaChallengeResponse c, long number) {
    }

    /** 화면이 하는 일 — 0 부터 maxnumber 까지 SHA-256(salt + n) 이 challenge 와 같은 n 을 찾는다 */
    private static Solved solve(CaptchaChallengeResponse c) {
        for (long n = 0; n <= c.maxnumber(); n++) {
            if (Digests.sha256Hex(c.salt() + n).equals(c.challenge())) {
                return new Solved(c, n);
            }
        }
        throw new AssertionError("답을 찾지 못했다");
    }

    private static String token(Solved s, String hp) {
        return token(s.c.algorithm(), s.c.challenge(), s.number, s.c.salt(), s.c.signature(), hp);
    }

    private static String token(String algorithm, String challenge, long number, String salt, String signature, String hp) {
        return b64("{\"algorithm\":\"" + algorithm + "\",\"challenge\":\"" + challenge + "\",\"number\":" + number + ",\"salt\":\"" + salt
                + "\",\"signature\":\"" + signature + "\",\"hp\":\"" + hp + "\"}");
    }

    private static String b64(String json) {
        return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    private static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
