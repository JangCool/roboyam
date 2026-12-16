import type { LocationQuery } from 'vue-router';
import type { IrobitTalkCurrent, IrobitTalkTopic } from '~/composables/content/api/useIrobitTalkApi.types';
import { IROBIT_TALK_TOPICS } from '~/composables/content/api/useIrobitTalkApi.types';

/** 화면 왼쪽 목록의 보기 — 전체 후보 · 주제별 후보 · 지난 질문 · 숨긴 후보 */
export type IrobitTalkView = 'ALL' | IrobitTalkTopic | 'HISTORY' | 'HIDDEN';

/** 질문 문장 문제 — 비었음 · 100자 넘음 · 게시판 안 고름 */
export type IrobitTalkFormProblem = 'BODY_REQUIRED' | 'BODY_TOO_LONG' | 'BOARD_REQUIRED';

/** 「아바타 줄」 문제 — 묶음이 너무 많음 · 빈 묶음 · 묶음 하나에 너무 많음 · 합쳐 너무 많음 */
export type IrobitTalkAvatarProblem = 'TOO_MANY_GROUPS' | 'EMPTY_GROUP' | 'GROUP_TOO_BIG' | 'TOO_MANY';

/** 게시판 고르기 선택지 — 이 주제에 묶인 게시판이면 `topics` 에 그 주제 */
export interface IrobitTalkBoardOption {
    value: string;
    label: string;
    topics: IrobitTalkTopic[];
}

const VIEWS: readonly IrobitTalkView[] = ['ALL', ...IROBIT_TALK_TOPICS, 'HISTORY', 'HIDDEN'];

/**
 * IROBIT 한 줄 토크 관리 화면의 순수 계산 — 보기(주소 `?view=`), 오래 걸린 질문 판정, 질문 문장 검사, 게시판 선택지 차례.
 * 규칙 출처: `docs/features/irobit-talk-contract.md`(질문 1~100자 · 「N일째 그대로」 = 올린 지 3일 이상 · AI 초안 기간 1~7일 기본 1 · 근거 글 1~10 기본 5 · 질문 수 1~5 기본 3).
 */
export default class UtilIrobitTalk {
    /** 질문 글자 한도(댓글 한도와 같은 100자) */
    static readonly BODY_MAX = 100;
    /** 올린 지 이 날 수 이상이면 「N일째 그대로」 경고 */
    static readonly STALE_DAYS = 3;
    /** AI 초안 — 기간(1 = 어제 하루) · 근거 글 수 · 만들 질문 수 */
    static readonly AI_DAYS = { min: 1, max: 7, initial: 1 } as const;
    static readonly AI_SOURCES = { min: 1, max: 10, initial: 5 } as const;
    static readonly AI_COUNT = { min: 1, max: 5, initial: 3 } as const;
    /** 후보함·지난 질문 한 쪽 줄 수(서버 기본 쪽 크기로 가정) */
    static readonly PAGE_SIZE = 20;
    /** 질문의 「아바타 줄」 한도 — 묶음(단계) 수 · 묶음마다 · 합쳐서(서버 저장 규칙과 같다) */
    static readonly AVATAR_LIMIT = { groups: 4, perGroup: 3, total: 6 } as const;

    /**
     * 주소의 보기(없거나 모르는 값이면 전체 후보)
     * @param {LocationQuery} query - 주소 질의.
     * @returns {IrobitTalkView} 보기.
     */
    static viewOf(query: LocationQuery): IrobitTalkView {
        const raw = typeof query.view === 'string' ? query.view.toUpperCase().replace('-', '_') : '';
        return VIEWS.find((v) => v === raw) ?? 'ALL';
    }

    /**
     * 보기 → 주소 질의 값(전체 후보는 주소에서 뺀다)
     * @param {IrobitTalkView} view - 보기.
     * @returns {string | undefined} 질의 값.
     */
    static viewQuery(view: IrobitTalkView): string | undefined {
        return view === 'ALL' ? undefined : view.toLowerCase().replace('_', '-');
    }

