import type { CaptchaChallenge } from '~/composables/board/api/useCaptchaApi.types';

/**
 * 자동입력 방지 문제 API — 서버 주소(`/api/captcha/**`)가 있는 유일한 곳. 상태는 없다. 계약: `docs/features/guest-captcha-contract.md` 「API」.
 *
 *  - `GET /api/captcha/challenge` (공개, 비회원·회원 모두, `Cache-Control: no-store`) → `CaptchaChallenge`(보이는 글자 확인 `text: null | { image, hash }` 포함 — guest-text-captcha-contract)
 *
 * 푼 결과는 비회원 글(`POST /api/posts`)·댓글(`POST /api/posts/{id}/comments`)의 `guest.captchaToken` 으로 보낸다 — 한 번 쓰면 끝이라 응답을 받으면 새 문제를 받는다(`useGuestCaptcha`).
 */
const PATH = {
    challenge: '/api/captcha/challenge',
};

export function useCaptchaApi() {
    const client = useApiClient();

    return {
        // REAL:
        challenge: (): Promise<CaptchaChallenge> => client.get<CaptchaChallenge>(PATH.challenge),
    };
}
