<template>
    <!--
        상시 작업 표 — 배치 관리의 「상시 작업」 탭(docs/features/batch-workers-contract.md). 묶음 줄(업무 / 콘텐츠 / 배치 기반) 아래 줄마다
        체크박스(`batch.manage`, 13개 모두) · 작업 · 어디서 · 주기 · 상태·마지막 성공 · 최근 실패 · 켜짐(스위치 + 끄면 어떻게 되는지).
        지금 실행·주기 변경·로그 보기는 없다(늘 돌고, 주기는 서버 설정, 실행마다 로그를 쌓지 않음).
        서버 호출은 하지 않는다 — 고르기·켜고 끄기는 이벤트로 올리고, 끄기 확인은 화면이 띄운다. 줄마다 `worker-row-<키>` 클래스가 있어 띠의 칩이 그 줄로 옮길 수 있다.
    -->
    <DataTable
        :value="jobs"
        data-key="key"
        :loading="busy && jobs.length === 0"
        row-group-mode="subheader"
        group-rows-by="group"
        :row-class="rowClass"
        :size="compact ? 'small' : undefined"
        scrollable
        scroll-height="flex"
        class="min-h-0 flex-1"
        data-testid="worker-table"
    >
        <template #groupheader="{ data }">
            <div class="text-[12px]">
                <span class="font-semibold">{{ UtilWorkerJobMessages.groupLabel(t, data.group) }}</span>
                <span class="text-muted-color"> — {{ UtilWorkerJobMessages.groupHint(t, data.group) }}</span>
            </div>
        </template>

        <template #empty>
            <ErrorState v-if="loadError" :title="t('batch.workerLoadFailed')" :description="loadError" retry :retrying="busy" @retry="emit('retry')" />
            <div v-else-if="busy" class="h-32" aria-hidden="true" />
            <EmptyState v-else :title="t('batch.workerEmpty')" />
        </template>

        <!-- 여러 개 고르기 — 13개 모두 고를 수 있다(끌 수 없는 작업은 없다) -->
        <Column v-if="canManage" style="width: 2.75rem">
            <template #header>
                <Checkbox
                    binary
                    :model-value="allSelected"
                    :indeterminate="selection.length > 0 && !allSelected"
                    :disabled="jobs.length === 0 || bulkBusy"
                    :aria-label="t('batch.workerSelectAll')"
                    data-testid="worker-select-all"
                    @update:model-value="emit('select-all')"
                />
            </template>
            <template #body="{ data }">
                <Checkbox
                    binary
                    :model-value="selection.includes(data.key)"
                    :disabled="bulkBusy"
                    :aria-label="t('batch.selectRow', { name: data.name })"
                    data-testid="worker-select"
                    @update:model-value="emit('select', data.key)"
                />
            </template>
        </Column>

        <Column :header="t('batch.workerJob')" style="min-width: 16rem">
            <template #body="{ data }">
                <div class="min-w-0 max-w-[22rem]">
                    <div class="truncate text-[13px]">{{ data.name }}</div>
                    <div v-if="data.description" class="truncate text-[11px] leading-relaxed text-muted-color" :title="data.description">{{ data.description }}</div>
                </div>
            </template>
        </Column>

        <Column :header="t('batch.where')" style="width: 7rem">
            <template #body>
                <BatchSourceTag source="JAVA" />
            </template>
        </Column>

        <Column :header="t('batch.schedule')" style="width: 11rem">
            <template #body="{ data }">
                <div class="flex items-center gap-1.5 whitespace-nowrap text-[12px]">
                    <i class="pi pi-sync text-[11px] text-muted-color" aria-hidden="true" />
                    {{ UtilWorkerJobMessages.interval(t, data.intervalSeconds) }}
                </div>
                <div class="whitespace-nowrap text-[11px] text-muted-color">{{ t('batch.workerScheduleNote') }}</div>
            </template>
        </Column>

        <Column :header="t('batch.workerStateCol')" style="min-width: 15rem">
            <template #body="{ data }">
                <div class="flex min-w-0 max-w-[20rem] flex-col gap-0.5">
                    <div class="flex flex-wrap items-center gap-x-2 gap-y-0.5">
                        <Tag class="worker-state-tag" :value="UtilWorkerJobMessages.stateLabel(t, data.state)" :icon="UtilWorkerJob.stateIcon(data.state)" :severity="UtilWorkerJob.stateSeverity(data.state)" />
                        <span v-if="headLine(data)" class="text-[12px] tabular-nums" :class="data.state === 'STALLED' ? 'text-red-600 dark:text-red-400' : 'text-muted-color'">{{ headLine(data) }}</span>
                    </div>
                    <!-- 꺼짐: 사유 · 마지막 성공 / 기록 없음: 안내 / 그 밖: 시각 · 서버 -->
                    <div v-if="data.state === 'OFF'" class="text-[11px] leading-relaxed text-muted-color">
                        <span v-if="data.disabledReason">{{ t('batch.workerReasonQuoted', { reason: data.disabledReason }) }}</span>
                        <span v-if="data.disabledReason && data.lastSuccessAt"> · </span>
                        <span v-if="data.lastSuccessAt" class="tabular-nums">{{ t('batch.workerLastSuccessAt', { at: time.full(data.lastSuccessAt) }) }}</span>
                    </div>
                    <div v-else-if="data.state === 'NO_RECORD' && !data.lastSuccessAt" class="text-[11px] text-muted-color">{{ t('batch.workerNoRecordNote') }}</div>
                    <div v-else-if="data.lastSuccessAt" class="text-[11px] tabular-nums text-muted-color">
                        {{ time.full(data.lastSuccessAt) }}<template v-if="data.nodeId"> · {{ t('batch.workerNode', { id: data.nodeId }) }}</template>
                    </div>
                </div>
            </template>
        </Column>

        <Column :header="t('batch.workerLastError')" style="min-width: 13rem">
            <template #body="{ data }">
                <div v-if="data.lastErrorAt" class="flex min-w-0 max-w-[18rem] flex-col gap-0.5">
                    <span class="text-[12px] tabular-nums text-red-600 dark:text-red-400">
                        {{ time.full(data.lastErrorAt) }}
                        <span class="text-muted-color">({{ errorAgo(data) }})</span>
                    </span>
                    <span v-if="data.lastError" v-tooltip.top="data.lastError" class="truncate text-[11px] text-muted-color">{{ data.lastError }}</span>
                </div>
                <span v-else class="text-[12px] text-muted-color">{{ t('batch.workerNone') }}</span>
            </template>
        </Column>

        <Column :header="t('batch.enabled')" style="min-width: 12rem">
            <template #body="{ data }">
                <div class="flex items-start gap-2.5">
                    <!-- 권한이 없으면 잠그고 이유를 보인다. 비활성 요소는 마우스 이벤트를 안 받으므로 툴팁은 감싼 쪽에 건다 -->
                    <span v-tooltip.top="canManage ? undefined : t('batch.workerNoManageReason')" class="inline-flex shrink-0">
                        <ToggleSwitch
                            :model-value="data.enabled"
                            :disabled="!canManage || bulkBusy || toggling === data.key"
                            :aria-label="t('batch.toggleLabel', { name: data.name })"
                            @update:model-value="(v: boolean) => emit('toggle', data, v)"
                        />
                    </span>
                    <span v-if="data.warn" class="max-w-[12rem] text-[11px] leading-snug text-amber-700 dark:text-amber-400">
                        <i class="pi pi-exclamation-triangle mr-0.5 text-[10px]" aria-hidden="true" />{{ data.warn }}
                    </span>
                </div>
            </template>
        </Column>
    </DataTable>
