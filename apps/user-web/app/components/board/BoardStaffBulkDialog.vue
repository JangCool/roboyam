<template>
    <!--
        게시판 목록 일괄 처리 확인 창(매니저·스텝·운영자 회원 계정) — 「선택 삭제」·「선택 제재」가 연다. 세 단계: ① 입력·확인 → ② 처리 중(n/전체) → ③ 결과(처리됨 n · 못 함 n + 건마다 까닭).
        선택 삭제: 고른 글 수 · 사유 코드 4개(필수 — 단건 글 삭제와 같은 코드) · 「삭제하면 글마다 작성자에게 알림」 · 오늘 남은 글 처리 → [n개 삭제하기].
        선택 제재: 고른 글의 작성자 n명(회원은 한 번, 익명 글은 글마다 — 비회원·탈퇴 회원 글은 빼고 그 수를 알린다) · 단계(사람마다 권장 단계(기본) · 경고 · 1·3·7일) · 사유 코드 5개 · 덧붙임 0~200자(기타면 5자 이상) · 오늘 남은 제재 → [n명 제재하기].
        고른 수가 오늘 남은 한도보다 많으면 막지 않고 알린다(넘는 건은 서버가 한도 초과로 거절하고 결과에 남는다). 한도를 다 썼으면 제출 단추를 끈다.
        보내기·결과 계산은 부르는 화면이 한다(`useBoardStaffBulk`) — 여기는 그리기와 입력 검사만.
    -->
    <Dialog :visible="visible" modal :header="header" :closable="!running" :close-on-escape="!running" :style="{ width: 'min(28rem, calc(100vw - 2rem))' }" :draggable="false" @update:visible="close">
        <!-- ③ 결과 -->
        <div v-if="result" class="flex flex-col gap-3" data-testid="board-staff-bulk-result">
            <p class="m-0 text-sm font-semibold">
                {{ result.action === 'DELETE' ? t('boardStaffAction.bulkDeleteSummary', { done: result.done.length }) : t('boardStaffAction.bulkSanctionSummary', { done: result.done.length }) }}
                <span v-if="result.failed.length" class="text-red-600 dark:text-red-400"> · {{ t('boardStaffAction.bulkFailedSummary', { n: result.failed.length }) }}</span>
            </p>
            <ul class="m-0 flex max-h-72 list-none flex-col gap-1.5 overflow-y-auto p-0">
                <li v-for="line in [...result.failed, ...result.done]" :key="line.key" class="flex items-start gap-2 text-sm" :data-ok="line.ok ? 'true' : 'false'" data-testid="board-staff-bulk-line">
                    <i :class="line.ok ? 'pi pi-check text-green-600 dark:text-green-400' : 'pi pi-times text-red-600 dark:text-red-400'" class="mt-1 text-xs" aria-hidden="true" />
                    <span class="min-w-0 flex-1">
                        <span class="line-clamp-1 break-words [overflow-wrap:anywhere]">{{ line.label }}</span>
                        <span v-if="!line.ok" class="block text-xs text-red-600 dark:text-red-400">{{ line.message }}</span>
                        <span v-else-if="line.kind" class="block text-xs text-muted-color">{{ UtilBoardSanctionMessages.kindLabel(t, line.kind) }}</span>
                    </span>
                </li>
            </ul>
            <div class="flex justify-end border-t border-surface pt-3">
                <Button type="button" :label="t('common.close')" data-testid="board-staff-bulk-close" @click="close(false)" />
            </div>
        </div>

        <!-- ② 처리 중 -->
        <div v-else-if="running" class="flex flex-col gap-3 py-2" role="status" aria-live="polite" data-testid="board-staff-bulk-running">
            <p class="m-0 text-sm">{{ t('boardStaffAction.bulkRunning', { done: progress.done, total: progress.total }) }}</p>
            <ProgressBar :value="progress.total ? Math.round((progress.done / progress.total) * 100) : 0" :show-value="false" class="h-1.5" :aria-label="t('boardStaffAction.bulkRegion')" />
        </div>

        <!-- ① 입력·확인 -->
        <form v-else class="flex flex-col gap-4" novalidate data-testid="board-staff-bulk-form" @submit.prevent="onSubmit">
            <!-- 대상 -->
            <div class="rounded-lg border border-surface bg-surface-50 px-3 py-2.5 dark:bg-surface-800/60" data-testid="board-staff-bulk-target">
                <template v-if="action === 'DELETE'">
                    <p class="m-0 text-sm font-semibold">{{ t('boardStaffAction.bulkDeleteQuestion', { n: posts.length }) }}</p>
                    <ul class="m-0 mt-1.5 list-none p-0 text-xs text-muted-color">
                        <li v-for="p in posts.slice(0, PREVIEW_LINES)" :key="p.id" class="line-clamp-1 break-words [overflow-wrap:anywhere]">· {{ p.title }}</li>
                        <li v-if="posts.length > PREVIEW_LINES">{{ t('boardStaffAction.bulkMore', { n: posts.length - PREVIEW_LINES }) }}</li>
                    </ul>
                </template>
                <template v-else>
                    <p class="m-0 text-sm font-semibold">{{ t('boardStaffAction.bulkSanctionTargets', { posts: posts.length, n: plan.targets.length }) }}</p>
                    <p v-if="plan.targets.length" class="m-0 mt-1 line-clamp-2 text-xs text-muted-color">{{ targetNames }}</p>
                    <p v-if="excluded" class="m-0 mt-1 text-xs text-amber-700 dark:text-amber-400" data-testid="board-staff-bulk-excluded">{{ t('boardStaffAction.bulkSanctionExcluded', { n: excluded }) }}</p>
                </template>
            </div>

            <Message v-if="action === 'SANCTION' && plan.targets.length === 0" severity="warn" :closable="false" size="small">{{ t('boardStaffAction.bulkNoTargets') }}</Message>

            <template v-else>
                <!-- 제재 단계 — 사람마다 권장 단계(기본) 또는 모두 같은 단계 -->
                <fieldset v-if="action === 'SANCTION'" class="m-0 flex flex-col gap-2 border-0 p-0">
                    <legend class="mb-1 text-sm font-medium">{{ t('boardSanction.kindLegend') }}</legend>
                    <div class="grid grid-cols-2 gap-2">
                        <label
                            v-for="s in STEPS"
                            :key="s"
                            class="flex cursor-pointer items-center gap-2 rounded-lg border px-2.5 py-2 text-sm hover:bg-surface-100 dark:hover:bg-surface-800"
                            :class="[step === s ? 'border-primary bg-primary/5' : 'border-surface', s === 'RECOMMENDED' ? 'col-span-2' : '']"
                            :data-testid="`board-staff-bulk-step-${s}`"
                        >
                            <RadioButton v-model="step" :value="s" :input-id="`${baseId}-step-${s}`" name="board-staff-bulk-step" />
                            <span class="min-w-0 flex-1">{{ s === 'RECOMMENDED' ? t('boardStaffAction.bulkStepRecommended') : UtilBoardSanctionMessages.kindLabel(t, s) }}</span>
                        </label>
                    </div>
                    <p class="m-0 text-xs text-muted-color">{{ step === 'RECOMMENDED' ? t('boardStaffAction.bulkStepRecommendedHint') : t('boardStaffAction.bulkStepFixedHint') }}</p>
                </fieldset>

                <!-- 사유 코드(필수) -->
                <fieldset class="m-0 flex flex-col gap-1.5 border-0 p-0">
                    <legend class="mb-1 text-sm font-medium">{{ t('boardStaffAction.reasonLegend') }} <span class="text-red-600 dark:text-red-400" aria-hidden="true">*</span></legend>
                    <label v-for="r in reasons" :key="r" class="flex cursor-pointer items-center gap-2 text-sm" :data-testid="`board-staff-bulk-reason-${r}`">
                        <RadioButton v-model="reasonCode" :value="r" :input-id="`${baseId}-reason-${r}`" name="board-staff-bulk-reason" :invalid="Boolean(reasonError)" />
                        <span>{{ action === 'DELETE' ? UtilBoardStaffActionMessages.reasonLabel(t, r) : UtilBoardSanctionMessages.reasonLabel(t, r) }}</span>
                    </label>
                    <small v-if="reasonError" class="text-xs text-red-600 dark:text-red-400" role="alert">{{ reasonError }}</small>
                </fieldset>

                <!-- 제재 덧붙임 0~200자, 기타면 5자 이상 -->
                <LabeledField
                    v-if="action === 'SANCTION'"
                    :label="t('boardSanction.textLabel')"
                    :hint="reasonCode === 'OTHER' ? t('boardSanction.textHintOther') : t('boardSanction.textHint')"
                    :error="textError"
                >
                    <template #aside>
                        <span class="text-xs tabular-nums" :class="textProblem === 'TOO_LONG' ? 'font-semibold text-red-600 dark:text-red-400' : 'text-muted-color'">
                            {{ t('boardSanction.textCounter', { n: textLength, max: UtilBoardSanction.TEXT_MAX }) }}
                        </span>
                    </template>
                    <template #default="{ id, describedBy, invalid }">
                        <Textarea :id="id" v-model="text" rows="2" auto-resize fluid :invalid="invalid" :aria-describedby="describedBy" data-testid="board-staff-bulk-text" />
                    </template>
                </LabeledField>

                <p class="m-0 text-xs text-muted-color">{{ action === 'DELETE' ? t('boardStaffAction.bulkDeleteNotice') : t('boardStaffAction.bulkSanctionNotice') }} {{ t('boardStaffAction.noticePrivate') }}</p>
                <p v-if="overQuota" class="m-0 text-xs font-semibold text-amber-700 dark:text-amber-400" data-testid="board-staff-bulk-over-quota">
                    {{ t('boardStaffAction.bulkOverQuota', { n: quota?.remaining ?? 0 }) }}
                </p>
            </template>

            <div class="flex flex-wrap items-center justify-between gap-2 border-t border-surface pt-3">
                <span class="text-xs tabular-nums" :class="exhausted ? 'font-semibold text-red-600 dark:text-red-400' : 'text-muted-color'" data-testid="board-staff-bulk-quota">{{ quotaText }}</span>
                <div class="flex gap-2">
                    <Button type="button" :label="t('common.cancel')" severity="secondary" variant="text" @click="close(false)" />
                    <Button type="submit" :label="submitLabel" severity="danger" :disabled="exhausted || count === 0" data-testid="board-staff-bulk-submit" />
                </div>
            </div>
        </form>
    </Dialog>
