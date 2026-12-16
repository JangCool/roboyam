import type { Translate } from '#layers/i18n/utils/util-i18n';
import type { WorkerJobGroup, WorkerJobState, WorkerJobView } from '~/composables/batch/api/useWorkerJobApi.types';
import UtilWorkerJob, { type WorkerOffSummary } from '~/utils/util-worker-job';

/** 상시 작업 화면의 계산이 낀 문구(주기·지난 시간·묶음·상태·띠 경고). 문구 본문은 `i18n/locales/{ko,en}/batch.ts` 의 `worker…` 키. */
export default class UtilWorkerJobMessages {
    /**
     * 주기 — 「30초마다」 · 「1분마다」 · 「1시간마다」(나누어떨어지지 않으면 초).
     * @param {Translate} t - 번역 함수.
     * @param {number} seconds - 주기(초).
     * @returns {string} 주기 글자.
     */
    static interval(t: Translate, seconds: number): string {
        const s = Math.max(0, Math.round(seconds));
        if (s >= 3600 && s % 3600 === 0) return t('batch.workerEveryHours', { n: s / 3600 });
        if (s >= 60 && s % 60 === 0) return t('batch.workerEveryMinutes', { n: s / 60 });
        return t('batch.workerEverySeconds', { n: s });
    }

    /**
     * 지난 시간 — 「28초 전」 · 「4분 전」 · 「3시간 전」 · 「7일 전」. 초까지 보인다(상시 작업은 몇 초마다 돈다 — 공용 `ago` 는 1분 안을 「방금」으로 묶는다).
     * @param {Translate} t - 번역 함수.
     * @param {number} seconds - 지난 초.
     * @returns {string} 지난 시간 글자.
     */
    static ago(t: Translate, seconds: number): string {
        if (seconds < 60) return t('batch.workerAgoSeconds', { n: seconds });
        if (seconds < 3600) return t('batch.workerAgoMinutes', { n: Math.floor(seconds / 60) });
        if (seconds < 86400) return t('batch.workerAgoHours', { n: Math.floor(seconds / 3600) });
        return t('batch.workerAgoDays', { n: Math.floor(seconds / 86400) });
    }

    /**
     * 꺼진 지 얼마 — 「40초째」 · 「12분째」 · 「3시간째」 · 「2일째」.
     * @param {Translate} t - 번역 함수.
     * @param {number} seconds - 꺼진 뒤 지난 초.
     * @returns {string} 꺼진 시간 글자.
     */
    static offFor(t: Translate, seconds: number): string {
        if (seconds < 60) return t('batch.workerForSeconds', { n: seconds });
        if (seconds < 3600) return t('batch.workerForMinutes', { n: Math.floor(seconds / 60) });
        if (seconds < 86400) return t('batch.workerForHours', { n: Math.floor(seconds / 3600) });
        return t('batch.workerForDays', { n: Math.floor(seconds / 86400) });
    }

    /**
     * 상태 이름.
     * @param {Translate} t - 번역 함수.
     * @param {WorkerJobState} state - 상태.
     * @returns {string} 딱지 글자.
     */
    static stateLabel(t: Translate, state: WorkerJobState): string {
        if (state === 'OK') return t('batch.workerStateOk');
        if (state === 'OFF') return t('batch.workerStateOff');
        if (state === 'STALLED') return t('batch.workerStateStalled');
        return t('batch.workerStateNoRecord');
    }

    /**
     * 묶음 이름 — 「업무」 · 「콘텐츠」 · 「배치 기반」.
     * @param {Translate} t - 번역 함수.
     * @param {WorkerJobGroup} group - 묶음.
     * @returns {string} 묶음 이름.
     */
    static groupLabel(t: Translate, group: WorkerJobGroup): string {
        if (group === 'BUSINESS') return t('batch.workerGroupBusiness');
        if (group === 'CONTENT') return t('batch.workerGroupContent');
        return t('batch.workerGroupInfra');
    }

    /**
     * 표의 묶음 줄 설명 한 줄.
     * @param {Translate} t - 번역 함수.
     * @param {WorkerJobGroup} group - 묶음.
     * @returns {string} 설명.
     */
    static groupHint(t: Translate, group: WorkerJobGroup): string {
        if (group === 'BUSINESS') return t('batch.workerGroupBusinessHint');
        if (group === 'CONTENT') return t('batch.workerGroupContentHint');
        return t('batch.workerGroupInfraHint');
    }

