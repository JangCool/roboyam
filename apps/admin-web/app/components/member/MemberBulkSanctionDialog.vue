<template>
    <!--
        여러 회원 한 번에 제재·정지(아이로빗 추가 2026-11-30 — member-bulk-actions-contract). 회원 관리 표에서 고른 회원에게 같은 사유로 준다.
        방식: 각자 다음 단계(기본 — 경고부터 회원마다 서버가 계산) · 정지 3일·7일·30일(모두 같은 기간) · 영구 정지.
        방식을 바꾸면 부모가 미리보기(`plan`)를 다시 받는다 — 회원마다 들어갈 제재 또는 건너뛸 까닭을 보인다. 건너뛰는 회원은 처리하지 않는다.
        영구 정지·단계 건너뛰기는 `sanction.ban`(`canBan`) — 없으면 그 방식은 고를 수 없고, 섞이는 회원은 건너뛴다. 영구 정지가 하나라도 들어가면 「영구 정지 N명」을 그대로 쳐야 한다.
        사유 1~500자는 회원 모두에게 그대로 전달된다. 서버 호출은 부모(`components.md`).
    -->
    <Dialog :visible="visible" modal :draggable="false" :header="t('member.bulk.sanctionTitle', { n: count })" :style="{ width: 'min(40rem, calc(100vw - 2rem))' }" @update:visible="(v: boolean) => emit('update:visible', v)">
        <form :id="formId" class="flex flex-col gap-4" novalidate @submit.prevent="submit">
            <!-- 방식 -->
            <fieldset class="m-0 min-w-0 border-0 p-0">
                <legend class="mb-1.5 p-0 text-sm font-medium">{{ t('member.bulk.modeLabel') }}</legend>
                <div class="grid gap-2 sm:grid-cols-2">
                    <label
                        v-for="option in MODES"
                        :key="option"
                        class="flex items-start gap-2.5 rounded-lg border px-3 py-2"
                        :class="[mode === option ? 'border-primary bg-primary-50 dark:bg-primary-950' : 'border-(--line)', modeDisabled(option) ? 'cursor-not-allowed opacity-50' : 'cursor-pointer', option === 'NEXT' ? 'sm:col-span-2' : '']"
                    >
                        <RadioButton :model-value="mode" :value="option" :name="`${formId}-mode`" :disabled="busy || modeDisabled(option)" class="mt-0.5" @update:model-value="setMode(option)" />
                        <span class="flex min-w-0 flex-col">
                            <span class="text-sm font-semibold">{{ t(`member.bulk.mode.${option}`) }}</span>
                            <span class="text-xs text-muted-color">{{ modeDisabled(option) ? t('member.bulk.needBan') : t(`member.bulk.modeDesc.${option}`) }}</span>
                        </span>
                    </label>
                </div>
            </fieldset>

            <!-- 미리보기 — 회원마다 -->
            <div class="flex flex-col gap-1.5">
                <div class="flex flex-wrap items-baseline justify-between gap-2">
                    <span class="text-sm font-medium">{{ t('member.bulk.planLabel') }}</span>
                    <span v-if="plan" class="text-xs text-muted-color">{{ t('member.bulk.planCount', { apply: plan.applyCount, skip: plan.lines.length - plan.applyCount }) }}</span>
                </div>
                <div class="max-h-56 overflow-y-auto rounded-lg border border-(--line)" :aria-busy="planning">
                    <div v-if="planning && !plan" class="flex flex-col gap-2 p-3" role="status" :aria-label="t('common.loading')">
                        <Skeleton v-for="n in 3" :key="n" height="1.75rem" />
                    </div>
                    <ul v-else-if="plan" class="m-0 list-none p-0" :class="planning ? 'opacity-60' : ''">
                        <li v-for="line in plan.lines" :key="line.memberNo" class="flex items-center gap-3 border-b border-(--line) px-3 py-1.5 last:border-b-0">
                            <span class="min-w-0 flex-1 truncate text-[13px]" :class="line.kind ? '' : 'text-muted-color'">{{ line.nickname }}</span>
                            <template v-if="line.kind">
                                <Tag v-if="line.skipStep" :value="t('member.bulk.skipStep')" severity="warn" class="text-[11px]!" />
                                <SanctionTag type="kind" :kind="line.kind" />
                            </template>
                            <span v-else class="shrink-0 text-xs text-muted-color">{{ t(`member.bulk.skip.${line.skipReason}`) }}</span>
                        </li>
                    </ul>
                </div>
            </div>

            <!-- 사유 -->
            <LabeledField :label="t('member.bulk.reasonLabel')" :hint="t('member.bulk.reasonHint', { max: REASON_MAX })" :help="t('member.bulk.reasonHelp')" :error="reasonError">
                <template #default="{ id, describedBy, invalid }">
                    <Textarea :id="id" v-model="reason" rows="3" auto-resize fluid :maxlength="REASON_MAX" :disabled="busy" :invalid="invalid" :aria-describedby="describedBy" aria-required="true" />
                </template>
            </LabeledField>

            <!-- 영구 정지가 섞이면 확인 글자 -->
            <LabeledField v-if="banCount > 0" :label="t('member.bulk.confirmLabel', { text: confirmPhrase })" :error="confirmError">
                <template #default="{ id, describedBy, invalid }">
                    <InputText :id="id" v-model="confirmText" autocomplete="off" :placeholder="confirmPhrase" :disabled="busy" :invalid="invalid" :aria-describedby="describedBy" fluid />
                </template>
            </LabeledField>

            <Message v-if="error" severity="error" size="small" role="alert">{{ error }}</Message>
        </form>

        <template #footer>
            <Button type="button" :label="t('common.cancel')" severity="secondary" variant="text" :disabled="busy" @click="emit('update:visible', false)" />
            <Button type="submit" :form="formId" :label="t('member.bulk.sanctionSubmit', { n: plan?.applyCount ?? 0 })" icon="pi pi-ban" severity="danger" :loading="busy" :disabled="planning || !plan || plan.applyCount === 0" />
        </template>
    </Dialog>
