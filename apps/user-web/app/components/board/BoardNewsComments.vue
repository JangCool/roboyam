<template>
    <!--
        뉴스형 목록 카드의 댓글 펼침(news-board-contract) — 카드의 댓글 단추를 누르면 그 자리에서 이 글의 댓글을 읽고 쓴다(처음 펼칠 때 한 번 불러온다).
        댓글 줄은 글 상세와 같은 `CommentItem`, 입력은 같은 `CommentForm` — 새 댓글 · 답글 · 고치기 · 지우기 · 추천을 글 상세로 넘어가지 않고 여기서 한다
        (게시판 정보 `board` 가 있을 때. 비회원 댓글의 고치기·지우기는 비밀번호 대화상자). 신고·공개 전 댓글 보기·고정 요청·제재는 글 상세의 그 댓글로 옮겨 간다.
        모바일도 같은 모양(카드 폭 그대로).
    -->
    <div class="border-t border-surface px-4 pb-3" data-testid="board-news-comments">
        <p v-if="state === 'loading' && !data" class="m-0 flex items-center gap-1.5 py-4 text-sm text-muted-color">
            <i class="pi pi-spin pi-spinner text-xs" aria-hidden="true" />{{ t('board.newsCommentsLoading') }}
        </p>
        <p v-else-if="state === 'error' && !data" class="m-0 flex flex-wrap items-center gap-2 py-4 text-sm text-muted-color">
            {{ errorMessage }}
            <Button :label="t('board.newsCommentsRetry')" size="small" severity="secondary" text @click="load" />
        </p>
        <template v-else-if="data">
            <p v-if="!data.threads.length" class="m-0 py-4 text-sm text-muted-color">{{ t('board.newsCommentsEmpty') }}</p>
            <div v-else class="divide-y divide-surface">
                <div v-for="th in data.threads" :key="th.id">
                    <CommentItem
                        :comment="th"
                        :can-reply="canReply"
                        :report-enabled="Boolean(board?.reportEnabled)"
                        :editing="editingId === th.id"
                        :reactions="data.reactions ?? null"
                        @like="toggleLike(th)"
                        @dislike="toggleDislike(th)"
                        @reply="openReply(th, th)"
                        @edit="openEdit(th)"
                        @delete="askDelete(th)"
                        v-bind="goHandlers(th.id)"
                    >
                        <template v-if="board" #editor>
                            <CommentForm
                                :key="`edit-${th.id}`"
                                class="mt-2"
                                :board="board"
                                :guest-rules="th.author.kind === 'GUEST'"
                                :initial-content="th.content ?? ''"
                                :initial-format="th.contentFormat ?? 'TEXT'"
                                :submit-label="t('common.save')"
                                cancelable
                                autofocus
                                :submitting="busy === `edit:${th.id}`"
                                :field-errors="active === `edit:${th.id}` ? fieldErrors : {}"
                                :form-error="active === `edit:${th.id}` ? formError : ''"
                                @submit="submitEdit(th, $event.content, $event.contentFormat)"
                                @cancel="closeForms"
                            />
                        </template>
                    </CommentItem>
                    <CommentItem
                        v-for="r in th.replies"
                        :key="r.id"
                        :comment="r"
                        reply
                        :can-reply="canReply"
                        :report-enabled="Boolean(board?.reportEnabled)"
                        :editing="editingId === r.id"
                        :reactions="data.reactions ?? null"
                        @like="toggleLike(r)"
                        @dislike="toggleDislike(r)"
                        @reply="openReply(th, r)"
                        @edit="openEdit(r)"
                        @delete="askDelete(r)"
                        v-bind="goHandlers(r.id)"
                    >
                        <template v-if="board" #editor>
                            <CommentForm
                                :key="`edit-${r.id}`"
                                class="mt-2"
                                :board="board"
                                :guest-rules="r.author.kind === 'GUEST'"
                                :initial-content="r.content ?? ''"
                                :initial-format="r.contentFormat ?? 'TEXT'"
                                :submit-label="t('common.save')"
                                cancelable
                                autofocus
                                :submitting="busy === `edit:${r.id}`"
                                :field-errors="active === `edit:${r.id}` ? fieldErrors : {}"
                                :form-error="active === `edit:${r.id}` ? formError : ''"
                                @submit="submitEdit(r, $event.content, $event.contentFormat)"
                                @cancel="closeForms"
                            />
                        </template>
                    </CommentItem>
                    <!-- 답글 입력 — 원댓글 묶음 아래(글 상세와 같다) -->
                    <div v-if="board && replyTarget && replyTarget.parentId === th.id" class="pb-3 pl-6" data-testid="board-news-reply-form">
                        <AiCommentWarning v-if="aiPost" compact />
                        <CommentForm
                            :key="`reply-${replyTarget.replyToId ?? replyTarget.parentId}-${formSeq}`"
                            :board="board"
                            :guest-mode="board.viewer.guest"
                            :guest-rules="board.viewer.guest"
                            :reply-to-name="replyTarget.name"
                            :placeholder="anonymousPlaceholder"
                            :submit-label="t('comment.replySubmit')"
                            cancelable
                            autofocus
                            :submitting="busy === 'reply'"
                            :field-errors="active === 'reply' ? fieldErrors : {}"
                            :form-error="active === 'reply' ? formError : ''"
                            @submit="submitNew($event, replyTarget)"
                            @cancel="closeForms"
                        />
                    </div>
                </div>
            </div>
        </template>
        <!-- 새 댓글 — 글 상세 「새 댓글」 칸과 같은 규칙(쓰기 제한 안내 · AI 글 경고 · 익명 안내 · 막힌 까닭) -->
        <div v-if="board && data" class="border-t border-surface pt-3" data-testid="board-news-comment-new">
            <BoardWriteRestrictionNotice v-if="restriction" :restriction="restriction" compact />
            <template v-else-if="board.viewer.canComment">
                <AiCommentWarning v-if="aiPost" compact />
                <AnonymousBoardNotice v-if="board.authorMode === 'ANONYMOUS'" compact />
                <CommentForm
                    :key="`new-${formSeq}`"
                    :autofocus="autofocusNew && formSeq === 0"
                    :board="board"
                    :placeholder="anonymousPlaceholder"
                    :guest-mode="board.viewer.guest"
                    :guest-rules="board.viewer.guest"
                    :submitting="busy === 'new'"
                    :field-errors="active === 'new' ? fieldErrors : {}"
                    :form-error="active === 'new' ? formError : ''"
                    @submit="submitNew($event, null)"
                />
            </template>
            <div v-else class="flex flex-wrap items-center justify-between gap-2 rounded-lg bg-surface-100 px-4 py-3 text-sm text-muted-color dark:bg-surface-800/60" data-testid="board-news-comment-blocked">
                <span><i class="pi pi-comment mr-1.5" aria-hidden="true" />{{ blockedText }}</span>
                <Button v-if="board.viewer.commentBlockedReason === 'LOGIN_REQUIRED'" type="button" :label="t('common.login')" size="small" @click="prompt('comment')" />
            </div>
        </div>

        <!-- 비회원 댓글 고치기·지우기 — 비밀번호 확인(글 상세와 같은 대화상자) -->
        <BoardPasswordDialog
            v-model:visible="passwordOpen"
            :title="passwordFor?.mode === 'delete' ? t('comment.deleteTitle') : t('comment.editTitle')"
            :description="t('comment.passwordDescription')"
            :confirm-label="passwordFor?.mode === 'delete' ? t('common.delete') : t('common.save')"
            :danger="passwordFor?.mode === 'delete'"
            :loading="passwordLoading"
            :error="passwordError"
            @submit="onPassword"
        />
    </div>
