import type { CaptchaChallenge, CaptchaTextChallenge } from '~/composables/board/api/useCaptchaApi.types';
import type { GuestCaptchaSolution, GuestCaptchaStatus } from '~/composables/board/useGuestCaptcha.types';
import UtilCaptcha from '~/utils/util-captcha';

/**
 * 서버 최소 풀이 시간(`irobit.captcha.pow.min-solve`, 기본 3초)보다 먼저 「확인됨」이 되지 않게 기다리는 시간 — 문제를 받은 때부터 잰다(서버 발급 뒤이므로 늘 그보다 늦다).
 * 서버 값을 바꾸면 여기도 맞춘다. 사람은 글을 쓰느라 이보다 오래 걸리므로 대개 보이지 않는다(실패한 제출 직후 다시 낼 때만 「확인 중」이 조금 길어진다)
 */
const MIN_SOLVE_MS = 3000;
/** 만료 1분 전에 새 문제를 받는다(guest-captcha-contract 「화면 규칙」) */
const REFRESH_BEFORE_EXPIRY_MS = 60_000;
/** salt 에 만료가 없을 때의 수명 — 서버 기본(`irobit.captcha.pow.ttl` 10분) */
const DEFAULT_LIFETIME_MS = 10 * 60_000;
/** 수명이 아주 짧게 와도 새로 받기가 쉬지 않고 돌지 않게 */
const MIN_REFRESH_DELAY_MS = 10_000;

/**
 * 비회원 자동입력 방지(작업 증명 ALTCHA v1) — 문제를 받아(`useCaptchaApi`) Web Worker 에서 풀고, 만료 1분 전에 새로 받는다. 계약: `docs/features/guest-captcha-contract.md`.
 * 컴포넌트 하나(`BoardGuestFields`)가 하나씩 갖는다(공유 상태가 아니다). 토큰은 한 번 쓰면 끝 — 제출 응답을 받으면 부르는 쪽이 `refresh()` 를 부른다.
 * 보이는 글자 확인(guest-text-captcha-contract)이 켜졌으면 문제를 받자마자 글자 그림(`text`)을 내준다 — 작업 증명은 그 뒤에서 마저 푼다.
 *
 * @param enabled - 게시판 `guestRules.captchaRequired`. 거짓이면 문제를 받지 않고 비운다.
 */
