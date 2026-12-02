package com.community.captcha;

/**
 * 자동입력 방지(캡차) 결과 확인 — 비회원 글·댓글 쓰기에서 부른다. 구현은 {@link CaptchaConfig} 가 {@code irobit.captcha.provider} 로 고른다:
 * {@code POW}(기본, {@link PowCaptchaVerifier} — 자체 작업 증명 + 함정 칸 + 너무 빠른 제출 + 한 번만 + 보이는 글자) · {@code TURNSTILE}(Cloudflare) · {@code NONE}(검증 안 함).
 * 사용 기록을 자기 트랜잭션으로 남기거나 외부 요청을 하므로 <b>트랜잭션 밖에서</b> 부른다.
 */
public interface CaptchaVerifier {

    /** 확인 결과 — 거절이면 {@link #messageKey()} 를 {@code guest.captchaToken} 칸 오류(400)로 돌려준다 */
    enum Outcome {
        PASSED(null),
        /** 그 밖의 모든 거절 — 봇에게 이유를 알리지 않으려고 문구 하나로 묶는다 */
        REJECTED("board.guest.captcha.failed"),
        /** 다른 확인은 다 통과했는데 보이는 글자만 틀림 — 사람이 고칠 수 있게 따로 알린다(docs/features/guest-text-captcha-contract.md) */
        TEXT_MISMATCH("board.guest.captcha.text");

        private final String messageKey;

        Outcome(String messageKey) {
            this.messageKey = messageKey;
        }

        public String messageKey() {
            return messageKey;
        }
    }

    /**
     * @param token    화면이 받은 결과 토큰(비어 있지 않다 — 빈 값은 부르는 쪽이 칸 오류로 막는다)
     * @param remoteIp 요청한 사람의 IP(선택 — Turnstile 은 공급자에 함께 보낸다, POW 는 쓰지 않는다)
     * @return 사람이 맞으면 true
     */
    boolean verify(String token, String remoteIp);

    /** {@link #verify} 와 같되 글자만 틀린 경우를 따로 알려 준다 — 쓰기 서비스는 이것을 부른다 */
    default Outcome outcome(String token, String remoteIp) {
        return verify(token, remoteIp) ? Outcome.PASSED : Outcome.REJECTED;
    }
}