    /**
     * 보기가 주제 하나인가
     * @param {IrobitTalkView} view - 보기.
     * @returns {IrobitTalkTopic | null} 주제(아니면 null).
     */
    static topicOf(view: IrobitTalkView): IrobitTalkTopic | null {
        return IROBIT_TALK_TOPICS.find((k) => k === view) ?? null;
    }

    /**
     * 오래 그대로인 질문인가 — 걸린 글이 있고 올린 지 3일 이상
     * @param {IrobitTalkCurrent} row - 지금 걸린 질문.
     * @returns {boolean} 경고면 true.
     */
    static stale(row: IrobitTalkCurrent): boolean {
        return row.post !== null && row.days >= UtilIrobitTalk.STALE_DAYS;
    }

    /**
     * 걸린 지 며칠째인가(올린 날 = 1일째)
     * @param {IrobitTalkCurrent} row - 지금 걸린 질문.
     * @returns {number} 날째.
     */
    static dayNumber(row: IrobitTalkCurrent): number {
        return Math.max(0, row.days) + 1;
    }

    /**
     * 올리기 전 검사 — 서버와 같은 규칙(1~100자, 게시판 필수). 판정은 서버다
     * @param {string} body - 질문 문장.
     * @param {string | null} boardId - 올릴 게시판.
     * @returns {IrobitTalkFormProblem[]} 문제(없으면 빈 배열).
     */
    static problems(body: string, boardId: string | null): IrobitTalkFormProblem[] {
        const out: IrobitTalkFormProblem[] = [];
        const text = body.trim();
        if (!text) out.push('BODY_REQUIRED');
        else if (text.length > UtilIrobitTalk.BODY_MAX) out.push('BODY_TOO_LONG');
        if (!boardId) out.push('BOARD_REQUIRED');
        return out;
    }

    /**
     * 주제에 맞춘 게시판 선택지 — 그 주제에 묶인 게시판을 앞에, 나머지는 원래 차례로
     * @param {readonly IrobitTalkBoardOption[]} options - 모든 선택지.
     * @param {IrobitTalkTopic | null} topic - 주제(없으면 원래 차례).
     * @returns {IrobitTalkBoardOption[]} 선택지.
     */
    static boardsFor(options: readonly IrobitTalkBoardOption[], topic: IrobitTalkTopic | null): IrobitTalkBoardOption[] {
        if (!topic) return [...options];
        return [...options.filter((o) => o.topics.includes(topic)), ...options.filter((o) => !o.topics.includes(topic))];
    }

    /**
     * 주제의 처음 게시판 — 그 주제에 묶인 첫 게시판(없으면 null)
     * @param {readonly IrobitTalkBoardOption[]} options - 모든 선택지.
     * @param {IrobitTalkTopic | null} topic - 주제.
     * @returns {string | null} 게시판 ID.
     */
    static firstBoard(options: readonly IrobitTalkBoardOption[], topic: IrobitTalkTopic | null): string | null {
        if (!topic) return null;
        return options.find((o) => o.topics.includes(topic))?.value ?? null;
    }

    /**
     * 「아바타 줄」 저장 전 검사 — 서버와 같은 규칙(묶음 1~4 · 묶음마다 1~3 · 합쳐 6 이하, 빈 줄 `[]` 은 지우기라 문제 없음). 판정은 서버다
     * @param {readonly (readonly string[])[]} groups - 묶음마다 아바타 카탈로그 ID.
     * @returns {IrobitTalkAvatarProblem | null} 첫 문제(없으면 null).
     */
    static avatarProblem(groups: readonly (readonly string[])[]): IrobitTalkAvatarProblem | null {
        const limit = UtilIrobitTalk.AVATAR_LIMIT;
        if (groups.length > limit.groups) return 'TOO_MANY_GROUPS';
        if (groups.some((g) => g.length === 0)) return 'EMPTY_GROUP';
        if (groups.some((g) => g.length > limit.perGroup)) return 'GROUP_TOO_BIG';
        if (groups.reduce((n, g) => n + g.length, 0) > limit.total) return 'TOO_MANY';
        return null;
    }
}