export function useGuestCaptcha(enabled: MaybeRefOrGetter<boolean>) {
    const api = useCaptchaApi();
    const status = ref<GuestCaptchaStatus>('idle');
    const solution = shallowRef<GuestCaptchaSolution | null>(null);
    /** 지금 문제의 글자 그림 — 받기 전·꺼짐·실패는 null */
    const text = shallowRef<CaptchaTextChallenge | null>(null);
    /** 서버가 글자 확인을 켰는가 — 마지막으로 받은 문제 기준. 아직 모르면 null(서버 기본이 켜짐이라 화면은 그림 자리를 잡아 둔다) */
    const textEnabled = ref<boolean | null>(null);

    /** 지금 진행 중인 받기·풀기의 번호 — 새로 시작하거나 멈추면 올라가서 늦게 온 결과를 버린다 */
    let seq = 0;
    let worker: Worker | null = null;
    let timer: ReturnType<typeof setTimeout> | null = null;
    /** 확인된 문제를 새로 받을 때(밀리초) — 탭이 숨었다 돌아왔을 때 지났는지 본다 */
    let refreshAt = 0;

    function clearWork(): void {
        seq++;
        if (timer !== null) clearTimeout(timer);
        timer = null;
        worker?.terminate();
        worker = null;
        refreshAt = 0;
    }

    function stop(): void {
        clearWork();
        solution.value = null;
        text.value = null;
        status.value = 'idle';
    }

    function wait(ms: number): Promise<void> {
        return new Promise((resolve) => {
            timer = setTimeout(resolve, ms);
        });
    }

    /** 문제를 Worker 에서 푼다 — Worker 를 못 만들거나 불러오지 못하면 화면 쪽에서 푼다(묶음마다 `await` 라 화면이 오래 멈추지는 않는다) */
    function solveOffThread(challenge: CaptchaChallenge, my: number): Promise<number | null> {
        const inPage = (): Promise<number | null> => UtilCaptcha.solve(challenge.challenge, challenge.salt, challenge.maxnumber, () => my !== seq);
        let w: Worker;
        try {
            w = new Worker(new URL('../../workers/captcha-pow.worker.ts', import.meta.url), { type: 'module' });
        } catch {
            return inPage();
        }
        worker = w;
        return new Promise((resolve, reject) => {
            const done = (): void => {
                w.terminate();
                if (worker === w) worker = null;
            };
            w.onmessage = (event: MessageEvent<{ number?: number | null; error?: string }>) => {
                done();
                if (event.data.error !== undefined) reject(new Error(event.data.error));
                else resolve(event.data.number ?? null);
            };
            w.onerror = (event: ErrorEvent) => {
                event.preventDefault();
                done();
                if (my === seq) resolve(inPage());
            };
            w.postMessage({ challenge: challenge.challenge, salt: challenge.salt, maxnumber: challenge.maxnumber });
        });
    }

    /** 새 문제를 받아 푼다 — 처음·제출 응답 뒤·만료 1분 전·「다시」·글자 바꾸기(↻). 앞서 하던 일은 버린다 */
    async function refresh(): Promise<void> {
        if (!import.meta.client || !toValue(enabled)) return;
        clearWork();
        const my = seq;
        solution.value = null;
        text.value = null;
        status.value = 'checking';
        try {
            const challenge = await api.challenge();
            const receivedAt = Date.now();
            if (my !== seq) return;
            if (challenge.algorithm !== UtilCaptcha.ALGORITHM) throw new Error(`unsupported algorithm ${challenge.algorithm}`);
            // 글자 그림은 바로 보인다(사람이 읽는 동안 작업 증명을 푼다)
            text.value = challenge.text ?? null;
            textEnabled.value = text.value !== null;
            const number = await solveOffThread(challenge, my);
            if (my !== seq) return;
            if (number === null) throw new Error('challenge not solved');
            const left = receivedAt + MIN_SOLVE_MS - Date.now();
            if (left > 0) {
                await wait(left);
                if (my !== seq) return;
            }
            solution.value = { ...challenge, number };
            status.value = 'verified';
            const lifetime = UtilCaptcha.lifetimeMs(challenge.salt, receivedAt) ?? DEFAULT_LIFETIME_MS;
            refreshAt = receivedAt + Math.max(MIN_REFRESH_DELAY_MS, lifetime - REFRESH_BEFORE_EXPIRY_MS);
            timer = setTimeout(() => void refresh(), Math.max(0, refreshAt - Date.now()));
        } catch {
            if (my !== seq) return;
            worker?.terminate();
            worker = null;
            solution.value = null;
            text.value = null;
            status.value = 'failed';
        }
    }

    /** 휴대폰 잠금·숨은 탭에서는 타이머가 늦게 돈다 — 돌아왔을 때 새로 받을 때가 지났으면 바로 받는다 */
    function onVisibility(): void {
        if (document.visibilityState === 'visible' && status.value === 'verified' && refreshAt > 0 && Date.now() >= refreshAt) void refresh();
    }

    watch(
        () => toValue(enabled),
        (on) => {
            if (on) void refresh();
            else stop();
        },
        { immediate: true },
    );
    onMounted(() => document.addEventListener('visibilitychange', onVisibility));
    onBeforeUnmount(() => {
        document.removeEventListener('visibilitychange', onVisibility);
        stop();
    });

    return { status: readonly(status), solution: readonly(solution), text: readonly(text), textEnabled: readonly(textEnabled), refresh };
}
