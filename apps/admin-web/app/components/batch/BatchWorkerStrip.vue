<template>
    <!--
        상시 작업 상태 띠 — 배치 관리 화면 맨 위(두 탭 공통, docs/features/batch-workers-contract.md 「화면」). 머리 줄(개수) + 꺼진 작업 경고 + 칩 13개.
        칩을 누르면 `focus` — 화면이 「상시 작업」 탭의 그 줄로 옮긴다. 접으면 칩만 숨긴다(꺼진 작업 경고는 비상 정보라 접어도 보인다).
        서버 호출은 하지 않는다 — 목록·시각·권한은 화면이 내려 주고, 「꺼진 n개 다시 켜기」는 `reenable` 로 올린다.
    -->
    <section class="flex flex-col gap-2.5 rounded-lg border border-surface-200 bg-surface-0 px-3 py-2.5 dark:border-surface-700 dark:bg-surface-900" :aria-label="t('batch.workerTitle')" data-testid="worker-strip">
        <div class="flex flex-wrap items-center gap-x-3 gap-y-1">
            <b class="text-[13px]">{{ t('batch.workerTitle') }} {{ loaded ? jobs.length : '' }}</b>
            <template v-if="loaded">
                <span v-for="item in countItems" :key="item.state" class="inline-flex items-center gap-1 text-[12px]" :class="item.text">
                    <span class="inline-block size-2 rounded-full" :class="UtilWorkerJob.dotClass(item.state)" aria-hidden="true" />
                    {{ UtilWorkerJobMessages.stateLabel(t, item.state) }} {{ item.n }}
                </span>
            </template>
            <span class="text-[11px] text-muted-color max-md:hidden">{{ t('batch.workerStripHint', { s: UtilWorkerJob.POLL_MS / 1000 }) }}</span>
            <span v-if="loadError" class="text-[11px] text-red-600 dark:text-red-400" role="status">{{ t('batch.workerLoadFailed') }} — {{ loadError }}</span>
            <button
                type="button"
                class="ml-auto inline-flex items-center gap-1 text-[12px] text-primary hover:underline"
                :aria-expanded="!collapsed"
                data-testid="worker-strip-collapse"
                @click="emit('update:collapsed', !collapsed)"
            >
                {{ collapsed ? t('batch.workerExpand') : t('batch.workerCollapse') }}
                <i :class="collapsed ? 'pi pi-chevron-down' : 'pi pi-chevron-up'" class="text-[10px]" aria-hidden="true" />
            </button>
        </div>

        <!-- 꺼진 작업 경고 — 누가 · 몇 분째 · 사유. 다시 켜기는 `batch.manage` -->
        <div
            v-if="offSummary"
            class="flex flex-wrap items-center gap-x-3 gap-y-2 rounded-md border border-amber-300 bg-amber-50 px-3 py-2 text-[12px] leading-relaxed text-amber-900 dark:border-amber-700 dark:bg-amber-950/40 dark:text-amber-200"
            role="status"
            data-testid="worker-off-warning"
        >
            <i class="pi pi-exclamation-triangle text-[13px] text-amber-600 dark:text-amber-400" aria-hidden="true" />
            <span class="min-w-0 flex-1 basis-80">
                <strong>{{ UtilWorkerJobMessages.offHead(t, offSummary, now) }}</strong>
                ({{ offSummary.jobs.map((job) => job.name).join(' · ') }})
                — {{ UtilWorkerJob.needsReason(offSummary.jobs) ? t('batch.workerOffResumeTail') : t('batch.workerOffContentTail') }}
                <template v-if="offWho">{{ offWho }}</template>
            </span>
            <Button
                v-if="canManage"
                type="button"
                :label="t('batch.workerReenable', { n: offSummary.jobs.length })"
                size="small"
                severity="warn"
                class="shrink-0"
                :loading="bulkBusy"
                :disabled="bulkBusy"
                data-testid="worker-reenable"
                @click="emit('reenable')"
            />
        </div>

        <ul v-if="!collapsed && jobs.length" class="grid grid-cols-[repeat(auto-fill,minmax(11.5rem,1fr))] gap-2">
            <li v-for="job in jobs" :key="job.key">
                <button
                    type="button"
                    class="flex w-full min-w-0 flex-col gap-0.5 rounded-md border px-2.5 py-1.5 text-left transition-colors hover:border-primary"
                    :class="chipClass(job)"
                    :aria-label="t('batch.workerChipLabel', { name: job.name, state: UtilWorkerJobMessages.stateLabel(t, job.state) })"
                    data-testid="worker-chip"
                    @click="emit('focus', job.key)"
                >
                    <span class="flex min-w-0 items-center gap-1.5 text-[12px]">
                        <span class="inline-block size-2 shrink-0 rounded-full" :class="UtilWorkerJob.dotClass(job.state)" aria-hidden="true" />
                        <span class="truncate">{{ job.name }}</span>
                    </span>
                    <span class="truncate text-[11px] tabular-nums">
                        <span :class="lineClass(job)">{{ UtilWorkerJobMessages.chipLine(t, job, now) }}</span>
                        <span v-if="job.lastErrorAt" class="text-red-600 dark:text-red-400"> · {{ UtilWorkerJobMessages.chipFailure(t, job, now) }}</span>
                    </span>
                </button>
            </li>
        </ul>
    </section>
