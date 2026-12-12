<template>
    <!--
        질문·답변 답의 채택 표시(시안 `design/maker-area-mockup` ③) — 답 작성자 줄 오른쪽 위(`CommentItem` 의 `header-end` 슬롯).
          채택한 답: 초록 「✓ 채택됨」(채운 칩 — 글자가 늘 있다) + 글쓴이가 아직 바꿀 수 있으면(`cancelable`) 「n월 n일 hh:mm까지」 · 「채택 취소」(테두리 작은 단추).
          그 밖의 답: `action` 이 「채택하기」(아직 채택 없음) 또는 「이 답으로 바꾸기」(24시간 안 한 번)면 초록 테두리 작은 단추, 없으면 그리지 않는다.
        AI 첫 답 칸(`LabVerifyPanel`)과 사람 답(일반 댓글 `CommentSection` `answerPick`)이 같이 쓴다. 판정(누가 무엇을 할 수 있나 — `UtilLab.pickAction`)과 확인창은 부르는 쪽. 세로 맞춤 components.md 2-4.
    -->
    <span v-if="picked || action" class="inline-flex shrink-0 flex-wrap items-center justify-end gap-1.5">
        <span
            v-if="picked"
            class="inline-flex shrink-0 items-baseline justify-center gap-1 whitespace-nowrap rounded bg-green-600 px-1.5 py-1 text-[0.6875rem] font-semibold leading-none text-white dark:bg-green-500 dark:text-green-950"
            data-testid="lab-answer-picked"
        >
            <i class="pi pi-check text-[0.625rem]" aria-hidden="true" /><span class="chip-label">{{ t('lab.verifyPicked') }}</span>
        </span>
        <template v-if="picked && cancelable">
            <span v-if="untilLabel" class="whitespace-nowrap text-[0.6875rem] text-muted-color" data-testid="lab-answer-change-until">{{ t('lab.verifyChangeUntil', { at: untilLabel }) }}</span>
            <button
                type="button"
                class="inline-flex min-h-7 shrink-0 items-center whitespace-nowrap rounded-md border border-surface px-2 text-xs font-semibold text-muted-color hover:text-color focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary disabled:opacity-60"
                :disabled="busy"
                data-testid="lab-answer-unpick"
                @click="$emit('unpick')"
            >
                {{ t('lab.verifyUnpick') }}
            </button>
        </template>
        <button
            v-if="!picked && action"
            type="button"
            class="inline-flex min-h-7 shrink-0 items-center whitespace-nowrap rounded-md border border-green-500 px-2 text-xs font-semibold text-green-700 hover:bg-green-50 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary disabled:opacity-60 dark:border-green-600 dark:text-green-400 dark:hover:bg-green-950/40"
            :disabled="busy"
            :data-testid="action === 'CHANGE' ? 'lab-answer-change' : 'lab-answer-pick'"
            @click="$emit('pick')"
        >
            {{ action === 'CHANGE' ? t('lab.verifyChange') : t('lab.verifyPick') }}
        </button>
    </span>
</template>

<script setup lang="ts">
import type { QaPickAction } from '~/utils/util-lab';

interface Props {
    /** 이 답이 채택됐다 */
    picked?: boolean;
    /** 이 답에 놓을 단추 — 「채택하기」 · 「이 답으로 바꾸기」 · 없음(부르는 쪽이 `UtilLab.pickAction` 으로 판정) */
    action?: QaPickAction | null;
    /** 채택된 이 답을 글쓴이가 아직 취소할 수 있다(서버 `canChange`) */
    cancelable?: boolean;
    /** 바꾸기·취소 마감(서버 `changeUntil`, ISO) */
    changeUntil?: string | null;
    /** 채택을 보내는 중 */
    busy?: boolean;
}

const props = withDefaults(defineProps<Props>(), { picked: false, action: null, cancelable: false, changeUntil: null, busy: false });

defineEmits<{ pick: []; unpick: [] }>();

const { t } = useI18n();
const time = useDisplayTime();
const untilLabel = computed(() => (props.changeUntil ? time.value.shortDateTime(props.changeUntil) : ''));
</script>