</template>

<script setup lang="ts">
import type { BoardDetail } from '~/composables/board/api/useBoardApi.types';
import type { BoardWriteRestriction } from '~/composables/board/api/useBoardStaffApi.types';
import type { CommentListResponse, CommentView } from '~/composables/board/api/useCommentApi.types';
import type { AuthorAi, ContentFormat, GuestCredentials } from '~/composables/board/api/usePostApi.types';
import UtilAnonymousMessages from '~/utils/util-anonymous-messages';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilBoardSanction from '~/utils/util-board-sanction';
import UtilEmoticonMessages from '~/utils/util-emoticon-messages';
import UtilJjalMessages from '~/utils/util-jjal-messages';

interface Props {
    postId: string;
    /** 게시판 정보(글쓰기 판정 `viewer` 포함) — 없으면(게시판 요약만 있을 때) 읽기만(입력·답글·고치기 없음) */
    board?: BoardDetail | null;
    /** 글쓴이가 AI 회원이면 그 제공사·모델 — 새 댓글·답글 위 AI 글 경고 */
    aiPost?: AuthorAi | null;
    /** 펼치자마자 새 댓글 칸에 초점(가젯 카드 댓글 단추 — 사용자 2026-12-11 「누르면 댓글 편집창」) */
    autofocusNew?: boolean;
}

const props = withDefaults(defineProps<Props>(), { board: null, aiPost: null, autofocusNew: false });
const emit = defineEmits<{
    /** 댓글 수가 바뀌었다(불러온 뒤·쓰기·고치기·지우기 뒤 — 서버의 보이는 댓글 수) */
    count: [n: number];
}>();

