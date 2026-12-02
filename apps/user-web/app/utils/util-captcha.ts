import type { CaptchaPayload } from '~/composables/board/api/useCaptchaApi.types';

/** 한 번에 같이 돌리는 해시 수 — `crypto.subtle.digest` 는 비동기라 묶어 보내야 빠르다 */
const SOLVE_BATCH = 500;

/** 두벌식 자판 — 한글 입력 상태에서 친 자모를 같은 자리 영문 글쇠로(글자 확인 입력, 한/영을 안 바꿔도 되게 — 2026-12-02) */
const JAMO_KEYS: Record<string, string> = {
    ㄱ: 'r', ㄲ: 'r', ㄳ: 'rt', ㄴ: 's', ㄵ: 'sw', ㄶ: 'sg', ㄷ: 'e', ㄸ: 'e', ㄹ: 'f', ㄺ: 'fr', ㄻ: 'fa', ㄼ: 'fq', ㄽ: 'ft', ㄾ: 'fx', ㄿ: 'fv', ㅀ: 'fg',
    ㅁ: 'a', ㅂ: 'q', ㅃ: 'q', ㅄ: 'qt', ㅅ: 't', ㅆ: 't', ㅇ: 'd', ㅈ: 'w', ㅉ: 'w', ㅊ: 'c', ㅋ: 'z', ㅌ: 'x', ㅍ: 'v', ㅎ: 'g',
    ㅏ: 'k', ㅐ: 'o', ㅑ: 'i', ㅒ: 'o', ㅓ: 'j', ㅔ: 'p', ㅕ: 'u', ㅖ: 'p', ㅗ: 'h', ㅘ: 'hk', ㅙ: 'ho', ㅚ: 'hl', ㅛ: 'y', ㅜ: 'n', ㅝ: 'nj', ㅞ: 'np', ㅟ: 'nl', ㅠ: 'b', ㅡ: 'm', ㅢ: 'ml', ㅣ: 'l',
};
const CHO = 'ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ';
const JUNG = 'ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ';
const JONG = ['', ...'ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ'];

/** 한 글자 → 두벌식 글쇠(완성 글자는 초성·중성·종성으로 나눠서). 한글이 아니면 그대로 */
function keysOf(ch: string): string {
    const code = ch.charCodeAt(0);
    if (code >= 0xac00 && code <= 0xd7a3) {
        const n = code - 0xac00;
        return [CHO[Math.floor(n / 588)], JUNG[Math.floor((n % 588) / 28)], JONG[n % 28]].map((p) => (p ? (JAMO_KEYS[p] ?? '') : '')).join('');
    }
    return JAMO_KEYS[ch] ?? ch;
}

/**
 * 자동입력 방지(작업 증명 ALTCHA v1, SHA-256) 계산 — 문제 풀기·salt 읽기·토큰 만들기. 계약: `docs/features/guest-captcha-contract.md`.
 * 서버 검증은 `api` 의 POW 구현(`irobit.captcha.provider=POW`)이 한다 — 여기 규칙(salt 꼴·토큰 칸 차례)을 바꾸면 그쪽과 같이 바꾼다.
 * 푸는 일은 Web Worker(`workers/captcha-pow.worker.ts`)가 이 함수를 부른다(Worker 를 못 쓰면 화면 쪽에서 그대로 부른다).
 */
export default class UtilCaptcha {
    /** 지원하는 알고리즘 — 서버가 다른 값을 주면 풀지 않는다 */
    static readonly ALGORITHM = 'SHA-256';

    /**
     * 글자 확인 입력값 다듬기 — 한글 자판으로 친 글자는 같은 자리 영문으로 바꾸고 대문자로(서버도 대소문자를 가리지 않는다)
     * @param {string} value - 입력값.
     * @returns {string} 다듬은 값.
     */
    static textInput(value: string): string {
        return Array.from(value, keysOf).join('').toUpperCase();
    }

    /**
     * salt 에 실린 만료·발급 시각
     * @param {string} salt - `<hex>?expires=<유닉스 초>&issued=<유닉스 밀리초>`.
     * @returns {{ expiresAt: number | null; issuedAt: number | null }} 밀리초. 없거나 숫자가 아니면 null.
     */
    static saltTimes(salt: string): { expiresAt: number | null; issuedAt: number | null } {
        const query = salt.includes('?') ? salt.slice(salt.indexOf('?') + 1) : '';
        const params = new URLSearchParams(query);
        const expires = Number(params.get('expires'));
        const issued = Number(params.get('issued'));
        return {
            expiresAt: params.has('expires') && Number.isFinite(expires) && expires > 0 ? expires * 1000 : null,
            issuedAt: params.has('issued') && Number.isFinite(issued) && issued > 0 ? issued : null,
        };
    }

