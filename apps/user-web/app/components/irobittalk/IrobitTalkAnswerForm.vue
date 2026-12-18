<template>
    <!--
        한 줄 토크 「한 줄로 답하기」 칸(irobit-talk-contract 「홈 가젯」) — 홈 가젯(`GadgetIrobitTalk`)과 홈 위 시트(`IrobitTalkSheet`)가 같이 쓴다. 동작은 `useIrobitTalkAnswer`.
          · 칸 안 왼쪽 앞에 이모지·로보티콘 고르기(사용자 2026-12-14) — 로보티콘은 칸에 넣지 않고 고르기 단추 자리에 그림으로 보였다가(한 답에 하나 — 다시 고르면 바뀌고 오른쪽 위 ✕ 로 뺀다) 보낼 때 글 뒤에 토큰(`:emo-ID:`)으로 붙는다(사용자 2026-12-18 — 칸이 글자 칸이라 토큰 글자가 그대로 보였다, 칸 아래 칩은 두지 않는다, 짤은 없음). 주식 질문이면 불장콘이 이모지 바로 옆.
            비회원도 연다 — 이모지만(로보티콘 팩은 회원 것이라 고르개가 「로그인하면…」 안내만).
          · 칸 · 「답하기」 높이 36px(사용자 2026-12-16 「입력창 높이 조금 줄여도」 — 40 → 36).
          · 오른쪽 주황 「답하기」. 100자(보이는 글자 수)를 넘으면 칸 아래 알림.
          · 비회원 칸 — 이름 · 비밀번호(수정·삭제용) · 자동입력 방지. 댓글 폼과 같은 부품(`BoardGuestFields` 의 `comment` 배치)을 위아래로.
        달면 `sent`(새 댓글) — 답 수·최근 답·목록은 부르는 쪽이 고친다.
    -->
    <div>
        <form class="flex items-center gap-2" :data-testid="`${testid}-form`" @submit.prevent="onSubmit">
            <label :for="inputId" class="sr-only">{{ placeholder || t('irobitTalk.answerPlaceholder') }}</label>
            <div class="relative min-w-0 flex-1">
                <span class="absolute left-1 top-1/2 z-[1] -translate-y-1/2">
                    <LazyEmoticonPicker
                        icon
                        :lead-pack="leadPack"
                        :disabled="answer.busy.value"
                        :image="pickedImage"
                        button-class="size-8! p-0! rounded-full!"
                        @emoji="insertEmoji"
                        @emoticon="pickEmoticon"
                    />
                    <!-- 고른 로보티콘 빼기 — 그림 오른쪽 위 작은 ✕ -->
                    <button
                        v-if="pickedImage"
                        type="button"
                        class="absolute -right-1 -top-1 grid size-4 cursor-pointer place-items-center rounded-full border-0 bg-surface-600 text-white hover:bg-surface-800 focus-visible:outline-2 focus-visible:outline-amber-600 dark:bg-surface-400 dark:text-surface-900"
                        :aria-label="t('emoticon.removeFromBody', { name: pickedImage.label })"
                        :data-testid="`${testid}-emoticon-remove`"
                        @click="removeEmoticon"
                    >
                        <i class="pi pi-times text-[0.5rem]" aria-hidden="true" />
                    </button>
                </span>
                <input
                    :id="inputId"
                    ref="inputEl"
                    v-model="answer.draft.value"
                    type="text"
                    enterkeyhint="send"
                    autocomplete="off"
                    :maxlength="textMax"
                    :placeholder="placeholder || t('irobitTalk.answerPlaceholder')"
                    :readonly="!answer.user.value && !answer.guestOpen.value"
                    :aria-invalid="answer.tooLong.value || undefined"
                    class="irobit-talk-input h-9 w-full min-w-0 rounded-full border bg-transparent pl-10 pr-4 text-sm text-color placeholder:text-muted-color focus-visible:outline-2 focus-visible:-outline-offset-1 focus-visible:outline-amber-600"
                    :data-testid="`${testid}-input`"
                    @focus="answer.guardFocus"
                />
            </div>
            <button
                type="submit"
                :disabled="answer.busy.value"
                class="inline-flex h-9 shrink-0 cursor-pointer items-center justify-center rounded-full bg-[#d97706] px-4 text-sm font-bold text-white hover:brightness-105 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-amber-600 disabled:cursor-default disabled:opacity-60"
                :data-testid="`${testid}-submit`"
            >
                {{ t('irobitTalk.answerSubmit') }}
            </button>
        </form>
        <div v-if="!answer.user.value && answer.guestOpen.value && answer.guestBoard.value" class="talk-guest-grid mt-2 grid gap-1.5" :data-testid="`${testid}-guest`">
            <BoardGuestFields
                v-model:name="answer.guestName.value"
                v-model:password="answer.guestPassword.value"
                v-model:captcha-token="answer.captchaToken.value"
                :rules="answer.guestBoard.value.guestRules"
                :name-error="answer.nameError.value"
                :password-error="answer.passwordError.value"
                :captcha-error="answer.captchaError.value"
                :submitting="answer.busy.value"
                layout="comment"
                @update:captcha-problem="answer.captchaProblem.value = $event"
            />
            <p class="m-0 px-1 text-xs text-muted-color [grid-area:note]">{{ answer.guestNote.value }}</p>
        </div>
        <p v-if="answer.tooLong.value" class="m-0 mt-1 px-1 text-xs text-red-600 dark:text-red-400" role="alert">{{ t('irobitTalk.answerTooLong', { max: UtilIrobitTalk.ANSWER_MAX }) }}</p>
    </div>
