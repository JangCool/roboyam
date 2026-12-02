package com.community.captcha;

import com.community.zconfiguration.crypto.Digests;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 작업 증명 토큰 확인(docs/features/guest-captcha-contract.md 검증 1~7단계 + guest-text-captcha-contract.md 글자 확인).
 * 토큰 = base64(JSON {@code {algorithm, challenge, number, salt, signature, hp, text, textHash}}) — {@code text}·{@code textHash} 는 글자 확인이 켜졌을 때만 요구한다.
 *
 * <ol>
 *   <li>해석 실패·알고리즘이 {@code SHA-256} 이 아님(글자 확인이 켜졌는데 {@code text}·{@code textHash} 가 없음 포함) → 거절</li>
 *   <li>HMAC 서명 불일치 → 거절</li>
 *   <li>SHA-256(salt + number) ≠ challenge → 거절</li>
 *   <li>salt 의 {@code expires} 가 지남 → 거절</li>
 *   <li>너무 빠름 — 지금 − salt 의 {@code issued} &lt; {@code min-solve} → 거절</li>
 *   <li>함정 칸 {@code hp} 가 비어 있지 않음 → 거절</li>
 *   <li>한 번만 — {@link CaptchaRedemptions} 에 넣지 못하면(이미 씀) 거절</li>
 *   <li>글자 — 입력에서 공백을 모두 떼고(NFKC·대문자) HMAC 을 다시 만들어 {@code textHash} 와 다르면 {@link Rejection#TEXT}.
 *       한 번만 기록 뒤라 같은 문제로 글자를 여러 번 맞혀 볼 수 없다.</li>
 * </ol>
 * 비교는 상수 시간({@link MessageDigest#isEqual}). 거절 이유는 DEBUG 로그에만 남기고 토큰 값은 남기지 않는다.
 * 부르는 쪽은 글자만 틀린 경우({@link CaptchaVerifier.Outcome#TEXT_MISMATCH})만 따로 알리고 나머지는 모두 같은 400 이다.
 * 기록 저장이 실패하면(DB 오류) 거절한다 — 비회원 쓰기를 막는 쪽이 안전하다.
 */
public class PowCaptchaVerifier implements CaptchaVerifier {

    private static final Logger log = LoggerFactory.getLogger(PowCaptchaVerifier.class);
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    /** 토큰 최대 길이(base64) — 정상 토큰은 400자 안팎 */
    static final int TOKEN_MAX = 2048;
    private static final Pattern SALT = Pattern.compile("[0-9a-f]{24}\\?expires=(\\d{1,12})&issued=(\\d{1,15})");
    private static final Pattern HEX64 = Pattern.compile("[0-9a-f]{64}");

    /** 거절 이유(로그용) */
    enum Rejection {
        MALFORMED, ALGORITHM, SIGNATURE, SOLUTION, EXPIRED, TOO_FAST, HONEYPOT, REUSED, STORE_FAILED, TEXT
    }

    /** 글자 입력 최대 길이(정규화 뒤) — 넘으면 HMAC 을 만들지 않고 틀림 */
    static final int TEXT_MAX = 32;

    private final PowCaptchaChallenges challenges;
    private final Duration minSolve;
    private final CaptchaRedemptions redemptions;
    private final Clock clock;

    public PowCaptchaVerifier(PowCaptchaChallenges challenges, Duration minSolve, CaptchaRedemptions redemptions, Clock clock) {
        this.challenges = challenges;
        this.minSolve = minSolve;
        this.redemptions = redemptions;
        this.clock = clock;
    }

    @Override
    public boolean verify(String token, String remoteIp) {
        return outcome(token, remoteIp) == Outcome.PASSED;
    }

    @Override
    public Outcome outcome(String token, String remoteIp) {
        Rejection rejection = check(token);
        if (rejection == null) {
            return Outcome.PASSED;
        }
        log.debug("자동입력 방지 토큰 거절: {}", rejection);
        return rejection == Rejection.TEXT ? Outcome.TEXT_MISMATCH : Outcome.REJECTED;
    }

    /** @return 통과하면 null, 아니면 거절 이유 */
    Rejection check(String token) {
        // 1. 해석
        if (token == null || token.isBlank() || token.length() > TOKEN_MAX) {
            return Rejection.MALFORMED;
        }
        JsonNode node;
        try {
            byte[] json = Base64.getDecoder().decode(token.strip().replace('-', '+').replace('_', '/'));
            node = MAPPER.readTree(json);
        } catch (RuntimeException e) {
            return Rejection.MALFORMED;
        }
        if (node == null || !node.isObject()) {
            return Rejection.MALFORMED;
        }
        JsonNode algorithmNode = node.get("algorithm");
        JsonNode challengeNode = node.get("challenge");
        JsonNode numberNode = node.get("number");
        JsonNode saltNode = node.get("salt");
        JsonNode signatureNode = node.get("signature");
        JsonNode hpNode = node.get("hp");
        if (!text(algorithmNode) || !text(challengeNode) || !text(saltNode) || !text(signatureNode) || !text(hpNode)
                || numberNode == null || !numberNode.isIntegralNumber() || !numberNode.canConvertToLong() || numberNode.longValue() < 0) {
            return Rejection.MALFORMED;
        }
        boolean textEnabled = challenges.textEnabled();
        JsonNode textNode = node.get("text");
        JsonNode textHashNode = node.get("textHash");
        if (textEnabled && (!text(textNode) || !text(textHashNode) || !HEX64.matcher(textHashNode.asString()).matches())) {
            return Rejection.MALFORMED;
        }
        if (!PowCaptchaChallenges.ALGORITHM.equals(algorithmNode.asString())) {
            return Rejection.ALGORITHM;
        }
        String challenge = challengeNode.asString();
        String salt = saltNode.asString();
        Matcher saltParts = SALT.matcher(salt);
        if (!HEX64.matcher(challenge).matches() || !saltParts.matches()) {
            return Rejection.MALFORMED;
        }
        // 2. 서명
        if (!equal(challenges.sign(challenge), signatureNode.asString())) {
            return Rejection.SIGNATURE;
        }
        // 3. 답
        if (!equal(Digests.sha256Hex(salt + numberNode.longValue()), challenge)) {
            return Rejection.SOLUTION;
        }
        // 4. 만료
        Instant now = clock.instant();
        Instant expiresAt = Instant.ofEpochSecond(Long.parseLong(saltParts.group(1)));
        if (!now.isBefore(expiresAt)) {
            return Rejection.EXPIRED;
        }
        // 5. 너무 빠름(발급 시각이 미래여도 여기서 걸린다)
        long issuedMillis = Long.parseLong(saltParts.group(2));
        if (now.toEpochMilli() - issuedMillis < minSolve.toMillis()) {
            return Rejection.TOO_FAST;
        }
        // 6. 함정 칸
        if (!hpNode.asString().isEmpty()) {
            return Rejection.HONEYPOT;
        }
        // 7. 한 번만
        try {
            if (!redemptions.redeem(challenge, expiresAt)) {
                return Rejection.REUSED;
            }
        } catch (RuntimeException e) {
            log.warn("자동입력 방지 사용 기록을 남기지 못했다: {}", e.getClass().getSimpleName());
            return Rejection.STORE_FAILED;
        }
        // 8. 글자(한 번만 기록 뒤 — 틀려도 이 문제는 이미 썼다)
        if (textEnabled) {
            String answer = normalizeText(textNode.asString());
            if (answer.isEmpty() || answer.length() > TEXT_MAX || !equal(challenges.textHash(salt, answer), textHashNode.asString())) {
                return Rejection.TEXT;
            }
        }
        return null;
    }

    /** 글자 입력 정규화 — NFKC(전각 → 반각) 뒤 공백을 모두 떼고 대문자로 */
    static String normalizeText(String input) {
        String nfkc = Normalizer.normalize(input, Normalizer.Form.NFKC);
        StringBuilder out = new StringBuilder(nfkc.length());
        nfkc.codePoints().filter(cp -> !Character.isWhitespace(cp) && !Character.isSpaceChar(cp)).forEach(out::appendCodePoint);
        return out.toString().toUpperCase(Locale.ROOT);
    }

    private static boolean text(JsonNode node) {
        return node != null && node.isString();
    }

    private static boolean equal(String expected, String actual) {
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
    }
}
