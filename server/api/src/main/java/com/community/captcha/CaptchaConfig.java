package com.community.captcha;

import com.community.notification.net.SafeHttpClient;
import com.community.zconfiguration.crypto.DataCipher;
import java.security.SecureRandom;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 자동입력 방지 구현 고르기(docs/features/guest-captcha-contract.md) — {@code irobit.captcha.provider}:
 * <ul>
 *   <li>{@code POW}(기본) — 자체 작업 증명({@link PowCaptchaVerifier}). 서명 키는 데이터 키({@code IROBIT_DATA_KEY})에서 「captcha」 용도로 파생한다
 *       (새 환경 변수 없음, API 서버 여러 대가 같은 키). 데이터 키가 없으면 이 서버만 아는 무작위 키로 돌고 기동 로그에 경고한다 — 서버가 여럿이면 다른 서버가 낸 문제는 거절된다.</li>
 *   <li>{@code TURNSTILE} — 명시했을 때만 Cloudflare Turnstile(기존 코드). 비밀키가 없으면 검증하지 않고 경고한다. 비밀키만 있고 provider 를 안 정하면 POW 다(화면이 POW 만 안다).</li>
 *   <li>{@code NONE} — 검증하지 않는다(시험용, 경고).</li>
 * </ul>
 * 문제 내기({@link PowCaptchaChallenges}, {@code GET /api/captcha/challenge})는 방식과 상관없이 늘 있다 — POW 가 아닐 때 받은 토큰은 검증하지 않을 뿐이다.
 */
@Configuration
public class CaptchaConfig {

    private static final Logger log = LoggerFactory.getLogger(CaptchaConfig.class);
    /** 데이터 키에서 서명 키를 파생할 때의 용도 이름 — 바꾸면 발급된 문제가 모두 무효가 된다 */
    static final String KEY_LABEL = "irobit-captcha-v1";

    @Bean
    public PowCaptchaChallenges powCaptchaChallenges(CaptchaProperties props, DataCipher dataCipher) {
        byte[] key = dataCipher.deriveKey(KEY_LABEL).orElseGet(() -> {
            log.warn("데이터 키(IROBIT_DATA_KEY)가 없어 자동입력 방지 문제를 이 서버만 아는 무작위 키로 서명한다 — 서버가 여러 대면 다른 서버가 낸 문제를 거절한다. 운영 환경이면 설정한다");
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            return random;
        });
        return new PowCaptchaChallenges(key, props.pow().maxNumber(), props.pow().ttl(), Clock.systemUTC(), new SecureRandom(), textImages(props));
    }

    /**
     * 글자 그림(guest-text-captcha-contract) — 켜져 있으면 기동 때 한 장 그려 본다(ImageIO 첫 적재를 미리 하고, headless 에서 그릴 수 있는지 확인).
     * 그리지 못하면 오류 로그를 남기고 글자 확인 없이(작업 증명만) 돈다 — 문제 받기가 통째로 실패해 비회원 쓰기가 막히는 것보다 낫다.
     */
    private static CaptchaTextImages textImages(CaptchaProperties props) {
        if (!Boolean.TRUE.equals(props.text().enabled())) {
            log.info("자동입력 방지: 보이는 글자 확인 꺼짐(irobit.captcha.text.enabled=false)");
            return null;
        }
        CaptchaTextImages images = new CaptchaTextImages();
        try {
            images.create(new SecureRandom());
        } catch (RuntimeException | LinkageError e) {
            log.error("자동입력 방지: 글자 그림을 만들지 못해 보이는 글자 확인 없이 작업 증명만으로 검증한다", e);
            return null;
        }
        return images;
    }

    @Bean
    public CaptchaVerifier captchaVerifier(CaptchaProperties props, PowCaptchaChallenges challenges, CaptchaRedemptions redemptions, SafeHttpClient http) {
        return switch (props.provider()) {
            case POW -> {
                log.info("자동입력 방지: 자체 작업 증명(ALTCHA v1 SHA-256, maxnumber {}, 유효 {}, 최소 {}) + 함정 칸 + 보이는 글자({})로 검증한다",
                        props.pow().maxNumber(), props.pow().ttl(), props.pow().minSolve(), challenges.textEnabled() ? "켜짐" : "꺼짐");
                yield new PowCaptchaVerifier(challenges, props.pow().minSolve(), redemptions, Clock.systemUTC());
            }
            case TURNSTILE -> {
                String secret = props.turnstileSecret();
                if (secret == null || secret.isBlank()) {
                    log.warn("자동입력 방지: provider TURNSTILE 인데 비밀키(TURNSTILE_SECRET_KEY)가 없어 비회원 글·댓글의 캡차를 검증하지 않는다");
                    yield (token, remoteIp) -> true;
                }
                log.info("자동입력 방지: Cloudflare Turnstile 로 검증한다");
                yield new TurnstileCaptchaVerifier(http, secret.strip());
            }
            case NONE -> {
                log.warn("자동입력 방지: provider NONE — 비회원 글·댓글의 캡차를 검증하지 않는다(시험용). 운영 환경이면 POW 로 둔다");
                yield (token, remoteIp) -> true;
            }
        };
    }
}