const { t } = useI18n();
const translate = useTranslate();
const api = useCommentApi();
const router = useRouter();
const toast = useAppToast();
const { confirm } = useConfirmDialog();
const { prompt } = useLoginPrompt();
const emoticonCatalog = useEmoticonCatalog();

const data = ref<CommentListResponse | null>(null);
const state = ref<'loading' | 'ready' | 'error'>('loading');
const errorMessage = ref('');

/** 댓글 다시 읽기 — 이미 읽은 목록이 있으면 그대로 두고 바꾼다(입력 중인 폼이 깜빡이지 않게) */
async function load(): Promise<void> {
    state.value = 'loading';
    try {
        data.value = await api.list(props.postId, useViewSettingsValues().value.commentOrder, 'ALL');
        state.value = 'ready';
        emit('count', data.value.totalCount);
    } catch (e) {
        errorMessage.value = UtilBoardMessages.of(translate, e);
        state.value = 'error';
        if (data.value) toast.error(errorMessage.value);
    }
}

onMounted(load);

/* ── 쓰기·답글·고치기(글 상세 CommentSection 과 같은 처리) ── */
const formSeq = ref(0);
/** 보내는 중인 폼 — `new` · `reply` · `edit:{id}` */
const busy = ref('');
/** 오류를 보일 폼(키는 busy 와 같다) */
const active = ref('');
const fieldErrors = ref<Record<string, string>>({});
const formError = ref('');
const replyTarget = ref<{ parentId: string; replyToId: string | null; name: string } | null>(null);
const editingId = ref<string | null>(null);
/** 쓰다가 `403 BOARD_WRITE_RESTRICTED` 로 처음 알게 된 쓰기 제한 */
const errorRestriction = ref<BoardWriteRestriction | null>(null);
const restriction = computed(() => props.board?.viewer.writeRestriction ?? errorRestriction.value);
const canReply = computed(() => Boolean(props.board?.viewer.canComment) && !restriction.value);
const anonymousPlaceholder = computed(() => {
    const viewer = data.value?.viewerAnonymous;
    return viewer ? UtilAnonymousMessages.placeholder(t, viewer) : '';
});
const blockedText = computed(() => (props.board ? UtilBoardMessages.commentBlocked(t, props.board.viewer.commentBlockedReason, props.board.commentMinGradeLabel) : ''));

function clearErrors(target: string): void {
    active.value = target;
    fieldErrors.value = {};
    formError.value = '';
}

function closeForms(): void {
    replyTarget.value = null;
    editingId.value = null;
    active.value = '';
}

function openReply(thread: CommentView, target: CommentView): void {
    editingId.value = null;
    replyTarget.value = { parentId: thread.id, replyToId: target.id === thread.id ? null : target.id, name: UtilAnonymousMessages.authorName(t, target.author) };
    clearErrors('reply');
}

function openEdit(comment: CommentView): void {
    replyTarget.value = null;
    editingId.value = comment.id;
    clearErrors(`edit:${comment.id}`);
}

async function submitNew(value: { content: string; contentFormat: ContentFormat; guest: GuestCredentials | null }, target: { parentId: string; replyToId: string | null } | null): Promise<void> {
    const key = target ? 'reply' : 'new';
    clearErrors(key);
    busy.value = key;
    try {
        await api.create(props.postId, { content: value.content, contentFormat: value.contentFormat, parentId: target?.parentId ?? null, replyToId: target?.replyToId ?? null, guest: value.guest });
        formSeq.value += 1;
        closeForms();
        toast.show(t('comment.posted'), { tone: 'success' });
        await load();
    } catch (e) {
        showError(e);
    } finally {
        busy.value = '';
    }
}

async function submitEdit(comment: CommentView, content: string, contentFormat: ContentFormat): Promise<void> {
    clearErrors(`edit:${comment.id}`);
    if (comment.author.kind === 'GUEST') {
        passwordFor.value = { mode: 'edit', comment, content, contentFormat };
        passwordError.value = '';
        passwordOpen.value = true;
        return;
    }
    busy.value = `edit:${comment.id}`;
    try {
        await api.update(comment.id, { content, contentFormat, password: null });
        closeForms();
        toast.show(t('comment.updated'), { tone: 'success' });
        await load();
    } catch (e) {
        showError(e);
    } finally {
        busy.value = '';
    }
}

