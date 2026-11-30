<template>
    <!--
        회원 관리 표 위 「N명 선택」 줄(아이로빗 추가 2026-11-30 — member-bulk-actions-contract). 표에서 체크한 회원에게 한 번에 [제재·정지](`sanction.manage`)·[강제 탈퇴](`member.withdraw`).
        권한이 없는 단추는 보이지 않는다. 한 번에 최대 `max`명 — 넘으면 단추를 끄고 안내한다. [선택 해제]는 모두 비운다(다른 쪽에서 고른 회원까지).
    -->
    <div class="flex flex-wrap items-center gap-x-3 gap-y-2 rounded-xl border border-primary bg-primary-50 px-3 py-2 dark:bg-primary-950" role="region" :aria-label="t('member.bulk.barLabel')">
        <span class="text-[13px] font-semibold" aria-live="polite">{{ t('member.bulk.selected', { n: count }) }}</span>
        <span v-if="over" class="text-xs text-red-600 dark:text-red-400">{{ t('member.bulk.overMax', { max }) }}</span>
        <span v-else class="text-xs text-muted-color max-sm:hidden">{{ t('member.bulk.pageHint') }}</span>
        <div class="ml-auto flex flex-wrap items-center gap-2">
            <Button v-if="canSanction" type="button" :label="t('member.bulk.sanction')" icon="pi pi-ban" size="small" severity="warn" :disabled="over" @click="emit('sanction')" />
            <Button v-if="canWithdraw" type="button" :label="t('member.bulk.withdraw')" icon="pi pi-user-minus" size="small" severity="danger" :disabled="over" @click="emit('withdraw')" />
            <Button type="button" :label="t('member.bulk.clear')" size="small" severity="secondary" variant="text" @click="emit('clear')" />
        </div>
    </div>
</template>

<script setup lang="ts">
interface Props {
    count: number;
    max: number;
    canSanction: boolean;
    canWithdraw: boolean;
}

const props = defineProps<Props>();
const emit = defineEmits<{ sanction: []; withdraw: []; clear: [] }>();

const { t } = useI18n();
const over = computed(() => props.count > props.max);
</script>
