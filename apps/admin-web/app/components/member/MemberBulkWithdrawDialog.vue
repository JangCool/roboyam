<template>
    <!--
        여러 회원 한 번에 강제 탈퇴(삭제) — 아이로빗 추가 2026-11-30(member-bulk-actions-contract). 회원 한 명의 강제 탈퇴(`MemberForceWithdrawDialog`)와 같은 칸: 사유 종류 + 운영 메모 5~500자.
        회원마다 같은 서비스로 처리한다 — 남은 일(배송·환불·광고 등)이 있는 회원은 「탈퇴 진행 중」이 되고, 이미 탈퇴한 회원은 건너뛴다. 결과는 회원별로 따로 보인다.
        되돌릴 수 없어서 「N명 탈퇴」를 그대로 쳐야 진행한다. 운영자가 강제한 탈퇴는 대리 취소할 수 없다. 권한 `member.withdraw`. 서버 호출은 부모.
    -->
    <Dialog :visible="visible" modal :draggable="false" :header="t('member.bulk.withdrawTitle', { n: count })" :style="{ width: 'min(36rem, calc(100vw - 2rem))' }" @update:visible="(v: boolean) => emit('update:visible', v)">
        <form :id="formId" class="flex flex-col gap-4" novalidate @submit.prevent="submit">
            <Message severity="warn" size="small">{{ t('member.bulk.withdrawWarn') }}</Message>

            <!-- 고른 회원 -->
            <div class="flex flex-col gap-1.5">
                <span class="text-sm font-medium">{{ t('member.bulk.targetsLabel', { n: count }) }}</span>
                <p class="m-0 max-h-24 overflow-y-auto rounded-lg border border-(--line) px-3 py-2 text-[13px] leading-relaxed text-muted-color">{{ names.join(', ') }}</p>
            </div>

            <!-- 사유 종류 -->
            <fieldset class="m-0 min-w-0 border-0 p-0">
                <legend class="mb-1.5 p-0 text-sm font-medium">{{ t('memberWithdrawal.force.reasonKindLabel') }}</legend>
                <div class="grid gap-2 sm:grid-cols-2">
                    <label
                        v-for="option in REASON_KINDS"
                        :key="option"
                        class="flex cursor-pointer items-center gap-2.5 rounded-lg border px-3 py-2 text-sm"
                        :class="reasonKind === option ? 'border-primary bg-primary-50 font-semibold dark:bg-primary-950' : 'border-(--line)'"
                    >
                        <RadioButton v-model="reasonKind" :value="option" :name="`${formId}-kind`" :disabled="busy" />
                        {{ t(`memberWithdrawal.force.reasonKind.${option}`) }}
                    </label>
                </div>
            </fieldset>

            <LabeledField :label="t('memberWithdrawal.force.memoLabel')" :hint="t('memberWithdrawal.force.memoHint', { min: FORCE_WITHDRAW_MEMO_MIN, max: FORCE_WITHDRAW_MEMO_MAX })" :help="t('member.bulk.memoHelp')" :error="memoError">
                <template #default="{ id, describedBy, invalid }">
                    <Textarea :id="id" v-model="memo" rows="3" auto-resize fluid :maxlength="FORCE_WITHDRAW_MEMO_MAX" :disabled="busy" :invalid="invalid" :aria-describedby="describedBy" aria-required="true" />
                </template>
            </LabeledField>

            <LabeledField :label="t('member.bulk.confirmLabel', { text: confirmPhrase })" :error="confirmError">
                <template #default="{ id, describedBy, invalid }">
                    <InputText :id="id" v-model="confirmText" autocomplete="off" :placeholder="confirmPhrase" :disabled="busy" :invalid="invalid" :aria-describedby="describedBy" fluid />
                </template>
            </LabeledField>

            <Message v-if="error" severity="error" size="small" role="alert">{{ error }}</Message>
        </form>

        <template #footer>
            <Button type="button" :label="t('common.cancel')" severity="secondary" variant="text" :disabled="busy" @click="emit('update:visible', false)" />
            <Button type="submit" :form="formId" :label="t('member.bulk.withdrawSubmit', { n: count })" icon="pi pi-user-minus" severity="danger" :loading="busy" />
        </template>
    </Dialog>
</template>

<script setup lang="ts">
import type { MemberBulkWithdrawRequest } from '~/composables/member/api/useMemberBulkApi.types';
import { FORCE_WITHDRAW_MEMO_MAX, FORCE_WITHDRAW_MEMO_MIN, type ForceWithdrawReasonKind } from '~/composables/member/api/useMemberWithdrawalApi.types';

interface Props {
    visible: boolean;
    count: number;
    /** 고른 회원 닉네임 */
    names: string[];
    busy: boolean;
    error: string;
}

const props = defineProps<Props>();
const emit = defineEmits<{ 'update:visible': [value: boolean]; submit: [body: Omit<MemberBulkWithdrawRequest, 'memberNos'>] }>();

const REASON_KINDS: readonly ForceWithdrawReasonKind[] = ['POLICY_VIOLATION', 'UNDER_14', 'ON_BEHALF', 'OTHER'];

const { t } = useI18n();
const formId = useId();

const reasonKind = ref<ForceWithdrawReasonKind>('POLICY_VIOLATION');
const memo = ref('');
const confirmText = ref('');
const tried = ref(false);

watch(
    () => props.visible,
    (open) => {
        if (!open) return;
        reasonKind.value = 'POLICY_VIOLATION';
        memo.value = '';
        confirmText.value = '';
        tried.value = false;
    },
);

const confirmPhrase = computed(() => t('member.bulk.withdrawPhrase', { n: props.count }));
const memoError = computed(() => {
    const length = memo.value.trim().length;
    return tried.value && (length < FORCE_WITHDRAW_MEMO_MIN || length > FORCE_WITHDRAW_MEMO_MAX) ? t('member.bulk.memoRange', { min: FORCE_WITHDRAW_MEMO_MIN, max: FORCE_WITHDRAW_MEMO_MAX }) : '';
});
const confirmError = computed(() => (tried.value && confirmText.value.trim() !== confirmPhrase.value ? t('member.bulk.confirmMismatch') : ''));

function submit(): void {
    tried.value = true;
    if (memoError.value || confirmError.value) return;
    emit('submit', { reasonKind: reasonKind.value, memo: memo.value.trim(), confirmCount: props.count });
}
</script>
