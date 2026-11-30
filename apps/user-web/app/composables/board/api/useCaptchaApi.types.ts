/**
 * `GET /api/captcha/challenge` 의 `data` — 작업 증명 문제(ALTCHA v1, SHA-256). 계약: `docs/features/guest-captcha-contract.md` 「API」.
 * 화면은 `0..maxnumber` 를 차례로 시험해 hex(SHA-256(`salt` + 문자열(number))) === `challenge` 인 수를 찾는다.
 */
export interface CaptchaChallenge {
    /** 늘 `SHA-256` */
    algorithm: string;
    /** 찾을 해시(hex 소문자) */
    challenge: string;
    /** 시험할 수의 끝(포함) — 기본 100,000(서버 `irobit.captcha.pow.max-number`) */
    maxnumber: number;
    /** `<무작위 hex 24자>?expires=<유닉스 초>&issued=<유닉스 밀리초>` — 서명이 덮으므로 화면은 읽기만 한다 */
    salt: string;
    /** hex(HMAC-SHA256(키, challenge)) — 화면은 그대로 돌려준다 */
    signature: string;
}

/** 쓰기 요청 `guest.captchaToken` 에 base64(JSON) 로 싣는 값 — 칸 차례는 계약 그대로 */
export interface CaptchaPayload {
    algorithm: string;
    challenge: string;
    number: number;
    salt: string;
    signature: string;
    /** 함정 칸 값 — 사람은 늘 빈 문자열 */
    hp: string;
}
