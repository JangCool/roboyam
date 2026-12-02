package com.community.captcha;

import com.community.captcha.dto.response.CaptchaChallengeResponse;
import com.community.zconfiguration.crypto.Digests;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 작업 증명 문제 내기(ALTCHA v1, SHA-256 — docs/features/guest-captcha-contract.md 「API」). 서명 키는 데이터 키에서 파생한 값이라 API 서버 여러 대가 같다.
 *
 * <ul>
 *   <li>{@code salt} = {@code <무작위 hex 24자>?expires=<유닉스 초>&issued=<유닉스 밀리초>} — 만료·발급 시각을 salt 에 싣는다(서명이 덮어 고칠 수 없다).</li>
 *   <li>{@code challenge} = hex(SHA-256(salt + number)) — {@code number} 는 {@code [0, maxnumber]} 에서 무작위.</li>
 *   <li>{@code signature} = hex(HMAC-SHA256(키, challenge)).</li>
 *   <li>{@code text}(글자 확인이 켜졌을 때 — docs/features/guest-text-captcha-contract.md) = 글자 그림 + hex(HMAC-SHA256(키, {@code "text:" + salt + ":" + 정답})).
 *       salt 는 서명으로 묶여 있어 다른 문제의 글자 hash 를 옮겨 쓸 수 없다.</li>
 * </ul>
 * 서버는 문제를 저장하지 않는다 — 검증({@link PowCaptchaVerifier})이 서명·salt 로 모두 다시 확인한다.
 */
public class PowCaptchaChallenges {

    public static final String ALGORITHM = "SHA-256";
    private static final String HMAC = "HmacSHA256";
    private static final HexFormat HEX = HexFormat.of();
    private static final String PNG_DATA_URI = "data:image/png;base64,";

    private final byte[] key;
    private final long maxNumber;
    private final Duration ttl;
    private final Clock clock;
    private final SecureRandom random;
    /** 글자 그림 — null 이면 글자 확인을 끈다 */
    private final CaptchaTextImages textImages;

    /** 글자 확인 없이(작업 증명만) */
    public PowCaptchaChallenges(byte[] key, long maxNumber, Duration ttl, Clock clock, SecureRandom random) {
        this(key, maxNumber, ttl, clock, random, null);
    }

    /** @param textImages 글자 그림(null 이면 글자 확인을 끈다 — 응답 {@code text: null}, 검증하지 않음) */
    public PowCaptchaChallenges(byte[] key, long maxNumber, Duration ttl, Clock clock, SecureRandom random, CaptchaTextImages textImages) {
        if (key == null || key.length < 16) {
            throw new IllegalArgumentException("자동입력 방지 서명 키는 16바이트 이상이어야 한다");
        }
        this.key = key.clone();
        this.maxNumber = maxNumber;
        this.ttl = ttl;
        this.clock = clock;
        this.random = random;
        this.textImages = textImages;
    }

    /** 새 문제를 낸다 — {@code GET /api/captcha/challenge} 의 {@code data} */
    public CaptchaChallengeResponse issue() {
        Instant now = clock.instant();
        byte[] nonce = new byte[12];
        random.nextBytes(nonce);
        String salt = HEX.formatHex(nonce) + "?expires=" + now.plus(ttl).getEpochSecond() + "&issued=" + now.toEpochMilli();
        long number = random.nextLong(maxNumber + 1);
        String challenge = Digests.sha256Hex(salt + number);
        CaptchaChallengeResponse.Text text = null;
        if (textImages != null) {
            CaptchaTextImages.TextImage image = textImages.create(random);
            text = new CaptchaChallengeResponse.Text(PNG_DATA_URI + Base64.getEncoder().encodeToString(image.png()), textHash(salt, image.answer()));
        }
        return new CaptchaChallengeResponse(ALGORITHM, challenge, maxNumber, salt, sign(challenge), text);
    }

    /** 글자 확인이 켜졌는가 — 켜졌으면 검증이 토큰의 {@code text}·{@code textHash} 를 요구한다 */
    public boolean textEnabled() {
        return textImages != null;
    }

    /** hex(HMAC-SHA256(키, challenge)) */
    String sign(String challenge) {
        return hmacHex(challenge);
    }

    /** hex(HMAC-SHA256(키, "text:" + salt + ":" + answer)) — answer 는 정규화(공백 없음·대문자)된 값 */
    String textHash(String salt, String answer) {
        return hmacHex("text:" + salt + ":" + answer);
    }

    private String hmacHex(String message) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(new SecretKeySpec(key, HMAC));
            return HEX.formatHex(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 을 쓸 수 없다", e); // 모든 JVM 이 갖는 알고리즘이다
        }
    }
}
