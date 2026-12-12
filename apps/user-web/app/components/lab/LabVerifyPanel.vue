<template>
    <!--
        질문·답변 글 보기의 AI 첫 답 칸(ai-robot-lab-contract 「질문·답변」, 시안 `design/maker-area-mockup` ③ · `design/lab-page-mockup/shots/6-verify-ai-answer.png`) — 본문 바로 다음(AI 연애상담소 칸 `CounselPanel` 자리와 같은 방식).
          서버 질문 칸(`GET /api/posts/{id}/qa`)의 AI 답 차례대로:
          · 답이 있다(`answer`): 파란 테두리 상자(채택하면 초록 테두리 — 사람 답의 채택 상자와 같은 색) · 맨 위 「AI 첫 답 — 맞는지 해 보고 알려 주세요」 → AI 답 하나(댓글 부품 `CommentItem` 그대로 —
            이름 옆 AI 배지 「AI · 모델」 + 「자동 답변」 · 시각, 작성자 줄 오른쪽 위 채택 단추 `LabAnswerPick`) → 「해 봤더니」 [✓ 됐어요 n](초록 테두리 알약) [✗ 안 됐어요 n](빨강). 숫자는 질문 상태와 상관없다.
          · 만드는 중(`WAITING`): 같은 상자에 「AI 가 답을 쓰고 있어요(보통 10분 안)」 자리 표시.
          · 달지 않음(`SKIPPED`): 하루 상한(`MEMBER_LIMIT`·`SITE_LIMIT`)이면 「오늘 AI 답 한도가 찼어요」 한 줄, 그 밖의 까닭은 칸을 그리지 않는다.
        사람 답은 아래 일반 댓글이 그린다(서버가 AI 답을 그 목록에서 뺀다). 채택은 글에 하나 — AI 답을 채택하면 사람 답에는 「이 답으로 바꾸기」만(24시간 안 한 번).
        됐어요·안 됐어요는 한 사람 하나(다시 누르면 취소, 다른 쪽을 누르면 옮긴다) — 비로그인은 눌러도 페이지가 로그인 안내. 누르기·추천·채택은 이벤트로 페이지에 올린다(응답 칸으로 다시 그린다). AI 답에는 답글 단추가 없다.
    -->
    <section
        v-if="qa && (qa.answer || qa.aiState === 'WAITING')"
        :aria-labelledby="headingId"
        class="my-2 rounded-xl border bg-surface-0 px-3.5 pt-3 dark:bg-surface-900/60"
        :class="[picked ? 'border-green-500 dark:border-green-600' : 'border-blue-300 dark:border-blue-800', qa.answer ? '' : 'pb-3']"
        data-testid="lab-verify-panel"
    >
        <h2 :id="headingId" class="m-0 text-[0.8125rem] font-semibold text-blue-700 dark:text-blue-300">{{ t('lab.verifyPanelTitle') }}</h2>

        <CommentItem v-if="qa.answer" :comment="qa.answer" @like="$emit('like')">
            <template #badges>
                <span aria-hidden="true">·</span>
                <span data-testid="lab-verify-auto">{{ t('lab.verifyAuto') }}</span>
            </template>
            <template v-if="picked || pickAction" #header-end>
                <LabAnswerPick :picked="picked" :action="pickAction" :cancelable="qa.canChange" :change-until="qa.changeUntil" :busy="busy" class="ml-auto" @pick="$emit('pick')" @unpick="$emit('unpick')" />
            </template>
            <template #after>
                <!-- 해 봤더니 — 됐어요 · 안 됐어요 -->
                <div class="mt-2 flex flex-wrap items-center gap-x-2 gap-y-1.5" role="group" :aria-label="t('lab.verifyTriedLabel')" data-testid="lab-verify-votes">
                    <span class="text-xs text-muted-color" aria-hidden="true">{{ t('lab.verifyTriedLabel') }}</span>
                    <button
                        v-for="v in VOTES"
                        :key="v.kind"
                        type="button"
                        class="inline-flex min-h-8 items-center gap-1 rounded-full border px-3 text-[0.8125rem] font-semibold focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary disabled:cursor-default disabled:opacity-60"
                        :class="qa.myVote === v.kind ? v.on : v.off"
                        :aria-pressed="qa.myVote === v.kind"
                        :aria-label="t('lab.verifyVoteAria', { name: t(v.label), n: count(v.kind) })"
                        :disabled="busy || (loggedIn && !qa.canVote)"
                        :data-testid="`lab-verify-${v.kind.toLowerCase()}`"
                        @click="$emit('vote', v.kind)"
                    >
                        <i :class="v.icon" class="text-[0.6875rem]" aria-hidden="true" />{{ t(v.label) }}
                        <span class="tabular-nums">{{ count(v.kind) }}</span>
                    </button>
                </div>
            </template>
        </CommentItem>

        <!-- AI 가 답을 쓰는 중 -->
        <p v-else class="m-0 mt-2 flex items-center gap-1.5 text-[0.8125rem] text-muted-color" role="status" data-testid="lab-verify-waiting">
            <i class="pi pi-spin pi-spinner text-[0.75rem]" aria-hidden="true" />{{ t('lab.verifyWaiting') }}
        </p>
    </section>

    <!-- AI 답을 달지 않았다 — 하루 상한이면 한 줄 안내(그 밖의 까닭은 그리지 않는다) -->
    <p v-else-if="limitReached" class="my-2 flex items-center gap-1.5 text-xs text-muted-color" data-testid="lab-verify-limit">
        <i class="pi pi-info-circle text-[0.75rem]" aria-hidden="true" />{{ t('lab.verifyLimitReached') }}
    </p>
