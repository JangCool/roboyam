<template>
    <!-- 댓글 입력 — 새 댓글·답글·고치기가 같이 쓴다. 비회원(댓글 자격 GUEST 게시판)은 이름·비밀번호·자동입력 방지를 함께 받는다. 링크·이미지 규칙은 미리 알리고 판정은 서버.
         본문은 게시판 댓글 에디터 설정(`commentEditor` 유효값)을 따른다: 평문은 Textarea(`TEXT`), 간단은 서식 에디터(`HTML` — 이미지 없음). 글자 수는 보이는 글자 기준
         한 줄 답(`talk` — IROBIT 한 줄 토크 질문 글, irobit-talk-contract): 게시판 설정과 관계없이 평문 한 줄 칸(편집기 도구·로보티콘 없음, 이모지만 고르는 단추) · 글자 수 「0 / 100」 · 주황 「답하기」 -->
    <!-- `--rt-video-max`: 붙여 넣은 영상 카드는 넓은 화면에서도 30rem 까지만(보이는 댓글과 같은 크기) -->
    <form class="flex flex-col gap-2 [--rt-video-max:30rem]" novalidate @submit.prevent="submit">
        <p v-if="replyToName" class="text-xs text-muted-color">{{ t('comment.replyingTo', { name: replyToName }) }}</p>
        <!-- 비회원 A안 배치(guest-text-captcha-contract 「화면」) — 격자 `guest-grid`: md 이상은 왼쪽 에디터 · 오른쪽 칸(이름 → 비밀번호 → 글자 확인 → 등록), 글자 수는 에디터 아래 오른쪽.
             모바일은 이름 | 비밀번호 → 에디터 → 글자 확인 → 글자 수 · 등록. 회원은 상자 없이(`contents`) 지금 차례 그대로 -->
        <div :class="guestMode ? ['guest-grid', board.guestRules.captchaRequired ? '' : 'guest-grid--no-captcha'] : 'contents'">
            <div class="flex min-w-0 flex-col gap-2" :class="guestMode ? '[grid-area:editor]' : ''">
                <RichEditor
                    v-if="format === 'HTML'"
                    ref="editorRef"
                    v-model="content"
                    level="SIMPLE"
                    compact
                    :aria-label="ariaLabel || t('comment.inputLabel')"
                    :placeholder="placeholder || t('comment.placeholder')"
                    :invalid="Boolean(contentError)"
                    :disabled="submitting"
                    :emoticons="emoticonSource"
                    :jjals="jjalSource"
                    :video-links="UtilPost.COMMENT_VIDEO_MAX"
                    :link-preview="linkPreview"
                    :quick-insert="{ emoticon: true, jjal: jjalAllowed }"
                    @quick-picker="(tab, anchor) => pickerRef?.show(tab, anchor)"
                >
                    <!-- 이모티콘 고르기 — 이모지는 글자로, 이모티콘·짤은 그림 노드로(저장은 토큰 글자). 짤 탭은 게시판 `commentJjalAllowed` 일 때만 -->
                    <template #tools>
                        <EmoticonPicker ref="pickerRef" icon :jjal="jjalAllowed" :disabled="submitting" @emoji="editorRef?.insertText($event)" @emoticon="editorRef?.insertEmoticon($event)" @jjal="insertJjal" />
                    </template>
                    <!-- 「:」 최근 로보티콘 줄 — 고르면 `:` 를 지우고(take) 툴바 고르기와 같은 함수로 넣는다(계약 editor-quick-insert) -->
                    <template #quickEmoticons="{ take, openAll, mobile }">
                        <EmoticonQuickBar
                            :jjal="jjalAllowed"
                            :mobile="mobile"
                            @emoji="
                                (v) => {
                                    take();
                                    editorRef?.insertText(v);
                                }
                            "
                            @emoticon="
                                (id) => {
                                    take();
                                    editorRef?.insertEmoticon(id);
                                }
                            "
                            @jjal="
                                (id) => {
                                    take();
                                    insertJjal(id);
                                }
                            "
                            @all="openAll"
                        />
                    </template>
                </RichEditor>
                <Textarea
                    v-else
                    ref="textareaRef"
                    v-model="content"
                    :aria-label="ariaLabel || t('comment.inputLabel')"
                    :placeholder="placeholder || t('comment.placeholder')"
                    :maxlength="maxLength"
                    :rows="talk ? 1 : 3"
                    :invalid="Boolean(contentError)"
                    :autofocus="autofocus"
                    :class="guestMode ? 'md:min-h-[11rem]' : ''"
                    fluid
                    auto-resize
                />
                <!-- 평문 입력칸의 이모티콘은 토큰 글자로 들어간다 — 넣은 것을 그림 칩으로 미리 보인다 -->
                <EmoticonTokenPreview v-if="format !== 'HTML' && !talk" :text="content" @remove="removeToken" @remove-jjal="removeJjalToken" />
                <p v-if="contentError" role="alert" class="text-xs text-red-600 dark:text-red-400">{{ contentError }}</p>
                <p v-else-if="linkWarning" class="text-xs text-amber-700 dark:text-amber-400">{{ linkWarning }}</p>
                <Message v-if="formError" severity="error" variant="simple" size="small" role="alert">{{ formError }}</Message>
            </div>

            <!-- 비회원 칸 — `comment` 배치는 격자의 `cred`·`captcha` 자리에 놓인다 -->
            <BoardGuestFields
                v-if="guestMode"
                v-model:name="guestName"
                v-model:password="guestPassword"
                v-model:captcha-token="captchaToken"
                :rules="board.guestRules"
                :name-error="nameError"
                :password-error="passwordError"
                :captcha-error="captchaError"
                :hide-name="anonymousGuest"
                :submitting="submitting"
                layout="comment"
                @update:captcha-problem="captchaProblem = $event"
            />

            <!-- 아래 줄 — 평문 게시판 로보티콘 · 글자 수 · 취소 · 등록. 비회원은 줄 상자 없이 격자의 `count`·`actions` 자리에 -->
            <div class="flex items-center justify-between gap-2" :class="guestMode ? 'contents' : ''">
                <div class="flex min-w-0 items-center gap-2" :class="guestMode ? '[grid-area:count]' : 'mr-auto'">
                    <!-- 한 줄 답(`talk`)은 글자만 받아 이모지만 고르는 창(사용자 2026-12-14) -->
                    <EmoticonPicker v-if="talk" icon emoji-only :disabled="submitting" @emoji="insertAtCursor" />
                    <EmoticonPicker v-else-if="format !== 'HTML'" :jjal="jjalAllowed" :disabled="submitting" @emoji="insertAtCursor" @emoticon="insertAtCursor(UtilRichEmoticon.token($event))" @jjal="insertJjal" />
                    <span class="text-xs tabular-nums" :class="[length > maxLength ? 'text-red-600 dark:text-red-400' : 'text-muted-color', guestMode ? 'md:ml-auto' : '']">{{ length.toLocaleString() }} / {{ maxLength.toLocaleString() }}</span>
                </div>
                <div class="flex items-center justify-end gap-2" :class="guestMode ? '[grid-area:actions]' : ''">
                    <Button v-if="cancelable" type="button" :label="t('common.cancel')" severity="secondary" variant="text" :size="guestMode ? undefined : 'small'" @click="$emit('cancel')" />
                    <Button
                        type="submit"
                        :label="submitLabel || t('comment.submit')"
                        :size="guestMode ? undefined : 'small'"
                        :class="[guestMode ? 'md:flex-1' : '', talk ? 'comment-talk-submit' : '']"
                        :loading="submitting"
                    />
                </div>
            </div>
        </div>
    </form>
