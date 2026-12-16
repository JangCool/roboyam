<template>
    <!--
        상시 작업 끄기 확인 — 스위치 하나든 일괄이든 끄기는 여기서 묻는다(docs/features/batch-workers-contract.md 「끄기 확인」).
        묶음별로 무엇이 멈추는지 + 업무·배치 기반이 들어 있으면 **끄는 이유(필수, 200자)**. 콘텐츠만이면 이유 칸 없이 확인 한 번.
        입력칸이 있어 `useConfirmDialog` 로는 못 하고, 모양은 확인 대화상자(`AppConfirm`)와 같게 했다. 서버 호출은 부르는 쪽이 하고 여기는 `submit` 으로 이유를 내보낸다.
        서버 400 `fields.reason` 은 칸 아래에, 칸에 붙지 않는 오류는 대화상자 안에 보인다.
    -->
    <Dialog
        :visible="visible"
        modal
        :closable="false"
        :draggable="false"
        :dismissable-mask="!busy"
        :close-on-escape="!busy"
        role="alertdialog"
        :aria-labelledby="titleId"
        :style="{ width: 'min(30rem, calc(100vw - 2rem))' }"
        @update:visible="(v: boolean) => emit('update:visible', v)"
    >
        <template #container>
            <form class="p-5" novalidate data-testid="worker-off-dialog" @submit.prevent="submit">
                <h3 :id="titleId" class="text-base font-semibold">{{ t('batch.workerOffTitle', { n: jobs.length }) }}</h3>
                <p class="mt-1.5 text-sm leading-relaxed text-muted-color">
                    {{ t('batch.workerOffLead') }}
                    <strong v-if="needsReason" class="text-color">{{ t('batch.workerOffResume') }}</strong>
                </p>

                <!-- 묶음별 — 무엇이 멈추는지 -->
                <div class="mt-3 flex flex-col gap-2 rounded-md border border-surface-200 px-3 py-2.5 dark:border-surface-700">
                    <div v-for="slice in slices" :key="slice.group" class="flex flex-col gap-0.5">
                        <div class="text-[13px] leading-relaxed">
                            <strong :class="slice.group === 'BUSINESS' ? 'text-orange-600 dark:text-orange-400' : ''">{{ t('batch.workerGroupCount', { group: UtilWorkerJobMessages.groupLabel(t, slice.group), n: slice.jobs.length }) }}</strong>
                            — {{ slice.jobs.map((job) => job.name).join(', ') }}
                        </div>
                        <div class="text-[11px] leading-relaxed text-muted-color">{{ UtilWorkerJobMessages.groupOffEffect(t, slice.group) }}</div>
                    </div>
                </div>

                <LabeledField v-if="needsReason" class="mt-4" :label="t('batch.workerReason')" :hint="t('batch.paramRequired')" :help="t('batch.workerReasonHelp')" :error="fieldErrors.reason">
                    <template #default="{ id, describedBy, invalid }">
                        <InputText
                            :id="id"
                            v-model="reason"
                            name="reason"
                            fluid
                            autocomplete="off"
                            :maxlength="UtilWorkerJob.REASON_MAX"
                            :placeholder="t('batch.workerReasonPlaceholder')"
                            :disabled="busy"
                            :invalid="invalid"
                            :aria-describedby="describedBy"
                            autofocus
                            data-testid="worker-off-reason"
                        />
                    </template>
                </LabeledField>

                <Message v-if="error" class="mt-3" severity="error" size="small" variant="simple" :closable="false">{{ error }}</Message>

                <div class="mt-5 flex gap-2">
                    <!-- 이유를 받을 때는 그 칸에, 아니면 업무가 멈추는 동작이라 취소에 처음 초점을 둔다 -->
                    <Button type="button" :label="t('common.cancel')" severity="secondary" variant="outlined" class="flex-1" :autofocus="!needsReason" :disabled="busy" @click="emit('update:visible', false)" />
                    <Button type="submit" :label="t('batch.bulkOff', { n: jobs.length })" severity="danger" class="flex-1" :loading="busy" :disabled="!canSubmit" data-testid="worker-off-submit" />
                </div>
            </form>
        </template>
    </Dialog>
</template>

<script setup lang="ts">
import type { WorkerJobView } from '~/composables/batch/api/useWorkerJobApi.types';
import UtilWorkerJob from '~/utils/util-worker-job';
import UtilWorkerJobMessages from '~/utils/util-worker-job-messages';

interface Props {
    visible: boolean;
    /** 끌 작업 — 열려 있는 동안 바뀌지 않는 값(열 때의 목록 줄) */
    jobs?: WorkerJobView[];
    busy?: boolean;
    /** 칸에 붙지 않는 오류 */
    error?: string;
    /** 서버가 준 칸별 오류 — `reason` */
    fieldErrors?: Record<string, string>;
}

const props = withDefaults(defineProps<Props>(), { jobs: () => [], busy: false, error: '', fieldErrors: () => ({}) });
const emit = defineEmits<{ 'update:visible': [visible: boolean]; submit: [reason: string] }>();

const { t } = useI18n();
const titleId = useId();

const reason = ref('');

/** 열 때마다 비운다 — 앞에 적던 이유가 다음 끄기에 딸려 가면 안 된다 */
watch(
    () => props.visible,
    (open) => {
        if (open) reason.value = '';
    },
);

const slices = computed(() => UtilWorkerJob.byGroup(props.jobs));
const needsReason = computed(() => UtilWorkerJob.needsReason(props.jobs));
const trimmed = computed(() => reason.value.trim());
const canSubmit = computed(() => !props.busy && props.jobs.length > 0 && (!needsReason.value || trimmed.value !== ''));

function submit(): void {
    if (!canSubmit.value) return;
    emit('submit', needsReason.value ? trimmed.value : '');
}
</script>
