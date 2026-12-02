import type { CaptchaChallenge } from '~/composables/board/api/useCaptchaApi.types';

/** 자동입력 방지 상태 — 꺼짐(`idle`) · 확인 중(문제 받기·풀기·최소 시간 기다리기) · 확인됨 · 실패(「다시 확인」) */
export type GuestCaptchaStatus = 'idle' | 'checking' | 'verified' | 'failed';

/** 푼 문제 — 토큰은 이것과 함정 칸 값으로 만든다(`UtilCaptcha.token`) */
export interface GuestCaptchaSolution extends CaptchaChallenge {
    number: number;
}

/** 제출 전에 막는 자동입력 방지 문제 — 작업 증명을 아직 못 풀었다(`PENDING`) · 글자 확인이 켜졌는데 입력이 비었다(`TEXT_REQUIRED`) */
export type GuestCaptchaProblem = 'PENDING' | 'TEXT_REQUIRED';