</template>

<script setup lang="ts">
import type { BoardDetail } from '~/composables/board/api/useBoardApi.types';
import type { ContentFormat, GuestCredentials } from '~/composables/board/api/usePostApi.types';
import type { GuestCaptchaProblem } from '~/composables/board/useGuestCaptcha.types';
import UtilBoard from '~/utils/util-board';
import UtilPost from '~/utils/util-post';
import UtilPostMessages from '~/utils/util-post-messages';
import UtilRichEmoticon from '#layers/rich-editor/utils/util-rich-emoticon';
import UtilEmoticonMessages from '~/utils/util-emoticon-messages';
import UtilRichJjal from '#layers/rich-editor/utils/util-rich-jjal';
import UtilJjal from '~/utils/util-jjal';
import type { RichQuickPickerTab } from '#layers/rich-editor/components/RichEditor.types';

interface Props {
    board: BoardDetail;
    /** 비회원 칸을 보인다(새 댓글·답글을 비회원이 쓸 때). 고치기에는 없다 */
    guestMode?: boolean;
    /** 비회원 규칙(링크 0개·이미지 불가)을 적용한다 — 비회원이 쓰거나 비회원 댓글을 고칠 때 */
    guestRules?: boolean;
    initialContent?: string;
    /** 고치는 댓글의 형식 — 지금 게시판 댓글 에디터 설정과 다르면 바꿔서 연다 */
    initialFormat?: ContentFormat;
    submitLabel?: string;
    placeholder?: string;
    ariaLabel?: string;
    /** 답글이면 상대 이름 */
    replyToName?: string;
    cancelable?: boolean;
    autofocus?: boolean;
    submitting?: boolean;
    /** 서버 `fields` */
    fieldErrors?: Record<string, string>;
    formError?: string;
    /** 글자 수 한도 — 입장 배지가 붙는 댓글(토론)은 `debate.opinionMax`, 그 밖은 일반 한도 */
    maxLength?: number;
    /** 한 줄 답(IROBIT 한 줄 토크 질문 글) — 평문 한 줄 칸 · 편집기 도구 없음 · 주황 단추. 한도는 부르는 쪽이 `maxLength` 로(100) */
    talk?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
    guestMode: false,
    guestRules: false,
    initialContent: '',
    initialFormat: 'TEXT',
    submitLabel: '',
    placeholder: '',
    ariaLabel: '',
    replyToName: '',
    cancelable: false,
    autofocus: false,
    submitting: false,
    fieldErrors: () => ({}),
    formError: '',
    maxLength: UtilPost.COMMENT_MAX,
    talk: false,
});