</template>

<script setup lang="ts">
import type { BoardSanctionReasonCode, BoardStaffActionReasonCode, BoardStaffQuota } from '~/composables/board/api/useBoardStaffApi.types';
import { BOARD_SANCTION_KINDS, BOARD_SANCTION_REASONS, BOARD_STAFF_ACTION_REASONS } from '~/composables/board/api/useBoardStaffApi.types';
import type { PostRow } from '~/composables/board/api/usePostApi.types';
import type { BoardStaffBulkResult, BoardStaffBulkSanctionStep } from '~/composables/board/useBoardStaffBulk';
import type { BoardStaffBulkSanctionPlan } from '~/utils/util-board-staff-bulk';
import UtilBoardSanction from '~/utils/util-board-sanction';
import UtilBoardSanctionMessages from '~/utils/util-board-sanction-messages';
import UtilBoardStaffAction from '~/utils/util-board-staff-action';
import UtilBoardStaffActionMessages from '~/utils/util-board-staff-action-messages';

/** 대상 상자에 보일 글 제목 수 */
const PREVIEW_LINES = 5;
const STEPS: readonly BoardStaffBulkSanctionStep[] = ['RECOMMENDED', ...BOARD_SANCTION_KINDS];

interface Props {
    visible: boolean;
    action: 'DELETE' | 'SANCTION';
    /** 고른 글(고른 차례) */
    posts: PostRow[];
    /** 선택 제재 대상(작성자) — 선택 삭제면 쓰지 않는다 */
    plan: BoardStaffBulkSanctionPlan;
    /** 이 처리의 오늘 남은 한도(삭제 = 글 한도, 제재 = 제재 한도) — 모르면 null */
    quota?: BoardStaffQuota | null;
    /** 하루 한도 없음(운영자 회원 계정) */
    unlimited?: boolean;
    running?: boolean;
    progress?: { done: number; total: number };
    /** 다 돌린 결과 — 있으면 결과 단계 */
    result?: BoardStaffBulkResult | null;
}

