<template>
    <!-- 여러 회원 한 번에 처리한 결과 — 회원별 결과(처리함 · 탈퇴 진행 중 · 건너뜀 · 실패)와 합계. 닫으면 부모가 목록을 다시 받는다 -->
    <Dialog :visible="visible" modal :draggable="false" :header="title" :style="{ width: 'min(34rem, calc(100vw - 2rem))' }" @update:visible="(v: boolean) => emit('update:visible', v)">
        <div v-if="result" class="flex flex-col gap-3">
            <div class="flex flex-wrap gap-2">
                <Tag v-for="outcome in OUTCOMES.filter((o) => result!.counts[o] > 0)" :key="outcome" :value="t('member.bulk.outcomeCount', { name: t(`member.bulk.outcome.${outcome}`), n: result.counts[outcome] })" :severity="SEVERITY[outcome]" />
            </div>
            <ul class="m-0 max-h-72 list-none overflow-y-auto rounded-lg border border-(--line) p-0">
                <li v-for="line in result.lines" :key="line.memberNo" class="flex items-center gap-3 border-b border-(--line) px-3 py-1.5 last:border-b-0">
                    <span class="min-w-0 flex-1 truncate text-[13px]">{{ line.nickname }}</span>
                    <SanctionTag v-if="line.kind" type="kind" :kind="line.kind" />
                    <span v-if="line.message" class="shrink-0 text-xs text-muted-color">{{ messageOf(line.message) }}</span>
                    <Tag :value="t(`member.bulk.outcome.${line.outcome}`)" :severity="SEVERITY[line.outcome]" class="shrink-0" />
                </li>
            </ul>
        </div>
        <template #footer>
            <Button type="button" :label="t('common.close')" @click="emit('update:visible', false)" />
        </template>
    </Dialog>
</template>

<script setup lang="ts">
import type { MemberBulkOutcome, MemberBulkResult } from '~/composables/member/api/useMemberBulkApi.types';

interface Props {
    visible: boolean;
    title: string;
    result: MemberBulkResult | null;
}

defineProps<Props>();
const emit = defineEmits<{ 'update:visible': [value: boolean] }>();

const OUTCOMES: readonly MemberBulkOutcome[] = ['DONE', 'PENDING', 'SKIPPED', 'FAILED'];
const SEVERITY: Record<MemberBulkOutcome, 'success' | 'warn' | 'secondary' | 'danger'> = { DONE: 'success', PENDING: 'warn', SKIPPED: 'secondary', FAILED: 'danger' };
const SKIP_KEYS = ['WITHDRAWN', 'ALREADY_BANNED', 'SUSPENDED_ONLY_BAN', 'STEP_TOO_LOW', 'BAN_PERMISSION'];

const { t } = useI18n();

/** 건너뛴 까닭 코드는 화면 문구로, 그 밖은 서버 문구 그대로 */
function messageOf(message: string): string {
    return SKIP_KEYS.includes(message) ? t(`member.bulk.skip.${message}`) : message;
}
</script>
