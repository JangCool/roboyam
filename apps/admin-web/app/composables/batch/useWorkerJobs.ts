import type { ApiError } from '~/composables/common/useApiClient';
import type { WorkerJobView } from '~/composables/batch/api/useWorkerJobApi.types';
import UtilWorkerJob from '~/utils/util-worker-job';

/** 끄기 확인 대화상자의 상태 — 끌 작업(열 때 붙든 목록 줄)과 서버 호출 결과 */
export interface WorkerOffDialogState {
    visible: boolean;
    /** 끌 작업 — 스위치 하나면 1개, 일괄이면 고른 것 중 켜진 것 */
    jobs: WorkerJobView[];
    /** 일괄로 연 것인가 — 끝나면 고르기에서 처리된 것을 뺀다 */
    bulk: boolean;
    busy: boolean;
    /** 칸에 붙지 않는 오류 */
    error: string;
    /** 서버가 준 칸별 오류 — `reason` */
    fieldErrors: Record<string, string>;
}

/** 띠 접힘을 기억하는 열쇠 — 이 브라우저에만(계정 설정 API 가 생기면 서버로) */
const COLLAPSED_KEY = 'irobit:admin:worker-strip-collapsed';

function readCollapsed(): boolean {
    if (!import.meta.client) return false;
    try {
        return window.localStorage.getItem(COLLAPSED_KEY) === 'true';
    } catch {
        return false;
    }
}

/**
 * 상시 작업(배치 관리 화면의 상태 띠 + 「상시 작업」 탭) — 목록 읽기·30초마다 다시 읽기, 한 개·일괄 켜고 끄기(끄기는 확인 대화상자, 업무·배치 기반은 이유 필수), 여러 개 고르기, 띠 접기.
 * 계약: `docs/features/batch-workers-contract.md`. 서버 호출은 `useWorkerJobApi` 한 겹.
 * setup 에서 부른다 — 화면에 붙으면 읽기를 시작하고, 떠나면 다시 읽기·시계를 멈춘다.
 */