    /**
     * 끄기 확인의 묶음별 「무엇이 멈추는지」 한 줄.
     * @param {Translate} t - 번역 함수.
     * @param {WorkerJobGroup} group - 묶음.
     * @returns {string} 영향.
     */
    static groupOffEffect(t: Translate, group: WorkerJobGroup): string {
        if (group === 'BUSINESS') return t('batch.workerGroupBusinessOff');
        if (group === 'CONTENT') return t('batch.workerGroupContentOff');
        return t('batch.workerGroupInfraOff');
    }

    /**
     * 띠 칩의 둘째 줄 — 꺼짐이면 「꺼짐 · 12분째」, 아니면 「30초마다 · 28초 전」(기록이 없으면 「30초마다 · 기록 없음」).
     * @param {Translate} t - 번역 함수.
     * @param {WorkerJobView} job - 작업.
     * @param {number} now - 지금(ms).
     * @returns {string} 칩 둘째 줄.
     */
    static chipLine(t: Translate, job: WorkerJobView, now: number): string {
        if (!job.enabled) {
            const off = UtilWorkerJob.secondsSince(job.disabledAt, now);
            return off === null ? t('batch.workerStateOff') : `${t('batch.workerStateOff')} · ${UtilWorkerJobMessages.offFor(t, off)}`;
        }
        const since = UtilWorkerJob.secondsSince(job.lastSuccessAt, now);
        return `${UtilWorkerJobMessages.interval(t, job.intervalSeconds)} · ${since === null ? t('batch.workerStateNoRecord') : UtilWorkerJobMessages.ago(t, since)}`;
    }

    /**
     * 띠 칩의 최근 실패 꼬리 — 「7일 전 실패」. 실패가 없으면 null.
     * @param {Translate} t - 번역 함수.
     * @param {WorkerJobView} job - 작업.
     * @param {number} now - 지금(ms).
     * @returns {string | null} 꼬리 글자.
     */
    static chipFailure(t: Translate, job: WorkerJobView, now: number): string | null {
        const since = UtilWorkerJob.secondsSince(job.lastErrorAt, now);
        return since === null ? null : t('batch.workerFailedAgo', { ago: UtilWorkerJobMessages.ago(t, since) });
    }

    /**
     * 띠의 주황 경고 머리 — 「업무 작업 3개가 12분째 꺼져 있습니다」(묶음이 섞이면 「상시 작업 n개가 …」).
     * @param {Translate} t - 번역 함수.
     * @param {WorkerOffSummary} summary - 꺼진 작업 요약.
     * @param {number} now - 지금(ms).
     * @returns {string} 경고 머리.
     */
    static offHead(t: Translate, summary: WorkerOffSummary, now: number): string {
        const what = summary.group ? t('batch.workerGroupJobs', { group: UtilWorkerJobMessages.groupLabel(t, summary.group) }) : t('batch.workerTitle');
        const since = UtilWorkerJob.secondsSince(summary.since, now);
        return since === null ? t('batch.workerOffHeadNoTime', { what, n: summary.jobs.length }) : t('batch.workerOffHead', { what, n: summary.jobs.length, dur: UtilWorkerJobMessages.offFor(t, since) });
    }

    /**
     * 띠의 주황 경고 꼬리 — 누가 껐고 사유가 무엇인지(가장 최근에 끈 작업 기준). 둘 다 없으면 null.
     * @param {Translate} t - 번역 함수.
     * @param {WorkerOffSummary} summary - 꺼진 작업 요약.
     * @returns {string | null} 꼬리.
     */
    static offWho(t: Translate, summary: WorkerOffSummary): string | null {
        const { disabledBy, disabledReason } = summary.latest;
        const parts: string[] = [];
        if (disabledBy) parts.push(t('batch.workerOffBy', { who: disabledBy }));
        if (disabledReason) parts.push(t('batch.workerReasonQuoted', { reason: disabledReason }));
        return parts.length ? parts.join(' · ') : null;
    }
}
