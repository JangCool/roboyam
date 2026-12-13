import type { Translate } from '#layers/i18n/utils/util-i18n';
import type { DisplayTime } from '#layers/display-time/utils/util-time';
import type { MyPioneerItem, PioneerMember } from '~/composables/pioneer/api/usePioneerApi.types';

/**
 * 개척자 칭호·역사관(pioneer-history-contract) 화면의 계산이 낀 문구 — 문구 본문은 `i18n/locales/{ko,en}/pioneer.ts`·`history.ts`.
 * 역사관 기록 제목은 서버가 준다(`title`·`titleEn` — `useLocalizedName`).
 */
export default class UtilPioneerMessages {
    /**
     * 순위 글자 — 「첫 번째」·「두 번째」·「세 번째」·「4번째」
     * @param {Translate} t - 번역 함수.
     * @param {number | null} rank - 순위.
     * @returns {string} 글자.
     */
    static ordinal(t: Translate, rank: number | null): string {
        if (rank === 1) return t('pioneer.ordinal1');
        if (rank === 2) return t('pioneer.ordinal2');
        if (rank === 3) return t('pioneer.ordinal3');
        return t('pioneer.ordinalN', { n: rank ?? 0 });
    }

    /**
     * 깃발 툴팁 — 「자유 게시판 첫 번째 개척자」(게시판 이름을 모르면 「첫 번째 개척자」)
     * @param {Translate} t - 번역 함수.
     * @param {number | null} rank - 순위.
     * @param {string | null} board - 게시판 이름.
     * @returns {string} 글자.
     */
    static flagTitle(t: Translate, rank: number | null, board: string | null): string {
        const ordinal = UtilPioneerMessages.ordinal(t, rank);
        return board ? t('pioneer.flagTitle', { board, ordinal }) : t('pioneer.flagTitleNoBoard', { ordinal });
    }

    /**
     * 회원 이름 — 전설이 된 개척자는 박제 닉네임(없으면 「전설이 된 개척자」) · 비공개 · 탈퇴
     * @param {Translate} t - 번역 함수.
     * @param {PioneerMember} member - 회원 표시.
     * @param {'band' | 'history'} where - 개척자 띠는 「비공개 개척자」, 역사관은 「비공개 회원」.
     * @returns {string} 글자.
     */
    static memberName(t: Translate, member: PioneerMember, where: 'band' | 'history'): string {
        if (member.dead) return member.nickname ?? t('pioneer.deadName');
        if (member.private) return where === 'band' ? t('pioneer.privatePioneer') : t('history.privateMember');
        return member.nickname ?? t('history.withdrawnMember');
    }

    /**
     * 내 칭호 개척자 줄의 둘째 줄 — 확정 「1번째 · 11-17 확정」 · 대기 「2번째 · 확정 대기 · 12-20 확정 예정」 · 대기 명단 「대기 4번째 — 앞 순번이 내려놓으면 이어받아요」
     * @param {Translate} t - 번역 함수.
     * @param {MyPioneerItem} item - 내 줄.
     * @param {DisplayTime} time - 시각 함수.
     * @returns {string} 글자.
     */
    static myStatusLine(t: Translate, item: MyPioneerItem, time: DisplayTime): string {
        const date = item.confirmAt ? time.date(item.confirmAt) : '';
        if (item.status === 'WAITING') return t('pioneer.myWaiting', { n: item.position });
        if (item.status === 'PENDING') return date ? t('pioneer.myPendingAt', { rank: item.rank ?? 0, date }) : t('pioneer.myPending', { rank: item.rank ?? 0 });
        return date ? t('pioneer.myConfirmedAt', { rank: item.rank ?? 0, date }) : t('pioneer.myConfirmed', { rank: item.rank ?? 0 });
    }

    /**
     * 확정 조건 한 줄 — 「본문 100자 이상 · 7일 동안 글이 남아 있으면 확정 · 한 사람은 3곳까지」(숫자를 모르면 숫자 없는 문장)
     * @param {Translate} t - 번역 함수.
     * @param {number | null | undefined} minBodyChars - 본문 최소 글자.
     * @param {number | null | undefined} holdDays - 확정까지 날 수.
     * @returns {string} 글자.
     */
    static rule(t: Translate, minBodyChars: number | null | undefined, holdDays: number | null | undefined): string {
        return minBodyChars && holdDays ? t('pioneer.ruleLine', { chars: minBodyChars, days: holdDays }) : t('pioneer.ruleLineGeneric');
    }
}
