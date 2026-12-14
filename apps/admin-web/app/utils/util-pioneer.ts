import type { PioneerAdminEntry, PioneerEntryStatus, PioneerSettings } from '~/composables/pioneer/api/usePioneerAdminApi.types';

/** 설정 칸 하나의 범위 */
export interface PioneerRange {
    min: number;
    max: number;
}

/** 숫자 설정 칸 */
export type PioneerNumberField = Exclude<keyof PioneerSettings, 'enabled' | 'goLiveAt'>;

/**
 * 개척자 관리 화면의 순수 값·판정 — 계약 `docs/features/pioneer-history-contract.md` 「개척자 — 규칙」.
 * 범위는 화면이 미리 막는 용도다(판정은 서버 — 서버 `PioneerSettings` 검사). 자리 수 1~10 만 계약에 적혀 있고 나머지 범위는 화면 가정이다.
 */
export default class UtilPioneer {
    static readonly RANGES: Readonly<Record<PioneerNumberField, PioneerRange>> = {
        slots: { min: 1, max: 10 },
        holdDays: { min: 1, max: 60 },
        minBodyChars: { min: 0, max: 5000 },
        highlightPerMonth: { min: 0, max: 31 },
        highlightDays: { min: 1, max: 30 },
        maxBoardsPerMember: { min: 1, max: 100 },
        pointMultiplier: { min: 1, max: 10 },
        minLevel: { min: 1, max: 1000 },
        minPosts: { min: 0, max: 1000 },
    };

    /** 숫자 칸 차례(설정 카드) */
    static readonly NUMBER_FIELDS: readonly PioneerNumberField[] = ['minLevel', 'minPosts', 'slots', 'holdDays', 'minBodyChars', 'highlightPerMonth', 'highlightDays', 'maxBoardsPerMember', 'pointMultiplier'];

    /** 박탈 사유 길이(가정 — 판정은 서버) */
    static readonly REASON_MIN = 2;
    static readonly REASON_MAX = 300;

    /** 기본 자리 수(설정을 못 받았을 때) */
    static readonly DEFAULT_SLOTS = 3;

    /** 살아 있는 줄(순위가 매겨지는 줄) */
    static isLive(status: PioneerEntryStatus): boolean {
        return status === 'PENDING' || status === 'CONFIRMED';
    }

    /** 박탈할 수 있는 줄 — 살아 있는 줄만(대기 명단 포함). 탈퇴(DEAD)·끝난 줄은 아니다 */
    static canDisqualify(entry: PioneerAdminEntry): boolean {
        return UtilPioneer.isLive(entry.status);
    }

    /** 자리 주인인가(살아 있는 줄 중 1~slots 번째) */
    static isHolder(entry: PioneerAdminEntry, slots: number): boolean {
        return entry.rank != null && entry.rank <= slots && (UtilPioneer.isLive(entry.status) || entry.status === 'DEAD');
    }

    /** 대기 명단인가(살아 있는 줄 중 slots 넘는 순번) */
    static isWaiting(entry: PioneerAdminEntry, slots: number): boolean {
        return UtilPioneer.isLive(entry.status) && entry.rank != null && entry.rank > slots;
    }

    /** 표 차례 — 순위가 있는 줄(자리 주인·대기 명단·전설)을 순위대로, 그 뒤 끝난 줄을 최근 끝난 것부터 */
    static sortEntries(entries: readonly PioneerAdminEntry[]): PioneerAdminEntry[] {
        return [...entries].sort((a, b) => {
            const ar = a.rank ?? Number.POSITIVE_INFINITY;
            const br = b.rank ?? Number.POSITIVE_INFINITY;
            if (ar !== br) return ar - br;
            return (b.endedAt ?? b.queuedAt).localeCompare(a.endedAt ?? a.queuedAt);
        });
    }

    /** 상태 꼬리표 색 */
    static severity(status: PioneerEntryStatus): 'success' | 'warn' | 'danger' | 'secondary' | 'info' {
        switch (status) {
            case 'CONFIRMED':
                return 'success';
            case 'PENDING':
                return 'warn';
            case 'DISQUALIFIED':
                return 'danger';
            case 'DEAD':
                return 'info';
            default:
                return 'secondary';
        }
    }

    /** 설정 두 값에서 바뀐 칸 수 */
    static changedCount(a: PioneerSettings, b: PioneerSettings): number {
        const keys: (keyof PioneerSettings)[] = ['enabled', 'goLiveAt', ...UtilPioneer.NUMBER_FIELDS];
        return keys.filter((k) => (a[k] ?? null) !== (b[k] ?? null)).length;
    }
}