const props = withDefaults(defineProps<Props>(), { quota: null, unlimited: false, running: false, progress: () => ({ done: 0, total: 0 }), result: null });

const emit = defineEmits<{
    'update:visible': [value: boolean];
    delete: [reasonCode: BoardStaffActionReasonCode];
    sanction: [payload: { step: BoardStaffBulkSanctionStep; reasonCode: BoardSanctionReasonCode; reasonText: string | null }];
}>();

const { t } = useI18n();
const baseId = useId();

const step = ref<BoardStaffBulkSanctionStep>('RECOMMENDED');
const reasonCode = ref<string | null>(null);
const text = ref('');
const tried = ref(false);

const reasons = computed<readonly string[]>(() => (props.action === 'DELETE' ? BOARD_STAFF_ACTION_REASONS : BOARD_SANCTION_REASONS));
/** 보낼 건 수 — 삭제는 글 수, 제재는 사람 수 */
const count = computed(() => (props.action === 'DELETE' ? props.posts.length : props.plan.targets.length));
const excluded = computed(() => props.plan.guestPosts + props.plan.withdrawnPosts);
const targetNames = computed(() => props.plan.targets.map((x) => (x.anonymous ? t('boardSanction.sealedTarget') : x.name)).join(', '));

const header = computed(() => {
    if (props.result) return t('boardStaffAction.bulkResultTitle');
    return props.action === 'DELETE' ? t('boardStaffAction.bulkDeleteTitle', { n: props.posts.length }) : t('boardStaffAction.bulkSanctionTitle', { n: props.plan.targets.length });
});
const submitLabel = computed(() => (props.action === 'DELETE' ? t('boardStaffAction.bulkDeleteSubmit', { n: count.value }) : t('boardStaffAction.bulkSanctionSubmit', { n: count.value })));