    /**
     * 문제의 수명 — 서버의 두 시각(만료 − 발급)으로 잰다(화면 시계가 틀려도 흔들리지 않게). 발급 시각이 없으면 화면 시계로 만료까지 남은 시간
     * @param {string} salt - 문제의 salt.
     * @param {number} now - 지금(밀리초 — 발급 시각이 없을 때만 쓴다).
     * @returns {number | null} 밀리초. 만료가 없으면 null.
     */
    static lifetimeMs(salt: string, now: number): number | null {
        const { expiresAt, issuedAt } = UtilCaptcha.saltTimes(salt);
        if (expiresAt === null) return null;
        return Math.max(0, expiresAt - (issuedAt ?? now));
    }

    /**
     * 쓰기 요청 `guest.captchaToken` — base64(UTF-8 JSON `{ algorithm, challenge, number, salt, signature, hp }` + 글자 확인이 켜졌으면 `text`·`textHash`)
     * @param {CaptchaPayload} payload - 푼 문제와 함정 칸 값(+ 글자 입력값·글자 문제 hash).
     * @returns {string} 토큰.
     */
    static token(payload: CaptchaPayload): string {
        const json = JSON.stringify({
            algorithm: payload.algorithm,
            challenge: payload.challenge,
            number: payload.number,
            salt: payload.salt,
            signature: payload.signature,
            hp: payload.hp,
            // 글자 확인 꺼짐(textHash 없음)이면 칸을 싣지 않는다 — 비교(앞뒤 공백 떼기·대문자)는 서버가 한다
            ...(payload.textHash ? { text: payload.text ?? '', textHash: payload.textHash } : {}),
        });
        // 함정 칸에 한글 등이 들어와도 깨지지 않게 UTF-8 바이트로 바꾼 뒤 base64
        const bytes = new TextEncoder().encode(json);
        let binary = '';
        for (const b of bytes) binary += String.fromCharCode(b);
        return btoa(binary);
    }

    /**
     * 문제 풀기 — `0..maxnumber` 를 차례로 시험해 hex(SHA-256(salt + 문자열(number))) === challenge 인 수를 찾는다
     * @param {string} challenge - 찾을 해시(hex).
     * @param {string} salt - 문제의 salt.
     * @param {number} maxnumber - 시험할 수의 끝(포함).
     * @param {() => boolean} [cancelled] - 참이면 멈춘다(새 문제를 받았을 때).
     * @returns {Promise<number | null>} 찾은 수. 끝까지 없거나 멈추면 null.
     */
    static async solve(challenge: string, salt: string, maxnumber: number, cancelled?: () => boolean): Promise<number | null> {
        const target = UtilCaptcha.hexBytes(challenge);
        if (!target || target.length !== 32) return null;
        const encoder = new TextEncoder();
        const max = Math.max(0, Math.floor(maxnumber));
        for (let start = 0; start <= max; start += SOLVE_BATCH) {
            if (cancelled?.()) return null;
            const end = Math.min(start + SOLVE_BATCH - 1, max);
            const jobs: Promise<ArrayBuffer>[] = [];
            for (let n = start; n <= end; n++) jobs.push(crypto.subtle.digest('SHA-256', encoder.encode(salt + String(n))));
            const hashes = await Promise.all(jobs);
            for (let i = 0; i < hashes.length; i++) {
                if (UtilCaptcha.sameBytes(new Uint8Array(hashes[i]!), target)) return start + i;
            }
        }
        return null;
    }

    /** hex 글자 → 바이트(글자 수가 홀수이거나 hex 가 아니면 null) */
    private static hexBytes(hex: string): Uint8Array | null {
        const clean = hex.trim().toLowerCase();
        if (clean.length % 2 !== 0 || !/^[0-9a-f]*$/.test(clean)) return null;
        const out = new Uint8Array(clean.length / 2);
        for (let i = 0; i < out.length; i++) out[i] = parseInt(clean.slice(i * 2, i * 2 + 2), 16);
        return out;
    }

    private static sameBytes(a: Uint8Array, b: Uint8Array): boolean {
        if (a.length !== b.length) return false;
        for (let i = 0; i < a.length; i++) if (a[i] !== b[i]) return false;
        return true;
    }
}