const emit = defineEmits<{
    submit: [value: { content: string; contentFormat: ContentFormat; guest: GuestCredentials | null }];
    cancel: [];
}>();

const { t } = useI18n();
/** 이 폼의 본문 형식 — 게시판 댓글 에디터 설정(폼이 만들어질 때 정해진다. 설정이 바뀌면 부르는 쪽이 폼을 새로 만든다) */
const format: ContentFormat = props.talk ? 'TEXT' : UtilBoard.commentFormat(props.board);
const content = ref(UtilPost.convertContent(props.initialContent, props.initialFormat, format));
const editorRef = ref<{ focus: () => void; insertText: (text: string) => void; insertEmoticon: (id: string) => void; insertJjal: (id: string) => void } | null>(null);
const textareaRef = ref<{ $el: HTMLTextAreaElement } | null>(null);
/** 에디터 넣기 메뉴(「/」 로보티콘·짤 · 「:」 전체)가 여는 고르기 창 — 툴바 단추와 같은 창 */
const pickerRef = ref<{ show: (tab: RichQuickPickerTab, anchor?: HTMLElement | null) => void } | null>(null);
/** 붙여 넣은 주소의 링크 카드 미리보기(비회원은 묻지 않고 링크 글자) — 댓글 수준은 서버가 카드를 남긴다 */
const linkPreview = useEditorLinkPreview();
/** 에디터의 이모티콘 그림 찾기(카탈로그) — 고치는 댓글에 토큰이 있으면 그림으로 보이게 미리 받는다 */
const catalog = useEmoticonCatalog();
const emoticonSource = catalog.editorSource;
if (UtilRichEmoticon.has(props.initialContent)) void catalog.ensureLoaded();
/** 에디터의 짤 그림 찾기 — 고치는 댓글에 짤 토큰이 있으면 정보를 미리 받는다(늦게 오면 에디터가 다시 그린다) */
const jjalCatalog = useJjalCatalog();
const jjalSource = jjalCatalog.editorSource;
if (UtilRichJjal.has(props.initialContent)) void jjalCatalog.ensure(UtilRichJjal.ids(props.initialContent));
/** 짤 탭 — 게시판 댓글 짤 허용(`commentJjalAllowed`) */
const jjalAllowed = computed(() => UtilJjal.commentAllowed(props.board));
const toast = useAppToast();

/** 고른 짤을 넣는다 — 댓글은 1개까지(서버 규칙 — 넘으면 넣지 않고 알린다). 에디터는 그림 노드, 평문은 토큰 글자 */
function insertJjal(id: string): void {
    if (UtilRichJjal.count(content.value) >= UtilJjal.MAX_PER_COMMENT) {
        toast.show(t('jjal.tooManyComment', { max: UtilJjal.MAX_PER_COMMENT }));
        return;
    }
    if (format === 'HTML') editorRef.value?.insertJjal(id);
    else insertAtCursor(UtilRichJjal.token(id));
}