</template>

<script setup lang="ts">
import type { MemberBulkSanctionMode, MemberBulkSanctionPlan, MemberBulkSanctionRequest } from '~/composables/member/api/useMemberBulkApi.types';

interface Props {
    visible: boolean;
    count: number;
    plan: MemberBulkSanctionPlan | null;
    planning: boolean;
    busy: boolean;
    /** `sanction.ban` — 영구 정지·단계 건너뛰기 */
    canBan: boolean;
    error: string;
}

const props = defineProps<Props>();
const emit = defineEmits<{
    'update:visible': [value: boolean];
    mode: [mode: MemberBulkSanctionMode];
    submit: [body: Omit<MemberBulkSanctionRequest, 'memberNos'>];
}>();

const MODES: readonly MemberBulkSanctionMode[] = ['NEXT', 'SUSPEND_3', 'SUSPEND_7', 'SUSPEND_30', 'BAN'];
const REASON_MAX = 500;

const { t } = useI18n();
const formId = useId();

const mode = ref<MemberBulkSanctionMode>('NEXT');
const reason = ref('');
const confirmText = ref('');
const tried = ref(false);

watch(
    () => props.visible,
    (open) => {
        if (!open) return;
        mode.value = 'NEXT';
        reason.value = '';
        confirmText.value = '';
        tried.value = false;
        emit('mode', 'NEXT');
    },
);

function modeDisabled(option: MemberBulkSanctionMode): boolean {
    return option === 'BAN' && !props.canBan;
}

function setMode(option: MemberBulkSanctionMode): void {
    if (modeDisabled(option) || mode.value === option) return;
    mode.value = option;
    confirmText.value = '';
    emit('mode', option);
}

/** 영구 정지가 들어갈 회원 수 */
const banCount = computed(() => props.plan?.lines.filter((l) => l.kind === 'BAN').length ?? 0);
const confirmPhrase = computed(() => t('member.bulk.confirmPhrase', { n: banCount.value }));

const reasonError = computed(() => {
    const length = reason.value.trim().length;
    return tried.value && (length < 1 || length > REASON_MAX) ? t('member.bulk.reasonRequired') : '';
});
const confirmError = computed(() => (tried.value && banCount.value > 0 && confirmText.value.trim() !== confirmPhrase.value ? t('member.bulk.confirmMismatch') : ''));

function submit(): void {
    tried.value = true;
    if (reasonError.value || confirmError.value || !props.plan || props.plan.applyCount === 0 || props.planning) return;
    emit('submit', { mode: mode.value, reason: reason.value.trim(), confirmCount: banCount.value > 0 ? banCount.value : null });
}
</script>
