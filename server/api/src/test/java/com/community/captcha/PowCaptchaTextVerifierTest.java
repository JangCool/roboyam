package com.community.captcha;

import static org.assertj.core.api.Assertions.assertThat;

import com.community.captcha.dto.response.CaptchaChallengeResponse;
import com.community.zconfiguration.crypto.Digests;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 보이는 글자 확인(docs/features/guest-text-captcha-contract.md 「API」) — 순수 로직(DB 없음, 사용 기록은 메모리 가짜). */
class PowCaptchaTextVerifierTest {

    private static final byte[] KEY = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII);
    private static final long MAX = 300;

    private Instant now;
    private PowCaptchaChallenges challenges;
    private Set<String> used;
    private PowCaptchaVerifier verifier;

    @BeforeEach
    void setUp() {
        now = Instant.parse("2026-12-02T00:00:00Z");
        Clock issueClock = Clock.fixed(now, ZoneOffset.UTC);
        challenges = new PowCaptchaChallenges(KEY, MAX, Duration.ofMinutes(10), issueClock, new SecureRandom(), new CaptchaTextImages());
        used = new HashSet<>();
        verifier = new PowCaptchaVerifier(challenges, Duration.ofSeconds(3), (challenge, expiresAt) -> used.add(challenge),
                Clock.fixed(now.plusSeconds(5), ZoneOffset.UTC));
    }

    @Test
    void 문제에_글자_그림과_hash_가_실린다() {
        CaptchaChallengeResponse c = challenges.issue();
        assertThat(c.text()).isNotNull();
        assertThat(c.text().image()).startsWith("data:image/png;base64,");
        byte[] png = Base64.getDecoder().decode(c.text().image().substring("data:image/png;base64,".length()));
        assertThat(png).startsWith((byte) 0x89, (byte) 'P', (byte) 'N', (byte) 'G');
        assertThat(c.text().hash()).matches("[0-9a-f]{64}");
    }

    @Test
    void 글자가_맞으면_통과하고_공백_소문자_전각은_정규화한다() {
        Issued a = issue();
        assertThat(verifier.outcome(token(a, a.answer), null)).isEqualTo(CaptchaVerifier.Outcome.PASSED);

        Issued b = issue();
        String messy = " " + b.answer.substring(0, 2).toLowerCase() + " " + toFullWidth(b.answer.substring(2)) + "\t";
        assertThat(verifier.outcome(token(b, messy), null)).isEqualTo(CaptchaVerifier.Outcome.PASSED);
    }

    @Test
    void 글자만_틀리면_TEXT_MISMATCH_이고_그_문제는_이미_썼다() {
        Issued a = issue();
        String wrong = a.answer.charAt(0) == 'A' ? "B" + a.answer.substring(1) : "A" + a.answer.substring(1);
        assertThat(verifier.outcome(token(a, wrong), null)).isEqualTo(CaptchaVerifier.Outcome.TEXT_MISMATCH);
        assertThat(verifier.verify(token(a, a.answer), null)).isFalse(); // 같은 문제로 다시 맞혀 볼 수 없다(한 번만)
        assertThat(verifier.check(token(a, a.answer))).isEqualTo(PowCaptchaVerifier.Rejection.REUSED);
    }

    @Test
    void 빈_글자도_TEXT_MISMATCH() {
        assertThat(verifier.outcome(token(issue(), "  "), null)).isEqualTo(CaptchaVerifier.Outcome.TEXT_MISMATCH);
    }

    @Test
    void 글자_칸이_없으면_일반_거절이고_사용_기록도_남기지_않는다() {
        Issued a = issue();
        String noText = b64("{\"algorithm\":\"SHA-256\",\"challenge\":\"" + a.c.challenge() + "\",\"number\":" + a.number + ",\"salt\":\"" + a.c.salt()
                + "\",\"signature\":\"" + a.c.signature() + "\",\"hp\":\"\"}");
        assertThat(verifier.check(noText)).isEqualTo(PowCaptchaVerifier.Rejection.MALFORMED);
        assertThat(verifier.outcome(noText, null)).isEqualTo(CaptchaVerifier.Outcome.REJECTED);
        assertThat(used).isEmpty();
    }

    @Test
    void 다른_문제의_글자_hash_를_옮겨_쓰면_틀림() {
        Issued a = issue();
        Issued b = issue();
        // b 의 정답·hash 를 a 문제에 붙인다 — hash 는 salt 에 묶여 있어 맞지 않는다
        String swapped = token(a.c, a.number, b.c.text().hash(), b.answer);
        assertThat(verifier.outcome(swapped, null)).isEqualTo(CaptchaVerifier.Outcome.TEXT_MISMATCH);
    }

    @Test
    void 함정_칸이_차_있으면_글자가_맞아도_일반_거절() {
        Issued a = issue();
        String t = b64("{\"algorithm\":\"SHA-256\",\"challenge\":\"" + a.c.challenge() + "\",\"number\":" + a.number + ",\"salt\":\"" + a.c.salt()
                + "\",\"signature\":\"" + a.c.signature() + "\",\"hp\":\"x\",\"text\":\"" + a.answer + "\",\"textHash\":\"" + a.c.text().hash() + "\"}");
        assertThat(verifier.outcome(t, null)).isEqualTo(CaptchaVerifier.Outcome.REJECTED);
    }

    @Test
    void 글자_확인이_꺼지면_text_는_null_이고_글자_칸이_없어도_통과() {
        PowCaptchaChallenges off = new PowCaptchaChallenges(KEY, MAX, Duration.ofMinutes(10), Clock.fixed(now, ZoneOffset.UTC), new SecureRandom());
        PowCaptchaVerifier offVerifier = new PowCaptchaVerifier(off, Duration.ofSeconds(3), (challenge, expiresAt) -> true, Clock.fixed(now.plusSeconds(5), ZoneOffset.UTC));
        CaptchaChallengeResponse c = off.issue();
        assertThat(c.text()).isNull();
        long n = solve(c);
        String t = b64("{\"algorithm\":\"SHA-256\",\"challenge\":\"" + c.challenge() + "\",\"number\":" + n + ",\"salt\":\"" + c.salt()
                + "\",\"signature\":\"" + c.signature() + "\",\"hp\":\"\"}");
        assertThat(offVerifier.outcome(t, null)).isEqualTo(CaptchaVerifier.Outcome.PASSED);
    }

    // --- 도우미 ---

    /** 낸 문제 + 그 문제의 작업 증명 답 + 글자 정답 */
    private record Issued(CaptchaChallengeResponse c, long number, String answer) {
    }

    /** 같은 키로 문제를 내되 그림을 만든 정답을 가로챈다(hash 는 거꾸로 풀 수 없다) */
    private Issued issue() {
        AnswerCapturingImages images = new AnswerCapturingImages();
        PowCaptchaChallenges capturing = new PowCaptchaChallenges(KEY, MAX, Duration.ofMinutes(10), Clock.fixed(now, ZoneOffset.UTC), new SecureRandom(), images);
        CaptchaChallengeResponse c = capturing.issue();
        return new Issued(c, solve(c), images.last);
    }

    private static final class AnswerCapturingImages extends CaptchaTextImages {

        private String last;

        @Override
        public TextImage create(SecureRandom secure) {
            TextImage image = super.create(secure);
            last = image.answer();
            return image;
        }
    }

    private static long solve(CaptchaChallengeResponse c) {
        for (long n = 0; n <= c.maxnumber(); n++) {
            if (Digests.sha256Hex(c.salt() + n).equals(c.challenge())) {
                return n;
            }
        }
        throw new AssertionError("답을 찾지 못했다");
    }

    private static String token(Issued i, String text) {
        return token(i.c, i.number, i.c.text().hash(), text);
    }

    private static String token(CaptchaChallengeResponse c, long number, String textHash, String text) {
        return b64("{\"algorithm\":\"SHA-256\",\"challenge\":\"" + c.challenge() + "\",\"number\":" + number + ",\"salt\":\"" + c.salt()
                + "\",\"signature\":\"" + c.signature() + "\",\"hp\":\"\",\"text\":\"" + text.replace("\t", "\\t") + "\",\"textHash\":\"" + textHash + "\"}");
    }

    private static String toFullWidth(String s) {
        StringBuilder b = new StringBuilder();
        s.chars().forEach(ch -> b.append((char) (ch + 0xFEE0)));
        return b.toString();
    }

    private static String b64(String json) {
        return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
}
