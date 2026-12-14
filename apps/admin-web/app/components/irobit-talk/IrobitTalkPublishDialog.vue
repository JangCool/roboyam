<template>
    <!--
        IROBIT 한 줄 토크 질문 올리기 창 — 두 쓰임:
          · 「질문 직접 쓰기」·「새 질문 올리기」(`candidate` 없음): 주제 · 올릴 게시판 · 질문 → 페이지가 `POST /publish`
          · 「고쳐서 올리기」(`candidate` 있음): 후보의 주제는 보이기만 하고 게시판 · 문장을 고친다 → 페이지가 `POST /candidates/{id}/publish`
        올리면 로그인한 운영자에 연결된 운영자 회원 계정(아이로빗) 이름으로 그 게시판에 「IROBIT 한 줄 토크」 말머리 글이 바로 올라간다 — 창이 그 사실을 안내한다.
        화면 검사(`UtilIrobitTalk.problems` — 1~100자 · 게시판 필수)는 미리 알려 주는 것이고, 서버가 거절한 칸(`fields.body|boardId|topic`)은 그 칸 아래에 서버 문구 그대로, 나머지는 아래 한 줄.
        서버 호출은 페이지가 `submit` 을 받아 한다. 열 때마다 입력을 새로 채운다.
    -->
    <Dialog
        :visible="visible"
        modal
        :draggable="false"
        :header="candidate ? t('irobitTalk.editPublishTitle') : t('irobitTalk.writeTitle')"
        :style="{ width: 'min(36rem, calc(100vw - 2rem))' }"
        @update:visible="(v: boolean) => emit('update:visible', v)"
    >
        <form :id="formId" class="flex flex-col gap-4" novalidate @submit.prevent="submit">
            <p class="m-0 text-xs leading-relaxed text-muted-color">{{ t('irobitTalk.publishLead') }}</p>

            <!-- 주제 — 후보를 고쳐 올릴 때는 후보의 주제를 보이기만 -->
            <div class="flex flex-col gap-1.5">
                <span :id="`${formId}-topic`" class="text-sm font-medium">{{ t('irobitTalk.topicLabel') }}</span>
                <div v-if="candidate" class="flex items-center gap-2">
                    <IrobitTalkTopicChip :topic="candidate.topic" soft />
                </div>
                <SelectButton
                    v-else
                    v-model="form.topic"
                    :options="topicOptions"
                    option-label="label"
                    option-value="value"
                    :allow-empty="false"
                    size="small"
                    :aria-labelledby="`${formId}-topic`"
                    :disabled="saving"
                    @update:model-value="onTopic"
                />
                <small v-if="serverErrors?.topic" class="text-xs text-red-600 dark:text-red-400">{{ serverErrors.topic }}</small>
            </div>

            <!-- 올릴 게시판 — 그 주제에 묶인 게시판(가젯 설정)을 앞에 -->
            <div class="flex flex-col gap-1.5">
                <label :for="`${formId}-board`" class="text-sm font-medium">{{ t('irobitTalk.boardLabel') }}</label>
                <Select
                    v-model="form.boardId"
                    :input-id="`${formId}-board`"
                    :options="boardChoices"
                    option-label="label"
                    option-value="value"
                    filter
                    :placeholder="t('irobitTalk.boardPlaceholder')"
                    :empty-message="t('irobitTalk.boardEmpty')"
                    :invalid="Boolean(boardShown)"
                    :disabled="saving"
                    class="w-full"
                />
                <small v-if="boardShown" class="text-xs text-red-600 dark:text-red-400">{{ boardShown }}</small>
            </div>

            <!-- 질문 — 100자 한 줄 -->
            <div class="flex flex-col gap-1.5">
                <label :for="`${formId}-body`" class="text-sm font-medium">{{ t('irobitTalk.bodyLabel') }}</label>
                <Textarea
                    :id="`${formId}-body`"
                    v-model="form.body"
                    rows="2"
                    auto-resize
                    :maxlength="UtilIrobitTalk.BODY_MAX"
                    :placeholder="t('irobitTalk.bodyPlaceholder')"
                    :invalid="Boolean(bodyShown)"
                    :disabled="saving"
                    :aria-describedby="`${formId}-body-count`"
                    class="w-full"
                />
                <div class="flex items-start justify-between gap-3">
                    <small v-if="bodyShown" class="text-xs text-red-600 dark:text-red-400">{{ bodyShown }}</small>
                    <small v-else class="text-xs leading-relaxed text-muted-color">{{ t('irobitTalk.bodyHint') }}</small>
                    <small :id="`${formId}-body-count`" class="shrink-0 text-xs tabular-nums text-muted-color">{{ form.body.trim().length }} / {{ UtilIrobitTalk.BODY_MAX }}</small>
                </div>
            </div>

            <Message v-if="formError" severity="error" variant="simple" size="small" role="alert">{{ formError }}</Message>
        </form>
        <template #footer>
            <Button type="button" :label="t('common.cancel')" severity="secondary" variant="text" :disabled="saving" @click="emit('update:visible', false)" />
            <Button type="submit" :form="formId" icon="pi pi-send" :label="t('irobitTalk.publish')" :loading="saving" />
        </template>
    </Dialog>