export function useWorkerJobs() {
    const t = useTranslate();
    const api = useWorkerJobApi();
    const toast = useAppToast();
    const errorOf = useApiErrorOf();
    const { confirm } = useConfirmDialog();

    /** 서버 목록을 묶음 차례로 늘어놓은 것 */
    const jobs = ref<WorkerJobView[]>([]);
    /** 한 번이라도 받았나 — 받기 전에는 띠에 개수를 그리지 않는다 */
    const loaded = ref(false);
    const busy = ref(false);
    /** 목록을 받지 못했을 때의 오류 — 받은 목록이 있으면 그대로 두고 띠에 한 줄로 알린다 */
    const loadError = ref<ApiError | null>(null);
    /** 「n초 전」의 기준 시각 — 다시 읽을 때와 5초마다 맞춘다 */
    const now = ref(Date.now());
    /** 스위치 하나를 처리하는 중인 작업 키 */
    const toggling = ref<string | null>(null);

    const collapsed = ref(readCollapsed());
    function setCollapsed(value: boolean): void {
        collapsed.value = value;
        try {
            window.localStorage.setItem(COLLAPSED_KEY, String(value));
        } catch {
            /* 못 적으면 이번 방문에서만 기억한다 */
        }
    }

    let pollTimer: ReturnType<typeof setTimeout> | null = null;
    let tickTimer: ReturnType<typeof setInterval> | null = null;
    let disposed = false;

    onMounted(() => {
        void reload();
        tickTimer = setInterval(() => (now.value = Date.now()), 5000);
    });
    onBeforeUnmount(() => {
        disposed = true;
        if (pollTimer) clearTimeout(pollTimer);
        if (tickTimer) clearInterval(tickTimer);
        pollTimer = null;
        tickTimer = null;
    });

    function schedulePoll(): void {
        if (pollTimer) clearTimeout(pollTimer);
        pollTimer = null;
        if (disposed) return;
        pollTimer = setTimeout(() => {
            pollTimer = null;
            void reload(true);
        }, UtilWorkerJob.POLL_MS);
    }

    function applyJobs(next: WorkerJobView[]): void {
        jobs.value = UtilWorkerJob.sortByGroup(next);
        loaded.value = true;
        now.value = Date.now();
    }

    /** 목록을 다시 받는다. `silent` 는 자동 다시 읽기 — 로딩 덮개 없이, 실패해도 지금 목록을 둔다 */
    async function reload(silent = false): Promise<void> {
        if (!silent) busy.value = true;
        try {
            applyJobs(await api.loadJobs());
            loadError.value = null;
        } catch (e) {
            if (!silent || !loaded.value) loadError.value = errorOf(e);
        } finally {
            if (!silent) busy.value = false;
            now.value = Date.now();
            schedulePoll();
        }
    }

    const counts = computed(() => UtilWorkerJob.counts(jobs.value));
    const offSummary = computed(() => UtilWorkerJob.offSummary(jobs.value));

    /* ── 여러 개 고르기(예약 배치 탭과 같은 모양) — 13개 모두 고를 수 있다 ── */
    const selection = ref<string[]>([]);
    const bulkBusy = ref(false);
    /** 일괄 처리 중인 동작(켜기 true · 끄기 false) */
    const bulkRunning = ref<boolean | null>(null);
    const allKeys = computed(() => jobs.value.map((job) => job.key));
    const allSelected = computed(() => allKeys.value.length > 0 && allKeys.value.every((key) => selection.value.includes(key)));

    /** 목록에서 사라진 작업은 고르기에서 뺀다 */
    watch(allKeys, (keys) => {
        if (selection.value.some((key) => !keys.includes(key))) selection.value = selection.value.filter((key) => keys.includes(key));
    });

    function toggleSelect(key: string): void {
        selection.value = selection.value.includes(key) ? selection.value.filter((x) => x !== key) : [...selection.value, key];
    }

    function toggleAll(): void {
        selection.value = allSelected.value ? [] : [...allKeys.value];
    }

    function clearSelection(): void {
        selection.value = [];
    }

    function bulkTargets(enabled: boolean): WorkerJobView[] {
        return UtilWorkerJob.targets(jobs.value, selection.value, enabled);
    }

    /* ── 켜기: 확인 한 번(이유 없음) ── */
    async function confirmOn(targets: WorkerJobView[]): Promise<boolean> {
        const n = targets.length;
        return confirm({
            title: n === 1 ? t('batch.workerOnTitleOne', { name: targets[0]!.name }) : t('batch.workerOnTitle', { n }),
            message: t('batch.workerOnMessage'),
            confirmLabel: t('batch.bulkOn', { n }),
            cancelLabel: t('common.cancel'),
            tone: 'primary',
        });
    }

    /** 스위치 하나 — 켜기는 확인 한 번, 끄기는 끄기 확인 대화상자 */
    async function requestToggle(job: WorkerJobView, enabled: boolean): Promise<void> {
        if (toggling.value || bulkBusy.value) return;
        if (!enabled) {
            openOffDialog([job], false);
            return;
        }
        if (!(await confirmOn([job]))) return;
        toggling.value = job.key;
        try {
            applyJobs(await api.toggle(job.key, { enabled: true }));
            toast.success(`${job.name} — ${t('batch.turnedOn')}`);
        } catch (e) {
            await onActionError(errorOf(e));
        } finally {
            toggling.value = null;
        }
    }

    /** 바닥 일괄 줄 — 켜기는 확인 한 번, 끄기는 끄기 확인 대화상자 */
    async function requestBulk(enabled: boolean): Promise<void> {
        const targets = bulkTargets(enabled);
        if (targets.length === 0 || bulkBusy.value) return;
        if (!enabled) {
            openOffDialog(targets, true);
            return;
        }
        if (!(await confirmOn(targets))) return;
        await bulkOn(targets, true);
    }

    /** 띠의 「꺼진 n개 다시 켜기」 — 꺼진 작업 전부 */
    async function reenableAll(): Promise<void> {
        const targets = jobs.value.filter((job) => !job.enabled);
        if (targets.length === 0 || bulkBusy.value) return;
        if (!(await confirmOn(targets))) return;
        await bulkOn(targets, false);
    }

    async function bulkOn(targets: WorkerJobView[], fromSelection: boolean): Promise<void> {
        bulkBusy.value = true;
        bulkRunning.value = true;
        try {
            const result = await api.bulkToggle({ keys: targets.map((job) => job.key), enabled: true });
            applyJobs(result.jobs);
            if (fromSelection) dropDone(result.done);
            announceBulk(result.done.length, result.failed.length);
        } catch (e) {
            await onActionError(errorOf(e));
        } finally {
            bulkBusy.value = false;
            bulkRunning.value = null;
        }
    }

    function dropDone(done: string[]): void {
        const set = new Set(done);
        selection.value = selection.value.filter((key) => !set.has(key));
    }

    function announceBulk(done: number, failed: number): void {
        if (failed === 0) toast.success(t('batch.workerBulkDone', { n: done }));
        else toast.error(t('batch.workerBulkPartial', { done, failed }), 8000);
    }

    /* ── 끄기 확인 대화상자 ── */
    const offDialog = reactive<WorkerOffDialogState>({ visible: false, jobs: [], bulk: false, busy: false, error: '', fieldErrors: {} });

    function openOffDialog(targets: WorkerJobView[], bulk: boolean): void {
        offDialog.jobs = targets;
        offDialog.bulk = bulk;
        offDialog.busy = false;
        offDialog.error = '';
        offDialog.fieldErrors = {};
        offDialog.visible = true;
    }

    /** 대화상자의 「끄기 n」 — 이유는 필요할 때만 보낸다(콘텐츠만이면 대화상자가 칸을 두지 않는다) */
    async function submitOff(reason: string): Promise<void> {
        const targets = offDialog.jobs;
        if (targets.length === 0 || offDialog.busy) return;
        const body = reason ? { reason } : {};
        offDialog.busy = true;
        offDialog.error = '';
        offDialog.fieldErrors = {};
        if (offDialog.bulk) {
            bulkBusy.value = true;
            bulkRunning.value = false;
        } else {
            toggling.value = targets[0]!.key;
        }
        try {
            if (offDialog.bulk) {
                const result = await api.bulkToggle({ keys: targets.map((job) => job.key), enabled: false, ...body });
                applyJobs(result.jobs);
                dropDone(result.done);
                announceBulk(result.done.length, result.failed.length);
            } else {
                const job = targets[0]!;
                applyJobs(await api.toggle(job.key, { enabled: false, ...body }));
                toast.success(`${job.name} — ${t('batch.turnedOff')}`);
            }
            offDialog.visible = false;
        } catch (e) {
            const error = errorOf(e);
            // 이유가 빠졌거나 길면 400 `fields.reason` — 칸 아래에 서버 문구 그대로. 칸에 붙지 않는 오류는 대화상자 안에 보이고, 없어진 작업(404)이면 목록을 다시 읽는다
            offDialog.fieldErrors = error.fields ?? {};
            offDialog.error = error.fields && Object.keys(error.fields).length ? '' : error.message;
            if (error.status === 404) await reload();
        } finally {
            offDialog.busy = false;
            bulkBusy.value = false;
            bulkRunning.value = null;
            toggling.value = null;
        }
    }

    /** 켜기가 거절당했을 때 — 서버 문구를 토스트로, 없어진 작업(404)이면 목록을 다시 읽는다 */
    async function onActionError(error: ApiError): Promise<void> {
        toast.error(error.message, 8000);
        if (error.status === 404) await reload();
    }

    return {
        jobs,
        loaded,
        busy,
        loadError,
        now,
        toggling,
        counts,
        offSummary,
        collapsed,
        setCollapsed,
        reload,
        selection,
        bulkBusy,
        bulkRunning,
        allSelected,
        toggleSelect,
        toggleAll,
        clearSelection,
        bulkTargets,
        requestToggle,
        requestBulk,
        reenableAll,
        offDialog,
        submitOff,
    };
}
