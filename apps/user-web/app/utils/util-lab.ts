import type { QaStatus } from '~/composables/board/api/usePostApi.types';
import type { LabEvent } from '~/composables/lab/api/useLabApi.types';
import type { PostQaView } from '~/composables/lab/api/useQaApi.types';

/** 대회·일정 화면의 묶음 — 이번 주 · 다음 주 · 그 뒤 */
export type LabEventGroup = 'THIS_WEEK' | 'NEXT_WEEK' | 'LATER';

/** 질문 글 양식 칸 하나(본문 맨 앞 표의 한 줄 — 칸 이름 · 값) */
export interface QaSpecItem {
    label: string;
    value: string;
}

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

    /**
     * 질문 글 본문 맨 앞의 글 양식 표(`UtilPost.templateContent` 고급 — 줄마다 `<th>칸 이름</th><td>값</td>`)를 떼어 낸다 — 질문·답변형 글 보기가
     * 그 표를 둥근 상자 「**보드** 아두이노 우노 · **부품** MG996R 1개」(시안 maker-area-mockup ③ `.spec`)로 바꿔 그린다. 본문 다른 곳의 표는 그대로 둔다.
     * 맨 앞 요소(빈 문단은 건너뛴다)가 표(또는 표 하나만 감싼 상자)이고 모든 줄이 칸 이름(`th`)으로 시작할 때만 뗀다. 값이 빈 칸은 상자에서 뺀다 — 값이 하나도 없으면 떼지 않는다.
     * 입력은 서버가 정화한 글 본문이고, 남은 본문은 같은 노드를 다시 적은 것이라 새 태그가 생기지 않는다(`DOMParser` 는 스크립트를 돌리지 않는다).
     * @param {string} html - 글 본문(HTML).
     * @returns {{ spec: QaSpecItem[]; rest: string } | null} 양식 칸과 표를 뺀 본문 — 양식 표가 없으면 null.
     */
    static splitSpec(html: string): { spec: QaSpecItem[]; rest: string } | null {
        if (!html || !/<table/i.test(html) || typeof DOMParser === 'undefined') return null;
        const body = new DOMParser().parseFromString(html, 'text/html').body;
        let first = body.firstElementChild;
        while (first && first.tagName === 'P' && !first.textContent?.trim() && !first.querySelector('img')) first = first.nextElementSibling;
        if (!first) return null;
        const table = first.tagName === 'TABLE' ? first : first.children.length === 1 && first.firstElementChild?.tagName === 'TABLE' ? first.firstElementChild : null;
        if (!table) return null;
        const rows = Array.from(table.querySelectorAll('tr'));
        if (!rows.length || rows.some((tr) => tr.firstElementChild?.tagName !== 'TH')) return null;
        const spec = rows
            .map((tr) => {
                const [head, ...cells] = Array.from(tr.children);
                return { label: head?.textContent?.trim() ?? '', value: cells.map((c) => c.textContent?.trim() ?? '').filter(Boolean).join(' ') };
            })
            .filter((item) => item.label && item.value);
        if (!spec.length) return null;
        first.remove();
        return { spec, rest: body.innerHTML };
    }

    /**
     * 양식 칸을 한 줄에 두 칸씩 묶는다(시안 ③ 「보드 · 부품 / 전원 · 증상」)
     * @param {QaSpecItem[]} spec - 양식 칸.
     * @returns {QaSpecItem[][]} 줄.
     */
    static specLines(spec: readonly QaSpecItem[]): QaSpecItem[][] {
        const lines: QaSpecItem[][] = [];
        for (let i = 0; i < spec.length; i += 2) lines.push(spec.slice(i, i + 2));
        return lines;
    }

    /** 그날 0시(이 기기 시간대, 밀리초) */
    private static dayStart(ms: number): number {
        const d = new Date(ms);
        d.setHours(0, 0, 0, 0);
        return d.getTime();
    }
}