</template>

<script setup lang="ts">
import type { IrobitTalkCandidate, IrobitTalkTopic } from '~/composables/content/api/useIrobitTalkApi.types';
import { IROBIT_TALK_TOPICS } from '~/composables/content/api/useIrobitTalkApi.types';
import type { IrobitTalkPublishInput } from '~/components/irobit-talk/IrobitTalkPublishDialog.types';
import type { IrobitTalkBoardOption } from '~/utils/util-irobit-talk';
import UtilIrobitTalk from '~/utils/util-irobit-talk';
import UtilIrobitTalkMessages from '~/utils/util-irobit-talk-messages';

interface Props {
    visible: boolean;
    /** 고쳐서 올릴 후보(없으면 직접 쓰기) */
    candidate?: IrobitTalkCandidate | null;
    /** 직접 쓰기의 처음 주제 · 게시판(「새 질문 올리기」는 그 칸의 주제·게시판) */
    topic?: IrobitTalkTopic | null;
    boardId?: string | null;
    /** 고를 게시판 */
    boards?: IrobitTalkBoardOption[];
    saving?: boolean;
    /** 서버가 거절한 칸 — `fields` 그대로 */
    serverErrors?: Record<string, string> | null;
    /** 칸에 붙지 않는 서버 오류 한 줄 */
    formError?: string;
}

const props = withDefaults(defineProps<Props>(), { candidate: null, topic: null, boardId: null, boards: () => [], saving: false, serverErrors: null, formError: '' });
const emit = defineEmits<{ (e: 'update:visible', value: boolean): void; (e: 'submit', value: IrobitTalkPublishInput): void }>();

const { t } = useI18n();
const formId = useId();

const form = reactive<{ topic: IrobitTalkTopic; boardId: string | null; body: string }>({ topic: 'COMMUNITY', boardId: null, body: '' });
const submitted = ref(false);

// 열 때마다 새로 채운다 — 후보면 그 문장·게시판, 직접 쓰기면 받은 주제의 처음 게시판
watch(
    () => props.visible,
    (open) => {
        if (!open) return;
        const c = props.candidate;
        form.topic = c?.topic ?? props.topic ?? 'COMMUNITY';
        form.body = c?.body ?? '';
        form.boardId = c?.board?.id ?? props.boardId ?? UtilIrobitTalk.firstBoard(props.boards, form.topic);
        submitted.value = false;
    },
    { immediate: true },
);

const topicOptions = computed(() => IROBIT_TALK_TOPICS.map((value) => ({ value, label: t(`irobitTalk.topic.${value}`) })));

/** 주제를 바꾸면 그 주제의 처음 게시판으로(지금 게시판이 그 주제에 묶여 있으면 그대로) */
function onTopic(topic: IrobitTalkTopic): void {
    const current = props.boards.find((o) => o.value === form.boardId);
    if (current?.topics.includes(topic)) return;
    form.boardId = UtilIrobitTalk.firstBoard(props.boards, topic) ?? form.boardId;
}

const boardChoices = computed(() => {
    const list = UtilIrobitTalk.boardsFor(props.boards, props.candidate ? props.candidate.topic : form.topic);
    // 후보의 게시판이 목록에 없으면(꺼짐·권한) 그 이름으로 남겨 보인다
    const own = props.candidate?.board;
    if (own && !list.some((o) => o.value === own.id)) list.unshift({ value: own.id, label: own.name, topics: [] });
    return list;
});

const problems = computed(() => UtilIrobitTalk.problems(form.body, form.boardId));
const bodyProblem = computed(() => problems.value.find((p) => p !== 'BOARD_REQUIRED') ?? null);
const boardShown = computed(() => (submitted.value && problems.value.includes('BOARD_REQUIRED') ? UtilIrobitTalkMessages.formProblem(t, 'BOARD_REQUIRED') : (props.serverErrors?.boardId ?? '')));
const bodyShown = computed(() => (submitted.value && bodyProblem.value ? UtilIrobitTalkMessages.formProblem(t, bodyProblem.value) : (props.serverErrors?.body ?? '')));

function submit(): void {
    submitted.value = true;
    if (problems.value.length || !form.boardId || props.saving) return;
    emit('submit', { topic: props.candidate ? props.candidate.topic : form.topic, boardId: form.boardId, body: form.body.trim() });
}
</script>
