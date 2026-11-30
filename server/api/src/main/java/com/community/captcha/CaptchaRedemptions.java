package com.community.captcha;

import java.time.Instant;

/** 작업 증명 문제를 한 번만 쓰게 하는 기록 — 구현은 DB 표 {@code captcha_redemptions}(API 서버 여러 대가 같이 본다) */
public interface CaptchaRedemptions {

    /**
     * 이 문제를 썼다고 기록한다.
     *
     * @param challenge 문제(hex 64자)
     * @param expiresAt 문제 만료 시각 — 이 뒤에는 기록을 지워도 된다
     * @return 처음 쓰면 true, 이미 쓴 문제면 false
     */
    boolean redeem(String challenge, Instant expiresAt);
}