/** 평문 입력칸의 커서 자리에 글자(이모지·토큰)를 넣는다 — 고른 글자가 있으면 바꾼다 */
function insertAtCursor(text: string): void {
    const el = textareaRef.value?.$el;
    const value = content.value;
    const start = el?.selectionStart ?? value.length;
    const end = el?.selectionEnd ?? value.length;
    content.value = value.slice(0, start) + text + value.slice(end);
    nextTick(() => {
        if (!el) return;
        el.focus();
        el.setSelectionRange(start + text.length, start + text.length);
    });
}

/** 미리보기 칩의 ✕ — 본문의 n번째 토큰을 지운다 */
function removeToken(index: number): void {
    content.value = UtilRichEmoticon.removeAt(content.value, index);
}

/** 짤 칩의 ✕ — 본문의 n번째 짤 토큰을 지운다 */
function removeJjalToken(index: number): void {
    content.value = UtilRichJjal.removeAt(content.value, index);
}
// 고치기·답글 폼은 열리자마자 입력할 수 있게 — 에디터는 autofocus 속성이 없어 직접 초점을 준다
onMounted(() => {
    if (props.autofocus && format === 'HTML') nextTick(() => editorRef.value?.focus());
});
/** 비밀번호는 이 폼의 메모리에만 — 부르는 쪽이 성공 뒤 `key` 를 바꿔 폼을 새로 만든다.
 *  이름은 기본 「비회원」, 이 브라우저에 기억한 이름이 있으면 그것(화면이 뜬 뒤 읽는다), 등록할 때 기억(`useGuestNameMemory`) */
const guestNameMemory = useGuestNameMemory();
const guestName = ref(guestNameMemory.defaultName.value);
onMounted(() => {
    if (props.guestMode) guestName.value = guestNameMemory.initial();
});
const guestPassword = ref('');
/** 자동입력 방지 토큰 — `BoardGuestFields` 가 풀어서 올려 준다(확인 전·글자 입력 전은 빈 문자열). 제출 응답 뒤 새 토큰으로 바뀐다 */
const captchaToken = ref('');
/** 자동입력 방지 문제(작업 증명 기다리기 · 글자 입력 비었음) — `BoardGuestFields` 가 올려 준다 */
const captchaProblem = ref<GuestCaptchaProblem | null>(props.guestMode && props.board.guestRules.captchaRequired ? 'PENDING' : null);
const tried = ref(false);

/** 보이는 글자 수(에디터는 태그를 뗀 글자 — 서버 기준) */
const length = computed(() => UtilPost.contentLength(content.value, format));
const contentProblem = computed(() => UtilPost.commentProblem(content.value, format, props.maxLength));
/** 익명 게시판의 비회원 댓글 — 이름 없이(서버가 「익명」으로 저장, anonymous-board-contract 정책 1-1) */
const anonymousGuest = computed(() => props.guestMode && props.board.authorMode === 'ANONYMOUS');
const nameProblem = computed(() => (props.guestMode && !anonymousGuest.value ? UtilPost.guestNameProblem(guestName.value, props.board.guestRules) : null));
const passwordProblem = computed(() => (props.guestMode ? UtilPost.guestPasswordProblem(guestPassword.value, props.board.guestRules) : null));
const captchaMissing = computed(() => props.guestMode && props.board.guestRules.captchaRequired && (captchaProblem.value !== null || !captchaToken.value));