</template>

<script setup lang="ts">
import type { IrobitTalkAnswerSend, IrobitTalkAnswerSent } from '~/composables/irobittalk/useIrobitTalkAnswer.types';
import UtilEmoticon from '~/utils/util-emoticon';
import UtilIrobitTalk from '~/utils/util-irobit-talk';

interface Props {
    /** 답할 질문 글 */
    postId: string;
    /** 질문 글 게시판 slug — 비회원 규칙을 받는다 */
    boardSlug: string;
    /** 주식 질문이면 불장콘 팩을 고르기 창 맨 앞에 */
    stock?: boolean;
    /** 칸 안내 — 비우면 「한 줄로 답하기…」 */
    placeholder?: string;
    /** `data-testid` 앞마디(`{testid}-input` 등) */
    testid?: string;
    /** 댓글을 다는 함수 — 질문 글 상세가 그 화면 댓글 목록으로 달게 넘긴다(없으면 바로 API) */
    send?: IrobitTalkAnswerSend | null;
}

const props = withDefaults(defineProps<Props>(), {
    stock: false,
    placeholder: '',
    testid: 'irobit-talk-answer',
    send: null,
});

const emit = defineEmits<{
    sent: [value: IrobitTalkAnswerSent];
}>();

const { t } = useI18n();
const inputId = `${useId()}-input`;

const answer = useIrobitTalkAnswer(() => (props.postId ? { postId: props.postId, boardSlug: props.boardSlug } : null), props.send);

const inputEl = ref<HTMLInputElement | null>(null);
const catalog = useEmoticonCatalog();
/** 고른 로보티콘 그림 — 고르기 단추 자리에 이모지 얼굴 대신 보인다(칸에는 넣지 않는다). 고르기 창이 그림을 기억해 두므로 바로 찾는다 */
const pickedImage = computed(() => (answer.emoticon.value ? catalog.resolve(answer.emoticon.value) : null));
/** 칸에 쓸 수 있는 글자 수 — 로보티콘 토큰 글자와 사이 띄어쓰기도 100자에 들어간다(서버가 그렇게 센다) */
const textMax = computed(() => {
    const tokens = answer.emoticonText.value;
    return Math.max(0, UtilIrobitTalk.ANSWER_MAX - (tokens ? UtilIrobitTalk.length(tokens) + 1 : 0));
});

/** 로보티콘을 고르면 단추 자리에 보이고(다시 고르면 바뀐다) 칸으로 돌아간다 */
function pickEmoticon(id: string): void {
    answer.setEmoticon(id);
    void nextTick(() => inputEl.value?.focus());
}

function removeEmoticon(): void {
    answer.setEmoticon(null);
    void nextTick(() => inputEl.value?.focus());
}
const leadPack = computed(() => (props.stock ? UtilEmoticon.STOCK_PACK_PATH : undefined));

/** 고른 이모지를 커서 자리에 넣고 칸으로 돌아간다(커서는 넣은 글자 뒤) */
function insertEmoji(value: string): void {
    const el = inputEl.value;
    const draft = answer.draft.value;
    const start = el?.selectionStart ?? draft.length;
    const end = el?.selectionEnd ?? start;
    answer.draft.value = draft.slice(0, start) + value + draft.slice(end);
    void nextTick(() => {
        if (!el) return;
        el.focus();
        const at = start + value.length;
        el.setSelectionRange(at, at);
    });
}

async function onSubmit(): Promise<void> {
    const sent = await answer.submit();
    if (sent) emit('sent', sent);
}
</script>

<style scoped>
/* 비회원 칸 — 이름·비밀번호 한 줄(`cred`) · 자동입력 방지(`captcha`) · 공개 안내(`note`)를 위아래로 */
.talk-guest-grid {
    grid-template-areas: 'cred' 'captcha' 'note';
}
/* 한 줄 답 칸 — 옅은 주황 테두리, 다크에서도 보이게 */
.irobit-talk-input {
    border-color: color-mix(in srgb, #d97706 40%, transparent);
    background: color-mix(in srgb, #d97706 3%, transparent);
}
</style>
