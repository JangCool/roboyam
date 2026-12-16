import type { WorkerJobGroup, WorkerJobState, WorkerJobView } from '~/composables/batch/api/useWorkerJobApi.types';

/** 상태별 개수 — 상태 띠 머리 줄 */
export type WorkerStateCounts = Record<WorkerJobState, number>;

/** 묶음 하나와 그 묶음의 작업(서버 차례) */
export type WorkerGroupSlice = { group: WorkerJobGroup; jobs: WorkerJobView[] };

/** 꺼진 작업 요약 — 띠의 주황 경고 */
export type WorkerOffSummary = {
    /** 꺼진 작업(서버 차례) */
    jobs: WorkerJobView[];
    /** 가장 먼저 끈 시각 — 「m분째」의 기준. 모르면 null */
    since: string | null;
    /** 가장 최근에 끈 작업 — 누가·사유를 이 줄에서 보인다 */
    latest: WorkerJobView;
    /** 꺼진 작업이 모두 한 묶음이면 그 묶음, 섞였으면 null */
    group: WorkerJobGroup | null;
};

/**
 * 상시 작업 화면(배치 관리의 「상시 작업」 탭·상태 띠)의 순수 규칙 — 묶음 차례, 상태 색·아이콘, 개수, 고르기 대상. 문구는 `util-worker-job-messages.ts`.
 * 상태 판정 자체는 서버가 한다(`state` — 계약 「상태 판정」). 화면은 그대로 그린다.
 */
export default class UtilWorkerJob {
    /** 목록을 다시 읽는 간격(ms) — 화면에 있는 동안 늘 */
    static readonly POLL_MS = 30_000;

    /** 끄는 이유 길이 상한 — 서버 검사와 같은 값(계약) */
    static readonly REASON_MAX = 200;

    /** 묶음 차례 — 업무 → 콘텐츠 → 배치 기반 */
    static readonly GROUPS: readonly WorkerJobGroup[] = ['BUSINESS', 'CONTENT', 'INFRA'];

    /**
     * 묶음 차례로 늘어놓는다(같은 묶음 안은 서버 차례 그대로) — 표의 묶음 줄(`rowGroupMode="subheader"`)은 같은 묶음이 붙어 있어야 한다.
     * @param {WorkerJobView[]} jobs - 서버 목록.
     * @returns {WorkerJobView[]} 묶음 차례로 늘어놓은 새 배열.
     */
    static sortByGroup(jobs: WorkerJobView[]): WorkerJobView[] {
        const order = (group: WorkerJobGroup) => {
            const i = UtilWorkerJob.GROUPS.indexOf(group);
            return i < 0 ? UtilWorkerJob.GROUPS.length : i;
        };
        return jobs
            .map((job, i) => ({ job, i }))
            .sort((a, b) => order(a.job.group) - order(b.job.group) || a.i - b.i)
            .map((x) => x.job);
    }

    /**
     * 묶음별로 나눈다(빈 묶음은 뺀다) — 끄기 확인의 「무엇이 멈추는지」.
     * @param {WorkerJobView[]} jobs - 작업들.
     * @returns {WorkerGroupSlice[]} 묶음 차례의 묶음들.
     */
    static byGroup(jobs: WorkerJobView[]): WorkerGroupSlice[] {
        return UtilWorkerJob.GROUPS.map((group) => ({ group, jobs: jobs.filter((job) => job.group === group) })).filter((slice) => slice.jobs.length > 0);
    }

    /**
     * 끌 때 이유가 필요한가 — 업무·배치 기반 작업이 하나라도 들어 있으면(서버도 400 `fields.reason`). 콘텐츠 작업만이면 이유 없이 확인 한 번.
     * @param {{ group: WorkerJobGroup }[]} jobs - 끌 작업들.
     * @returns {boolean} 필요하면 true.
     */
    static needsReason(jobs: { group: WorkerJobGroup }[]): boolean {
        return jobs.some((job) => job.group !== 'CONTENT');
    }

