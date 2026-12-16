import type { Translate } from '#layers/i18n/utils/util-i18n';
import type { DisplayTime } from '#layers/display-time/utils/util-time';
import type { IrobitTalkCandidate, IrobitTalkCurrent } from '~/composables/content/api/useIrobitTalkApi.types';
import UtilIrobitTalk, { type IrobitTalkAvatarProblem, type IrobitTalkFormProblem } from '~/utils/util-irobit-talk';

/** 근거 줄에 이름을 보일 근거 글 수 — 나머지는 「외 N개」 */
const EVIDENCE_SHOWN = 2;

/**
 * IROBIT 한 줄 토크 관리 화면의 계산이 낀 문구 — 걸린 질문 상태 · 문장 문제 · 후보의 근거 줄. 상수 문구는 화면이 `t('irobitTalk.*')` 로 부른다.
 */
export default class UtilIrobitTalkMessages {
    /** 걸린 질문 오른쪽 위 상태 — 「오늘 올림」 · 「N일째」 · 「⚠ N일째 그대로」(걸린 글이 없으면 빈 글자) */
    static status(t: Translate, row: IrobitTalkCurrent): string {
        if (!row.post) return '';
        if (UtilIrobitTalk.stale(row)) return t('irobitTalk.staleDays', { n: UtilIrobitTalk.dayNumber(row) });
        if (row.days <= 0) return t('irobitTalk.postedToday');
        return t('irobitTalk.dayN', { n: UtilIrobitTalk.dayNumber(row) });
    }

    static formProblem(t: Translate, problem: IrobitTalkFormProblem): string {
        if (problem === 'BODY_REQUIRED') return t('irobitTalk.bodyRequired');
        if (problem === 'BODY_TOO_LONG') return t('irobitTalk.bodyTooLong', { max: UtilIrobitTalk.BODY_MAX });
        return t('irobitTalk.boardRequired');
    }

    /**
     * 「아바타 줄」 문제 한 줄 — 저장 단추 아래 짧은 안내
     * @param {Translate} t - 문구.
     * @param {IrobitTalkAvatarProblem} problem - 문제.
     * @returns {string} 안내.
     */
    static avatarProblem(t: Translate, problem: IrobitTalkAvatarProblem): string {
        const limit = UtilIrobitTalk.AVATAR_LIMIT;
        if (problem === 'TOO_MANY_GROUPS') return t('irobitTalk.avatarTooManyGroups', { max: limit.groups });
        if (problem === 'EMPTY_GROUP') return t('irobitTalk.avatarEmptyGroup');
        if (problem === 'GROUP_TOO_BIG') return t('irobitTalk.avatarGroupTooBig', { max: limit.perGroup });
        return t('irobitTalk.avatarTooMany', { max: limit.total });
    }

    /**
     * 후보의 근거 줄 — AI 초안: 「근거: 「글 제목」 조회 3,214 · 「글 제목」 조회 980 외 N개 · 오늘 07:00 만듦」 / 회원 제안: 「제안: 닉네임 · 12.13 21:40」
     * @param {Translate} t - 문구.
     * @param {DisplayTime} time - 시각 글자.
     * @param {IrobitTalkCandidate} item - 후보.
     * @returns {string} 한 줄.
     */
    static basis(t: Translate, time: DisplayTime, item: IrobitTalkCandidate): string {
        const at = time.listLabel(item.createdAt);
        if (item.source === 'MEMBER') return t('irobitTalk.basisMember', { name: item.member?.nickname ?? '—', at });
        const shown = item.evidence.slice(0, EVIDENCE_SHOWN).map((e) => t('irobitTalk.evidenceItem', { title: e.title, views: e.views.toLocaleString() }));
        const rest = item.evidence.length - shown.length;
        const list = shown.join(' · ') + (rest > 0 ? ` ${t('irobitTalk.evidenceMore', { n: rest })}` : '');
        return list ? t('irobitTalk.basisAi', { list, at }) : t('irobitTalk.basisAiNoEvidence', { at });
    }
}
