package com.community.captcha;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * irobit.captcha.* — 비회원 글·댓글의 자동입력 방지 설정(docs/features/guest-captcha-contract.md).
 *
 * @param provider        검증 방식 — {@link Provider#POW}(기본) · {@link Provider#TURNSTILE}(명시했을 때만) · {@link Provider#NONE}(검증 안 함, 시험용)
 * @param turnstileSecret Cloudflare Turnstile 비밀키(환경 변수 {@code TURNSTILE_SECRET_KEY}) — {@code provider: TURNSTILE} 일 때만 쓴다. 로그·응답에 싣지 않는다
 * @param pow             작업 증명(ALTCHA v1) 설정
 * @param text            보이는 글자 그림 + 입력(docs/features/guest-text-captcha-contract.md)
 */
@ConfigurationProperties(prefix = "irobit.captcha")
public record CaptchaProperties(Provider provider, String turnstileSecret, Pow pow, Text text) {

    public enum Provider {
        /** 자체 작업 증명(ALTCHA v1, SHA-256) + 함정 칸 + 너무 빠른 제출 거절 */
        POW,
        /** Cloudflare Turnstile(기존 코드 — 화면 위젯은 아직 없다) */
        TURNSTILE,
        /** 검증하지 않는다(시험용) */
        NONE
    }

    public CaptchaProperties {
        provider = provider == null ? Provider.POW : provider;
        pow = pow == null ? new Pow(null, null, null) : pow;
        text = text == null ? new Text(null) : text;
    }

    /**
     * @param maxNumber 문제의 수 범위 {@code [0, maxNumber]} — 클수록 오래 푼다(기본 100,000)
     * @param ttl       문제 유효 시간(기본 10분)
     * @param minSolve  문제를 받고 제출하기까지 최소 시간 — 더 빠르면 거절(기본 3초)
     */
    public record Pow(Long maxNumber, Duration ttl, Duration minSolve) {

        public Pow {
            maxNumber = maxNumber == null ? 100_000L : maxNumber;
            ttl = ttl == null ? Duration.ofMinutes(10) : ttl;
            minSolve = minSolve == null ? Duration.ofSeconds(3) : minSolve;
            if (maxNumber < 1 || maxNumber > 100_000_000L) {
                throw new IllegalArgumentException("irobit.captcha.pow.max-number 는 1 ~ 100,000,000 이어야 합니다. 현재 " + maxNumber);
            }
            if (minSolve.isNegative() || ttl.compareTo(minSolve) <= 0) {
                throw new IllegalArgumentException("irobit.captcha.pow.ttl 은 min-solve 보다 길어야 합니다(min-solve 는 0 이상).");
            }
        }
    }

    /**
     * @param enabled 보이는 글자 확인을 켜는가(기본 true) — 끄면 문제의 {@code text} 가 {@code null} 이고 토큰의 글자를 검증하지 않는다
     */
    public record Text(Boolean enabled) {

        public Text {
            enabled = enabled == null ? Boolean.TRUE : enabled;
        }
    }

    @Override
    public String toString() {
        return "CaptchaProperties[provider=" + provider + ", turnstileSecret=(감춤), pow=" + pow + ", text=" + text + "]";
    }
}