/** 이모티콘 토큰이 한 본문 한도(20개)를 넘었다 — 판정은 서버(`400 VALIDATION`), 화면은 미리 막는다 */
/** 본문 로보티콘 — 저장 직전 서버 검사와 같은 규칙(개수 21개부터 · 가지지 않은 팩)으로 미리 막는다(`useEmoticonBodyCheck` → `UtilEmoticonRule.check`) */
const emoticonCheck = useEmoticonBodyCheck(() => content.value);
const emoticonOver = computed(() => emoticonCheck.problem.value !== null);
watch(
    () => UtilRichEmoticon.has(content.value),
    (has) => {
        if (has) emoticonCheck.prepare();
    },
    { immediate: true },
);
const contentError = computed(
    () =>
        props.fieldErrors.content ||
        (tried.value && contentProblem.value ? (contentProblem.value === 'REQUIRED' ? t('comment.required') : t('comment.tooLong', { max: props.maxLength.toLocaleString() })) : '') ||
        (tried.value ? UtilEmoticonMessages.bodyProblem(t, emoticonCheck.problem.value, emoticonCheck.labelOf) : ''),
);
const nameError = computed(() => props.fieldErrors['guest.name'] || (tried.value ? UtilPostMessages.guestName(t, nameProblem.value, props.board.guestRules) : ''));
const passwordError = computed(() => props.fieldErrors['guest.password'] || (tried.value ? UtilPostMessages.guestPassword(t, passwordProblem.value, props.board.guestRules) : ''));
const captchaError = computed(() => props.fieldErrors['guest.captchaToken'] || (tried.value && captchaMissing.value ? UtilPostMessages.guestCaptcha(t, captchaProblem.value ?? 'PENDING') : ''));

const linkWarning = computed(() =>
    UtilPostMessages.links(
        t,
        UtilPost.linkProblem(content.value, { guest: props.guestRules, guestRules: props.board.guestRules, newMember: props.board.newMemberRules, allowImages: false, format }),
        props.board.guestRules,
        props.board.newMemberRules,
    ),
);

function submit(): void {
    tried.value = true;
    if (props.submitting || contentProblem.value || emoticonOver.value || nameProblem.value || passwordProblem.value || captchaMissing.value) return;
    if (props.guestMode && !anonymousGuest.value) guestNameMemory.remember(guestName.value);
    emit('submit', {
        // 에디터 HTML 은 그대로 보낸다(서버가 정화한다), 평문은 앞뒤 공백을 뗀다
        content: format === 'HTML' ? content.value : content.value.trim(),
        contentFormat: format,
        guest: props.guestMode ? { name: guestName.value.trim(), password: guestPassword.value, captchaToken: props.board.guestRules.captchaRequired ? captchaToken.value : '' } : null,
    });
}
</script>

<style scoped>
/* 한 줄 답의 「답하기」 — 한 줄 토크 주황(#d97706, 다크에서도 흰 글자가 읽힌다) */
.comment-talk-submit {
    --p-button-primary-background: #d97706;
    --p-button-primary-border-color: #d97706;
    --p-button-primary-color: #fff;
    --p-button-primary-hover-background: #b45309;
    --p-button-primary-hover-border-color: #b45309;
    --p-button-primary-hover-color: #fff;
    --p-button-primary-active-background: #92400e;
    --p-button-primary-active-border-color: #92400e;
    --p-button-primary-active-color: #fff;
}
/* 비회원 댓글 A안 격자(guest-text-captcha-contract 「화면」) — 자리 이름: editor(에디터·오류) · cred(이름·비밀번호) · captcha(글자 확인) · count(글자 수) · actions(취소·등록).
   cred·captcha 는 `BoardGuestFields`(layout="comment")가 놓는다 */
.guest-grid {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto;
    grid-template-areas:
        'cred cred'
        'editor editor'
        'captcha captcha'
        'count actions';
    gap: 0.5rem;
}
.guest-grid--no-captcha {
    grid-template-areas:
        'cred cred'
        'editor editor'
        'count actions';
}
/* md 이상(Tailwind md = 48rem): 왼쪽 에디터, 오른쪽 칸(그림 140px + ↻ 가 들어가는 폭). 아래 줄은 글자 수(에디터 아래 오른쪽)와 등록이 나란히 */
@media (min-width: 48rem) {
    .guest-grid {
        grid-template-columns: minmax(0, 1fr) 11.5rem;
        grid-template-rows: auto 1fr auto;
        grid-template-areas:
            'editor cred'
            'editor captcha'
            'count actions';
        column-gap: 0.75rem;
    }
    .guest-grid--no-captcha {
        grid-template-rows: 1fr auto;
        grid-template-areas:
            'editor cred'
            'count actions';
    }
    /* 간단 에디터 본문 높이를 오른쪽 칸(이름·비밀번호·글자 확인)과 비슷하게 — 에디터 기본(compact 5.5rem)보다 높게 */
    .guest-grid :deep(.ProseMirror) {
        min-height: 8.5rem;
    }
}
</style>