/* ── 지우기 — 회원 댓글은 확인, 비회원 댓글은 비밀번호 ── */
const passwordOpen = ref(false);
const passwordLoading = ref(false);
const passwordError = ref('');
const passwordFor = ref<{ mode: 'edit' | 'delete'; comment: CommentView; content: string; contentFormat: ContentFormat } | null>(null);

async function askDelete(comment: CommentView): Promise<void> {
    if (comment.author.kind === 'GUEST') {
        passwordFor.value = { mode: 'delete', comment, content: '', contentFormat: 'TEXT' };
        passwordError.value = '';
        passwordOpen.value = true;
        return;
    }
    const ok = await confirm({ title: t('comment.deleteTitle'), message: t('comment.deleteMessage'), confirmLabel: t('common.delete'), tone: 'danger' });
    if (!ok) return;
    try {
        await api.remove(comment.id, { password: null });
        toast.show(t('comment.deletedToast'), { tone: 'success' });
        await load();
    } catch (e) {
        toast.error(UtilBoardMessages.of(translate, e), 8000);
    }
}

async function onPassword(password: string): Promise<void> {
    const target = passwordFor.value;
    if (!target) return;
    passwordLoading.value = true;
    passwordError.value = '';
    try {
        if (target.mode === 'delete') {
            await api.remove(target.comment.id, { password });
            toast.show(t('comment.deletedToast'), { tone: 'success' });
        } else {
            await api.update(target.comment.id, { content: target.content, contentFormat: target.contentFormat, password });
            closeForms();
            toast.show(t('comment.updated'), { tone: 'success' });
        }
        passwordOpen.value = false;
        passwordFor.value = null;
        await load();
    } catch (e) {
        // 입력 오류(링크 등)는 편집 폼으로 돌려보낸다. 틀린 비밀번호·여러 번 틀림은 대화상자에 서버 문구 그대로
        if (e instanceof ApiError && e.code === 'VALIDATION' && target.mode === 'edit') {
            passwordOpen.value = false;
            showError(e);
        } else passwordError.value = UtilBoardMessages.of(translate, e);
    } finally {
        passwordLoading.value = false;
    }
}

function showError(e: unknown): void {
    if (e instanceof ApiError && e.code === 'UNAUTHENTICATED') {
        prompt('comment');
        return;
    }
    const restricted = UtilBoardSanction.restrictionFromError(e);
    if (restricted) {
        errorRestriction.value = restricted;
        closeForms();
        return;
    }
    const bodyError = UtilEmoticonMessages.bodyError(t, e, (id: string) => emoticonCatalog.resolve(id)?.label ?? id) ?? UtilJjalMessages.bodyError(e);
    if (bodyError) {
        fieldErrors.value = { content: bodyError };
        return;
    }
    if (e instanceof ApiError && e.fields && Object.keys(e.fields).length) {
        fieldErrors.value = { ...e.fields };
        if (e.fields.parentId) formError.value = e.fields.parentId;
    } else formError.value = UtilBoardMessages.of(translate, e);
}

/** 신고·공개 전 댓글 보기·고정 요청·제재 — 글 상세의 그 댓글로(그 화면이 대화상자·권한을 맡는다). 게시판 정보가 없으면 답글·고치기·지우기도 */
function goHandlers(id: string): Record<string, () => void> {
    const go = () => void router.push({ path: `/posts/${props.postId}`, hash: `#comment-${id}` });
    const always = { onReport: go, onViewDelayed: go, onPinRequest: go, onPinCancel: go, onSanction: go, onStaffDelete: go };
    return props.board ? always : { ...always, onReply: go, onEdit: go, onDelete: go };
}

/** 추천 켜고 끄기(같은 요청이 켜고 끈다) — 결과 수를 그 댓글에 바로 반영(로그인이 필요하면 서버 오류 문구) */
async function toggleLike(c: CommentView): Promise<void> {
    try {
        apply(c, await api.like(c.id));
    } catch (e) {
        if (e instanceof ApiError && e.code === 'UNAUTHENTICATED') prompt('like');
        else toast.error(UtilBoardMessages.of(translate, e));
    }
}

async function toggleDislike(c: CommentView): Promise<void> {
    try {
        apply(c, await (c.disliked ? api.undislike(c.id) : api.dislike(c.id)));
    } catch (e) {
        if (e instanceof ApiError && e.code === 'UNAUTHENTICATED') prompt('like');
        else toast.error(UtilBoardMessages.of(translate, e));
    }
}

function apply(c: CommentView, r: { likeCount: number; liked: boolean; dislikeCount: number | null; disliked: boolean | null }): void {
    c.likeCount = r.likeCount;
    c.liked = r.liked;
    c.dislikeCount = r.dislikeCount;
    c.disliked = r.disliked;
}
</script>
