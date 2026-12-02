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
    /**
     * 보이는 글자 확인(guest-text-captcha-contract) — 서버 설정 `irobit.captcha.text.enabled` 가 꺼지면 null(그림 칸을 그리지 않는다).
     * 글자 확인 이전 서버는 칸이 없다(undefined — null 과 같게 본다)
     */
    text?: CaptchaTextChallenge | null;
}

/** 글자 그림 문제 — 정답은 서버만 안다(상태 없이 hash 로 확인) */
export interface CaptchaTextChallenge {
    /** `data:image/png;base64,…`(280×80 — 화면은 140×40 으로 보인다) */
    image: string;
    /** hex(HMAC-SHA256(키, `text:` + salt + `:` + 정답)) — 화면은 토큰 `textHash` 로 그대로 돌려준다 */
    hash: string;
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
    /** 글자 확인 입력값 — 글자 확인이 켜졌을 때만(꺼짐이면 칸을 싣지 않는다) */
    text?: string;
    /** 받은 글자 문제의 `hash` — `text` 와 함께 */
    textHash?: string;
}
