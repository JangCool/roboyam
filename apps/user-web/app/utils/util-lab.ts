import type { AiVerifyStatus, LabEvent } from '~/composables/lab/api/useLabApi.types';

/** 대회·일정 화면의 묶음 — 이번 주 · 다음 주 · 그 뒤 */
export type LabEventGroup = 'THIS_WEEK' | 'NEXT_WEEK' | 'LATER';

/**
 * AI·로봇 연구소(가젯 페이지 `/p/lab`, 사용자 2026-12-12)의 규칙 — 주소, AI 답 검증 상태 색·판정, 일정 D-day·날짜·주 묶음. 상태도 요청도 없다.
 * 화면 확정 전(목업 단계)이다 — 검증 판정(`verifyStatus`)은 서버가 정할 규칙을 화면에서 흉내 낸 것이라 서버가 붙으면 서버 값(`PostVerifyView.status`)을 그대로 쓴다.
 */
export default class UtilLab {
    /** AI 답 검증소 게시판 slug(사용자 결정 2026-12-12 — 로컬에 운영자가 만든다) */
    static readonly VERIFY_SLUG = 'verify';
    /** AI 답 검증소 게시판 목록 */
    static readonly VERIFY_PATH = '/boards/verify';
    /** 검증소에 질문 쓰기 */
    static readonly VERIFY_WRITE_PATH = '/write?board=verify';
    /** 대회·일정 화면 */
    static readonly SCHEDULE_PATH = '/lab/schedule';
    /** 대회·일정 제목 글자색 — 게시판 제목의 표시색처럼(색 프리셋, `UtilBoard.textStyle`) */
    static readonly SCHEDULE_COLOR = 'PURPLE';
    /** 「됐어요」가 이 수 이상이면 맞음 */
    static readonly VERIFY_CORRECT_MIN = 5;

    /** 상태 글자색(가젯 줄) — 검증 중 주황 · 맞음 초록 · 틀림 빨강, 라이트·다크 둘 다 읽히는 단계 */
    static readonly STATUS_TEXT: Readonly<Record<AiVerifyStatus, string>> = {
        CHECKING: 'text-amber-600 dark:text-amber-400',
        CORRECT: 'text-green-600 dark:text-green-400',
        WRONG: 'text-red-600 dark:text-red-400',
    };

    /** 상태 칩(글 줄·글 보기 머리) — 같은 색의 테두리 + 글자 */
    static readonly STATUS_CHIP: Readonly<Record<AiVerifyStatus, string>> = {
        CHECKING: 'border-amber-500 text-amber-700 dark:border-amber-500/80 dark:text-amber-400',
        CORRECT: 'border-green-600 text-green-700 dark:border-green-500/80 dark:text-green-400',
        WRONG: 'border-red-500 text-red-700 dark:border-red-500/80 dark:text-red-400',
    };

    /**
     * 검증 판정(목업 — 서버 규칙 후보): 「됐어요」 `VERIFY_CORRECT_MIN` 이상이면 맞음, 「안 됐어요」가 「됐어요」보다 많고 고친 답이 있으면 틀림, 그 밖은 검증 중
     * @param {number} worked - 됐어요 수.
     * @param {number} failed - 안 됐어요 수.
     * @param {number} fixedAnswers - 고친 답 수.
     * @returns {AiVerifyStatus} 상태.
     */
    static verifyStatus(worked: number, failed: number, fixedAnswers: number): AiVerifyStatus {
        if (worked >= UtilLab.VERIFY_CORRECT_MIN) return 'CORRECT';
        if (failed > worked && fixedAnswers > 0) return 'WRONG';
        return 'CHECKING';
    }

    /**
     * 마감까지 남은 날(이 기기 날짜 기준 — 오늘 마감이면 0, 지났으면 음수)
     * @param {string} deadline - 마감 시각(ISO).
     * @param {number} now - 지금(밀리초).
     * @returns {number | null} 날 수 — 읽을 수 없는 시각이면 null.
     */
    static daysLeft(deadline: string, now: number): number | null {
        const at = Date.parse(deadline);
        if (!Number.isFinite(at)) return null;
        return Math.round((UtilLab.dayStart(at) - UtilLab.dayStart(now)) / 86_400_000);
    }

    /**
     * 날짜 글자 「12.15」(월.일 — 이 기기 날짜)
     * @param {string} deadline - 마감 시각(ISO).
     * @returns {string} 글자.
     */
    static dateLabel(deadline: string): string {
        const d = new Date(deadline);
        return `${d.getMonth() + 1}.${String(d.getDate()).padStart(2, '0')}`;
    }

    /**
     * 주 묶음 — 이번 주(이번 주 일요일까지) · 다음 주(다음 주 일요일까지) · 그 뒤. 주는 월요일에 시작한다
     * @param {string} deadline - 마감 시각(ISO).
     * @param {number} now - 지금(밀리초).
     * @returns {LabEventGroup} 묶음.
     */
    static groupOf(deadline: string, now: number): LabEventGroup {
        const today = new Date(UtilLab.dayStart(now));
        const toSunday = (7 - today.getDay()) % 7;
        const left = UtilLab.daysLeft(deadline, now) ?? 0;
        if (left <= toSunday) return 'THIS_WEEK';
        if (left <= toSunday + 7) return 'NEXT_WEEK';
        return 'LATER';
    }

    /**
     * 지난 일정은 빼고 마감 이른 순으로
     * @param {LabEvent[]} events - 일정.
     * @param {number} now - 지금(밀리초).
     * @returns {LabEvent[]} 남은 일정.
     */
    static upcoming(events: readonly LabEvent[], now: number): LabEvent[] {
        return events.filter((e) => (UtilLab.daysLeft(e.deadline, now) ?? -1) >= 0).sort((a, b) => Date.parse(a.deadline) - Date.parse(b.deadline));
    }

    /** 그날 0시(이 기기 시간대, 밀리초) */
    private static dayStart(ms: number): number {
        const d = new Date(ms);
        d.setHours(0, 0, 0, 0);
        return d.getTime();
    }
}
