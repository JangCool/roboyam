import type { TablerIconName } from '~/components/common/TablerIcon.vue';
import type { HistoryKind } from '~/composables/history/api/useHistoryApi.types';
import { MENU_ICONS, type MenuIconName } from '~/utils/util-menu';

/** 역사관 거르기 묶음 — 전체 · 개척자 · 게시판 · 이정표 · 운영 기록 */
export type HistoryFilter = 'ALL' | 'PIONEER' | 'BOARD' | 'MILESTONE' | 'OPS';

/** 역사관 종류 모양 — 아이콘 · 색 이름(화면의 scoped CSS 가 `data-tone` 으로 칠한다) */
export interface HistoryKindLook {
    icon: TablerIconName;
    tone: 'amber' | 'sky' | 'emerald' | 'rose' | 'violet' | 'cyan' | 'slate';
}

const KIND_LOOK: Readonly<Record<HistoryKind, HistoryKindLook>> = {
    BOARD_OPEN: { icon: 'door-enter', tone: 'cyan' },
    FIRST_POST: { icon: 'seedling', tone: 'emerald' },
    PIONEER_CONFIRMED: { icon: 'flag', tone: 'amber' },
    PIONEER_PASSED: { icon: 'circle-arrow-up', tone: 'sky' },
    PIONEER_DEAD: { icon: 'ghost-2', tone: 'slate' },
    MILESTONE: { icon: 'confetti', tone: 'rose' },
    OPS: { icon: 'feather', tone: 'violet' },
};

const FILTER_KINDS: Readonly<Record<Exclude<HistoryFilter, 'ALL'>, readonly HistoryKind[]>> = {
    PIONEER: ['PIONEER_CONFIRMED', 'PIONEER_PASSED', 'PIONEER_DEAD'],
    BOARD: ['BOARD_OPEN', 'FIRST_POST'],
    MILESTONE: ['MILESTONE'],
    OPS: ['OPS'],
};

/**
 * 개척자 칭호 · 아이로빗 역사관(pioneer-history-contract)의 입력만 보고 답하는 함수. 문구는 `util-pioneer-messages.ts`.
 */
export default class UtilPioneer {
    /** 역사관 주소 */
    static readonly HISTORY_PATH = '/history';

    /** 역사관 거르기 차례 */
    static readonly FILTERS: readonly HistoryFilter[] = ['ALL', 'PIONEER', 'BOARD', 'MILESTONE', 'OPS'];

    /** 깃발 색(호박색) — 계약 규칙 11 #fbbf24(다크). 라이트는 흰 바탕에서 보이게 한 단계 진한 amber-500 */
    static readonly FLAG_CLASS = 'text-amber-500 dark:text-[#fbbf24]';

    /** 글쓰기 화면에 「아직 줄을 못 서요」 안내를 띄우는 까닭(글 수·레벨 — 회원이 채울 수 있는 조건) */
    static readonly WAIT_REASONS: ReadonlySet<string> = new Set(['POSTS', 'LEVEL']);

    /**
     * 게시판 역사관 주소(`/history?board={slug}`) — 게시판 개척자 띠를 누르면 여기로
     * @param {string | null} slug - 게시판 주소(없으면 전체).
     * @returns {{ path: string; query?: Record<string, string> }} 이동할 곳.
     */
    static historyLink(slug: string | null): { path: string; query?: Record<string, string> } {
        return slug ? { path: UtilPioneer.HISTORY_PATH, query: { board: slug } } : { path: UtilPioneer.HISTORY_PATH };
    }

    /**
     * 깃발 아이콘 — 1번 개척자 `flag-star`, 2·3번 `flag`
     * @param {{ rank: number | null; first: boolean }} p - 순위·1번 여부.
     * @returns {TablerIconName} 아이콘 이름.
     */
    static flagIcon(p: { rank: number | null; first: boolean }): TablerIconName {
        return p.first || p.rank === 1 ? 'flag-star' : 'flag';
    }

    /**
     * 게시판 아이콘 — 메뉴 아이콘 목록에 있는 이름이면 그 Tabler 선 아이콘, 아니면 null(색 점)
     * @param {string | null | undefined} icon - 서버 `board.icon`.
     * @returns {MenuIconName | null} 아이콘 이름.
     */
    static boardIcon(icon: string | null | undefined): MenuIconName | null {
        return typeof icon === 'string' && (MENU_ICONS as readonly string[]).includes(icon) ? (icon as MenuIconName) : null;
    }

    /**
     * 역사관 종류의 아이콘·색
     * @param {HistoryKind} kind - 기록 종류.
     * @returns {HistoryKindLook} 모양(모르는 종류는 운영 기록 모양).
     */
    static kindLook(kind: HistoryKind): HistoryKindLook {
        return KIND_LOOK[kind] ?? KIND_LOOK.OPS;
    }

    /**
     * 거르기 묶음 → 서버 `kind`(쉼표로 이은 종류). 전체는 빈 글자
     * @param {HistoryFilter} filter - 거르기.
     * @returns {string} `kind` 값.
     */
    static kindParam(filter: HistoryFilter): string {
        return filter === 'ALL' ? '' : FILTER_KINDS[filter].join(',');
    }

    /**
     * 주소 `?filter=` → 거르기(모르는 값은 전체)
     * @param {unknown} raw - 쿼리 값.
     * @returns {HistoryFilter} 거르기.
     */
    static parseFilter(raw: unknown): HistoryFilter {
        const value = Array.isArray(raw) ? raw[0] : raw;
        return typeof value === 'string' && (UtilPioneer.FILTERS as readonly string[]).includes(value) ? (value as HistoryFilter) : 'ALL';
    }

    /**
     * 연표 묶기 — 최신이 위로 온 기록을 연 → 월 묶음으로(같은 차례 그대로). 날짜는 화면 시각대 기준 `occurredAt` 의 연·월
     * @param {T[]} items - `occurredAt` 을 가진 기록들(최신이 위).
     * @param {(iso: string) => { year: number; month: number }} ym - ISO 시각 → 표시 연·월.
     * @returns {{ year: number; months: { month: number; items: T[] }[] }[]} 묶음.
     */
    static groupByMonth<T extends { occurredAt: string }>(items: readonly T[], ym: (iso: string) => { year: number; month: number }): { year: number; months: { month: number; items: T[] }[] }[] {
        const years: { year: number; months: { month: number; items: T[] }[] }[] = [];
        for (const item of items) {
            const { year, month } = ym(item.occurredAt);
            let y = years.at(-1);
            if (!y || y.year !== year) {
                y = { year, months: [] };
                years.push(y);
            }
            let m = y.months.at(-1);
            if (!m || m.month !== month) {
                m = { month, items: [] };
                y.months.push(m);
            }
            m.items.push(item);
        }
        return years;
    }
}