</template>

<script setup lang="ts">
import type { PostQaView, QaVote } from '~/composables/lab/api/useQaApi.types';
import UtilLab from '~/utils/util-lab';

interface Props {
    qa: PostQaView | null;
    /** 보는 사람이 로그인했다 — 아니면 됐어요·안 됐어요를 눌러도 막지 않고 페이지가 로그인 안내 */
    loggedIn?: boolean;
    /** 채택·표를 보내는 중 */
    busy?: boolean;
}

const props = withDefaults(defineProps<Props>(), { loggedIn: false, busy: false });

defineEmits<{
    vote: [kind: QaVote];
    pick: [];
    unpick: [];
    like: [];
}>();

/** 두 단추 — 누르지 않았으면 색 테두리 알약, 눌렀으면 같은 색으로 채운다 */
const VOTES = [
    {
        kind: 'WORKED',
        label: 'lab.verifyWorked',
        icon: 'pi pi-check',
        off: 'border-green-500 text-green-700 hover:bg-green-50 dark:border-green-600 dark:text-green-400 dark:hover:bg-green-950/40',
        on: 'border-green-600 bg-green-600 text-white dark:border-green-500 dark:bg-green-500 dark:text-green-950',
    },
    {
        kind: 'FAILED',
        label: 'lab.verifyFailed',
        icon: 'pi pi-times',
        off: 'border-red-400 text-red-700 hover:bg-red-50 dark:border-red-600 dark:text-red-400 dark:hover:bg-red-950/40',
        on: 'border-red-600 bg-red-600 text-white dark:border-red-500 dark:bg-red-500 dark:text-red-950',
    },
] as const satisfies readonly { kind: QaVote; label: string; icon: string; off: string; on: string }[];

const { t } = useI18n();
const headingId = useId();

/** AI 첫 답이 채택됐다 */
const picked = computed(() => Boolean(props.qa?.answer && props.qa.pickedId === props.qa.answer.id));
/** AI 첫 답에 놓을 채택 단추 — 보이는 답일 때만 */
const pickAction = computed(() => {
    const qa = props.qa;
    return qa?.answer ? UtilLab.pickAction(qa, qa.answer.id, qa.answer.state === 'VISIBLE') : null;
});
/** 하루 상한(회원·사이트)에 걸려 AI 답을 달지 않았다 */
const limitReached = computed(() => props.qa?.aiState === 'SKIPPED' && (props.qa.skipReason === 'MEMBER_LIMIT' || props.qa.skipReason === 'SITE_LIMIT'));

function count(kind: QaVote): number {
    return kind === 'WORKED' ? (props.qa?.workedCount ?? 0) : (props.qa?.failedCount ?? 0);
}
</script>