</template>

<script setup lang="ts">
import type { WorkerJobState, WorkerJobView } from '~/composables/batch/api/useWorkerJobApi.types';
import UtilWorkerJob, { type WorkerOffSummary, type WorkerStateCounts } from '~/utils/util-worker-job';
import UtilWorkerJobMessages from '~/utils/util-worker-job-messages';

interface Props {
    /** 상시 작업 목록(묶음 차례) */
    jobs: WorkerJobView[];
    /** 한 번이라도 받았나 — 받기 전에는 개수를 그리지 않는다 */
    loaded?: boolean;
    counts: WorkerStateCounts;
    offSummary?: WorkerOffSummary | null;
    /** 「n초 전」의 기준 시각(ms) */
    now: number;
    collapsed?: boolean;
    /** 켜고 끌 권한(`batch.manage`) — 없으면 다시 켜기 단추를 두지 않는다 */
    canManage?: boolean;
    /** 일괄 처리 중 */
    bulkBusy?: boolean;
    /** 다시 읽기에 실패했을 때의 서버 문구 — 없으면 빈 글 */
    loadError?: string;
}

const props = withDefaults(defineProps<Props>(), { loaded: false, offSummary: null, collapsed: false, canManage: false, bulkBusy: false, loadError: '' });
const emit = defineEmits<{ 'update:collapsed': [collapsed: boolean]; focus: [key: string]; reenable: [] }>();

const { t } = useI18n();

/** 머리 줄의 개수 — 0 인 상태는 빼고, 정상 → 꺼짐 → 멈춤 → 기록 없음 차례 */
const countItems = computed(() => {
    const order: { state: WorkerJobState; text: string }[] = [
        { state: 'OK', text: 'text-green-700 dark:text-green-400' },
        { state: 'OFF', text: 'text-amber-700 dark:text-amber-400' },
        { state: 'STALLED', text: 'text-red-600 dark:text-red-400' },
        { state: 'NO_RECORD', text: 'text-muted-color' },
    ];
    return order.map((item) => ({ ...item, n: props.counts[item.state] ?? 0 })).filter((item) => item.n > 0);
});

const offWho = computed(() => (props.offSummary ? UtilWorkerJobMessages.offWho(t, props.offSummary) : null));

function lineClass(job: WorkerJobView): string {
    if (job.state === 'OFF') return 'text-amber-700 dark:text-amber-400';
    if (job.state === 'STALLED') return 'text-red-600 dark:text-red-400';
    return 'text-muted-color';
}

function chipClass(job: WorkerJobView): string {
    if (job.state === 'OFF') return 'border-amber-300 bg-amber-50 dark:border-amber-700 dark:bg-amber-950/40';
    if (job.state === 'STALLED') return 'border-red-300 bg-red-50 dark:border-red-800 dark:bg-red-950/40';
    return 'border-surface-200 bg-surface-0 dark:border-surface-700 dark:bg-surface-900';
}
</script>