const exhausted = computed(() => Boolean(!props.unlimited && props.quota && props.quota.remaining <= 0));
const overQuota = computed(() => Boolean(!props.unlimited && props.quota && !exhausted.value && count.value > props.quota.remaining));
const quotaText = computed(() => {
    if (exhausted.value) return t('boardStaffAction.quotaEmpty');
    if (!props.quota && !props.unlimited) return '';
    const q = props.unlimited ? null : props.quota;
    return props.action === 'DELETE' ? UtilBoardStaffActionMessages.quotaLine(t, 'POST_DELETE', q) : UtilBoardSanctionMessages.quotaLine(t, q);
});

const reasonError = computed(() => (tried.value && !reasonCode.value ? t('boardStaffAction.reasonRequired') : ''));
const textLength = computed(() => UtilBoardSanction.textLength(text.value));
const textProblem = computed(() => (props.action === 'SANCTION' ? UtilBoardSanction.textProblem(text.value, UtilBoardSanction.isReasonCode(reasonCode.value) ? reasonCode.value : null) : null));
const textError = computed(() => {
    const problem = textProblem.value;
    if (!problem) return '';
    // 너무 긴 것은 바로, 기타 최소 글자는 제출을 눌러 본 뒤에
    return problem === 'TOO_LONG' || tried.value ? UtilBoardSanctionMessages.textProblem(t, problem, textLength.value) : '';
});

/** 열 때마다 처음부터 */
watch(
    () => props.visible,
    (open) => {
        if (!open) return;
        step.value = 'RECOMMENDED';
        reasonCode.value = null;
        text.value = '';
        tried.value = false;
    },
);

function close(value: boolean): void {
    if (props.running) return;
    emit('update:visible', value);
}

function onSubmit(): void {
    if (props.running || exhausted.value || count.value === 0) return;
    tried.value = true;
    const code = reasonCode.value;
    if (!code) return;
    if (props.action === 'DELETE') {
        if (UtilBoardStaffAction.isReasonCode(code)) emit('delete', code);
        return;
    }
    if (textProblem.value || !UtilBoardSanction.isReasonCode(code)) return;
    emit('sanction', { step: step.value, reasonCode: code, reasonText: UtilBoardSanction.textBody(text.value) });
}

</script>