</template>

<script setup lang="ts">
import type { WorkerJobView } from '~/composables/batch/api/useWorkerJobApi.types';
import UtilWorkerJob from '~/utils/util-worker-job';
import UtilWorkerJobMessages from '~/utils/util-worker-job-messages';

interface Props {
    /** 상시 작업 목록(묶음 차례) */
    jobs: WorkerJobView[];
    busy?: boolean;
    /** 목록을 받지 못했을 때의 서버 문구 — 목록이 비어 있을 때만 표 자리에 오류로 */
    loadError?: string;
    /** 「n초 전」의 기준 시각(ms) */
    now: number;
    /** 켜고 끌 권한(`batch.manage`) — 없으면 고르기 칸을 두지 않고 스위치를 잠근다 */
    canManage?: boolean;
    /** 고른 작업 키 */
    selection?: string[];
    allSelected?: boolean;
    /** 스위치 하나를 처리하는 중인 작업 키 */
    toggling?: string | null;
    bulkBusy?: boolean;
    /** 띠의 칩으로 옮겨 온 줄 — 잠깐 강조 */
    highlightKey?: string | null;
    /** 조밀 모드 */
    compact?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
    busy: false,
    loadError: '',
    canManage: false,
    selection: () => [],
    allSelected: false,
    toggling: null,
    bulkBusy: false,
    highlightKey: null,
    compact: false,
});
const emit = defineEmits<{ select: [key: string]; 'select-all': []; toggle: [job: WorkerJobView, enabled: boolean]; retry: [] }>();

const { t } = useI18n();
const time = useDisplayTime();

/** 줄 클래스 — 칩이 찾을 `worker-row-<키>` + 강조(칩으로 옮겨 옴) > 고름 > 꺼짐 바탕 */
function rowClass(job: WorkerJobView): string {
    const classes = [`worker-row-${job.key}`, 'transition-colors'];
    if (props.highlightKey === job.key) classes.push('bg-primary-100! dark:bg-primary-900/50!');
    else if (props.selection.includes(job.key)) classes.push('bg-primary-50! dark:bg-primary-950/40!');
    else if (!job.enabled) classes.push('bg-amber-50/70! dark:bg-amber-950/25!');
    return classes.join(' ');
}

/** 딱지 옆 한 줄 — 꺼짐이면 「12분째 · 누가」, 기록이 있으면 「28초 전 · 처리 n건」 */
function headLine(job: WorkerJobView): string {
    if (job.state === 'OFF') {
        const off = UtilWorkerJob.secondsSince(job.disabledAt, props.now);
        return [off === null ? null : UtilWorkerJobMessages.offFor(t, off), job.disabledBy].filter(Boolean).join(' · ');
    }
    const since = UtilWorkerJob.secondsSince(job.lastSuccessAt, props.now);
    if (since === null) return '';
    const ago = UtilWorkerJobMessages.ago(t, since);
    return job.lastCount === null ? ago : `${ago} · ${t('batch.workerProcessed', { n: job.lastCount })}`;
}

function errorAgo(job: WorkerJobView): string {
    const since = UtilWorkerJob.secondsSince(job.lastErrorAt, props.now);
    return since === null ? '' : UtilWorkerJobMessages.ago(t, since);
}
</script>

<style scoped>
/* 뱃지 글자 세로 가운데 — `BatchSourceTag` 와 같은 규칙(components.md 2-4) */
.worker-state-tag :deep(.p-tag-label) {
    text-box: trim-both cap alphabetic;
    padding-block: var(--chip-label-pad);
    white-space: nowrap;
}
</style>
