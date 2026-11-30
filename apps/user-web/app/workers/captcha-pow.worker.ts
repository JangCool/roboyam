/**
 * 자동입력 방지 문제 풀기 Web Worker — 화면이 멈추지 않게 계산을 따로 돌린다(guest-captcha-contract 「화면 규칙」).
 * 문제 하나에 Worker 하나 — `useGuestCaptcha` 가 만들고, 답을 받거나 새 문제로 바꿀 때 `terminate()` 한다.
 *
 * 받는 것 `{ challenge, salt, maxnumber }` → 주는 것 `{ number }`(못 찾으면 null) 또는 `{ error }`.
 */
import UtilCaptcha from '../utils/util-captcha';

interface SolveRequest {
    challenge: string;
    salt: string;
    maxnumber: number;
}

addEventListener('message', (event: MessageEvent<SolveRequest>) => {
    const { challenge, salt, maxnumber } = event.data;
    UtilCaptcha.solve(challenge, salt, maxnumber).then(
        (number) => postMessage({ number }),
        (e: unknown) => postMessage({ error: e instanceof Error ? e.message : String(e) }),
    );
});
