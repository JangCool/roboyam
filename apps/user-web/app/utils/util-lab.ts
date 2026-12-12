import type { QaStatus } from '~/composables/board/api/usePostApi.types';
import type { LabEvent } from '~/composables/lab/api/useLabApi.types';
import type { PostQaView } from '~/composables/lab/api/useQaApi.types';

/** 대회·일정 화면의 묶음 — 이번 주 · 다음 주 · 그 뒤 */
export type LabEventGroup = 'THIS_WEEK' | 'NEXT_WEEK' | 'LATER';

/** 답 하나에 놓을 채택 단추 — 고르기(「채택하기」) · 바꾸기(「이 답으로 바꾸기」) */
export type QaPickAction = 'PICK' | 'CHANGE';

/**
 * AI·로봇 연구소(가젯 페이지 `/p/lab`, 사용자 2026-12-12)의 규칙 — 주소, 질문·답변 상태 색·채택 단추 판정, 일정 D-day·날짜·주 묶음. 상태도 요청도 없다.
 */
export default class UtilLab {
    /** 질문·답변 게시판 목록(가젯 「질문·답변」 머리 — 질문 게시판 판정은 slug 가 아니라 게시판 `qaEnabled`) */
    static readonly VERIFY_PATH = '/boards/verify';
    /** 질문·답변에 질문 쓰기 */
    static readonly VERIFY_WRITE_PATH = '/write?board=verify';
    /** 대회·일정 화면 */
    static readonly SCHEDULE_PATH = '/lab/schedule';
    /** 대회·일정 제목 글자색 — 게시판 제목의 표시색처럼(색 프리셋, `UtilBoard.textStyle`) */
    static readonly SCHEDULE_COLOR = 'PURPLE';

    /** 상태 글자색(가젯 줄·글 보기 머리) — 미해결 빨강 · 해결됨 초록, 라이트·다크 둘 다 읽히는 단계 */
    static readonly STATUS_TEXT: Readonly<Record<QaStatus, string>> = {
        UNSOLVED: 'text-red-600 dark:text-red-400',
        SOLVED: 'text-green-600 dark:text-green-400',
    };

    /** 상태 칩(글 줄 제목 앞) — 같은 색의 테두리 + 글자 */
    static readonly STATUS_CHIP: Readonly<Record<QaStatus, string>> = {
        UNSOLVED: 'border-red-500 text-red-700 dark:border-red-500/80 dark:text-red-400',
        SOLVED: 'border-green-600 text-green-700 dark:border-green-500/80 dark:text-green-400',
    };

    /** 목록 해결 거르기 차례(전체 다음) */
    static readonly STATUSES: readonly QaStatus[] = ['UNSOLVED', 'SOLVED'];

    /**
     * 답 하나에 놓을 채택 단추 — 서버 채택 규칙(`QaService` — 글쓴이만 · 글에 하나 · 처음 채택 + 24시간 안 한 번 취소·바꾸기)의 화면 쪽 판정. 막는 것은 서버다.
     * 채택이 없고 `canPick` 이면 「채택하기」, 다른 답이 채택돼 있고 `canChange` 면 「이 답으로 바꾸기」, 그 밖(채택된 그 답 · 고를 수 없는 답)은 없음
     * @param {Pick<PostQaView, 'canPick' | 'canChange' | 'pickedId'>} qa - 질문 칸의 채택 상태.
     * @param {string} commentId - 이 답의 댓글 ID.
     * @param {boolean} eligible - 고를 수 있는 답이다(보이는 답 · 내 답 아님 · 다른 AI 회원 답 아님 — 부르는 쪽이 판정).
     * @returns {QaPickAction | null} 단추.
     */
    static pickAction(qa: Pick<PostQaView, 'canPick' | 'canChange' | 'pickedId'>, commentId: string, eligible: boolean): QaPickAction | null {
        if (!eligible || qa.pickedId === commentId) return null;
        if (!qa.pickedId) return qa.canPick ? 'PICK' : null;
        return qa.canChange ? 'CHANGE' : null;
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