    /**
     * 상태별 개수.
     * @param {WorkerJobView[]} jobs - 작업들.
     * @returns {WorkerStateCounts} 상태 → 개수.
     */
    static counts(jobs: WorkerJobView[]): WorkerStateCounts {
        const counts: WorkerStateCounts = { OK: 0, OFF: 0, STALLED: 0, NO_RECORD: 0 };
        for (const job of jobs) counts[job.state] = (counts[job.state] ?? 0) + 1;
        return counts;
    }

    /**
     * 그 동작이 실제로 바꾸는 고른 작업 — 켜기는 꺼진 것, 끄기는 켜진 것.
     * @param {WorkerJobView[]} jobs - 목록.
     * @param {string[]} keys - 고른 작업 키.
     * @param {boolean} enabled - 켜기(true) · 끄기(false).
     * @returns {WorkerJobView[]} 바뀌는 작업(목록 차례).
     */
    static targets(jobs: WorkerJobView[], keys: string[], enabled: boolean): WorkerJobView[] {
        return jobs.filter((job) => keys.includes(job.key) && job.enabled !== enabled);
    }

    /**
     * 꺼진 작업 요약 — 없으면 null.
     * @param {WorkerJobView[]} jobs - 목록.
     * @returns {WorkerOffSummary | null} 요약.
     */
    static offSummary(jobs: WorkerJobView[]): WorkerOffSummary | null {
        const off = jobs.filter((job) => !job.enabled);
        if (off.length === 0) return null;
        const at = (job: WorkerJobView) => (job.disabledAt ? new Date(job.disabledAt).getTime() : NaN);
        const known = off.filter((job) => !Number.isNaN(at(job)));
        const earliest = known.reduce<WorkerJobView | null>((min, job) => (min === null || at(job) < at(min) ? job : min), null);
        const latest = known.reduce<WorkerJobView | null>((max, job) => (max === null || at(job) > at(max) ? job : max), null) ?? off[0]!;
        const groups = new Set(off.map((job) => job.group));
        return { jobs: off, since: earliest?.disabledAt ?? null, latest, group: groups.size === 1 ? off[0]!.group : null };
    }

    /**
     * 그 시각부터 지금까지 몇 초 — 시각이 없거나 잘못됐으면 null. 시계가 조금 어긋나 앞날이면 0.
     * @param {string | null | undefined} iso - UTC 시각.
     * @param {number} now - 지금(ms).
     * @returns {number | null} 지난 초.
     */
    static secondsSince(iso: string | null | undefined, now: number): number | null {
        if (!iso) return null;
        const t = new Date(iso).getTime();
        if (Number.isNaN(t)) return null;
        return Math.max(0, Math.floor((now - t) / 1000));
    }

    /**
     * 상태 점의 색(Tailwind 클래스).
     * @param {WorkerJobState} state - 상태.
     * @returns {string} 배경색 클래스.
     */
    static dotClass(state: WorkerJobState): string {
        if (state === 'OK') return 'bg-green-500';
        if (state === 'OFF') return 'bg-orange-500';
        if (state === 'STALLED') return 'bg-red-500';
        return 'bg-slate-400';
    }

    /**
     * 상태 딱지의 색.
     * @param {WorkerJobState} state - 상태.
     * @returns {'success' | 'warn' | 'danger' | 'secondary'} PrimeVue Tag 의 severity.
     */
    static stateSeverity(state: WorkerJobState): 'success' | 'warn' | 'danger' | 'secondary' {
        if (state === 'OK') return 'success';
        if (state === 'OFF') return 'warn';
        if (state === 'STALLED') return 'danger';
        return 'secondary';
    }

    /**
     * 상태 딱지의 아이콘.
     * @param {WorkerJobState} state - 상태.
     * @returns {string} primeicons 클래스.
     */
    static stateIcon(state: WorkerJobState): string {
        if (state === 'OK') return 'pi pi-check';
        if (state === 'OFF') return 'pi pi-power-off';
        if (state === 'STALLED') return 'pi pi-exclamation-circle';
        return 'pi pi-question-circle';
    }
}
