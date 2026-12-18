import UtilRichEmoticon from '#layers/rich-editor/utils/util-rich-emoticon';
import type { BoardDetail } from '~/composables/board/api/useBoardApi.types';
import type { GuestCaptchaProblem } from '~/composables/board/useGuestCaptcha.types';
import type { CommentView } from '~/composables/board/api/useCommentApi.types';
import type { GuestCredentials } from '~/composables/board/api/usePostApi.types';
import type { IrobitTalkAnswerSend, IrobitTalkAnswerSent, IrobitTalkAnswerTarget } from '~/composables/irobittalk/useIrobitTalkAnswer.types';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilIrobitTalk from '~/utils/util-irobit-talk';
import UtilPost from '~/utils/util-post';
import UtilPostMessages from '~/utils/util-post-messages';

/**
 * 한 줄 토크 「한 줄로 답하기」 칸 하나의 상태와 보내기(irobit-talk-contract 「홈 가젯」) — 홈 가젯과 홈 위 시트가 같은 동작을 쓴다(`IrobitTalkAnswerForm`).
 * 회원은 바로, 비회원은 그 게시판이 비회원 댓글을 받으면 칸을 누를 때 이름·비밀번호(+ 자동입력 방지)를 펼쳐 단다(사용자 2026-12-14). 막힌 게시판이면 로그인 안내(`useLoginPrompt('comment')`).
 * 답 = 그 글의 댓글(`POST /api/posts/{postId}/comments`, 평문 100자 — 서버가 다시 검사). 실패는 서버 문구를 알림으로. 칸 하나마다 새 상태(`useState` 없음).
 * @param {() => IrobitTalkAnswerTarget | null} target - 지금 답할 질문(주제를 바꾸면 바뀐다). 없으면 보내지 않는다.
 * @param {IrobitTalkAnswerSend | null} send - 댓글을 다는 함수 — 주면 이걸로 단다(질문 글 상세: 그 화면 댓글 목록 `usePostComments.create` 로 달아 목록이 바로 고쳐진다). 없으면 `POST /api/posts/{id}/comments` 를 바로 부른다(홈 가젯·시트).
 */
export function useIrobitTalkAnswer(target: () => IrobitTalkAnswerTarget | null, send: IrobitTalkAnswerSend | null = null) {
    const t = useTranslate();
    const { user } = useAuth();
    const { prompt } = useLoginPrompt();
    const toast = useAppToast();
    const commentApi = useCommentApi();
    const boardApi = useBoardApi();

    /** 칸에 쓴 글(로보티콘 토큰은 넣지 않는다 — 칸이 글자 칸이라 `:emo-ID:` 가 그대로 보이므로) */
    const draft = ref('');
    /**
     * 고른 로보티콘 ID(한 답에 하나 — 다시 고르면 바뀐다). 칸에는 넣지 않고 칸 왼쪽 고르기 단추 자리에 그림으로 보이며,
     * 보낼 때 글 뒤에 토큰으로 붙인다(사용자 2026-12-18 「선택하면 그 위치에 로보티콘을 보여 주면 되잖아」)
     */
    const emoticon = ref<string | null>(null);
    /** 붙일 토큰 글자(`:emo-ID:`) — 없으면 빈 글자 */
    const emoticonText = computed(() => (emoticon.value ? UtilRichEmoticon.token(emoticon.value) : ''));
    /** 보낼 본문 = 글 + 로보티콘 토큰. 서버는 토큰 글자도 100자에 센다 */
    const body = computed(() => [draft.value.trim(), emoticonText.value].filter(Boolean).join(' '));
    const busy = ref(false);
    const tooLong = computed(() => UtilIrobitTalk.length(body.value) > UtilIrobitTalk.ANSWER_MAX);

    /** 로보티콘을 고른다(이미 있으면 바꾼다) · null 이면 뺀다 */
    function setEmoticon(id: string | null): void {
        emoticon.value = id;
    }

    /** 댓글 하나를 단다(평문) — 부르는 쪽이 준 함수가 있으면 그걸로 */
    function sendComment(postId: string, content: string, guest: GuestCredentials | null): Promise<CommentView> {
        if (send) return send(content, guest);
        return commentApi.create(postId, { content, contentFormat: 'TEXT', parentId: null, replyToId: null, guest });
    }

    /** 보낸 뒤 칸을 비운다 */
    function clearDraft(): void {
        draft.value = '';
        emoticon.value = null;
    }

    /* ── 비회원 답 — 그 게시판이 비회원 댓글을 받으면 이름·비밀번호를 펼쳐 바로 단다 ── */

    /** 질문 글 게시판 정보(비회원 규칙·댓글 가능 여부·공개 지연) — 게시판별로 한 번 받는다 */
    const boardCache = new Map<string, BoardDetail>();
    const guestBoard = ref<BoardDetail | null>(null);
    const guestOpen = ref(false);
    const guestNameMemory = useGuestNameMemory();
    const guestName = ref(guestNameMemory.defaultName.value);
    const guestPassword = ref('');
    const captchaToken = ref('');
    const captchaProblem = ref<GuestCaptchaProblem | null>(null);
    const guestTried = ref(false);

    const guestRules = computed(() => guestBoard.value?.guestRules ?? null);
    const nameProblem = computed(() => (guestRules.value ? UtilPost.guestNameProblem(guestName.value, guestRules.value) : null));
    const passwordProblem = computed(() => (guestRules.value ? UtilPost.guestPasswordProblem(guestPassword.value, guestRules.value) : null));
    const captchaMissing = computed(() => !!guestRules.value?.captchaRequired && (captchaProblem.value !== null || !captchaToken.value));
    const nameError = computed(() => (guestTried.value && guestRules.value ? UtilPostMessages.guestName(t, nameProblem.value, guestRules.value) : ''));
    const passwordError = computed(() => (guestTried.value && guestRules.value ? UtilPostMessages.guestPassword(t, passwordProblem.value, guestRules.value) : ''));
    const captchaError = computed(() => (guestTried.value && captchaMissing.value ? UtilPostMessages.guestCaptcha(t, captchaProblem.value ?? 'PENDING') : ''));
    /** 공개 지연(분) — 0 이면 바로 보인다 */
    const delayMinutes = computed(() => guestBoard.value?.policy.commentGuestDelayMinutes ?? 0);
    const guestNote = computed(() => (delayMinutes.value > 0 ? t('irobitTalk.guestDelayNote', { time: UtilIrobitTalk.delayText(t, delayMinutes.value) }) : t('irobitTalk.guestNote')));

    /** 주제(게시판)를 바꾸면 그 게시판 규칙으로 다시 — 펼친 칸은 접는다 */
    watch(
        () => target()?.boardSlug,
        () => {
            guestOpen.value = false;
            guestBoard.value = null;
        },
    );

    /** 비회원이 칸을 열 때 — 게시판이 비회원 댓글을 받으면 칸을 펼치고 true, 아니면 로그인 안내 후 false */
    async function openGuest(): Promise<boolean> {
        const to = target();
        if (!to) return false;
        if (guestOpen.value && guestBoard.value) return true;
        let board = boardCache.get(to.boardSlug) ?? null;
        if (!board) {
            try {
                board = await boardApi.board(to.boardSlug);
                boardCache.set(to.boardSlug, board);
            } catch {
                board = null;
            }
        }
        if (!board || !board.viewer.canComment) {
            prompt('comment');
            return false;
        }
        guestBoard.value = board;
        captchaProblem.value = board.guestRules.captchaRequired ? 'PENDING' : null;
        guestName.value = guestNameMemory.initial();
        guestOpen.value = true;
        return true;
    }

    /** 손님이 칸을 누르면 — 비회원 댓글을 받는 게시판이면 이름·비밀번호를 펼치고, 아니면 로그인 안내(시트가 뜨면 칸에서 나온다) */
    function guardFocus(e: FocusEvent): void {
        if (user.value || guestOpen.value) return;
        const el = e.target as HTMLInputElement | null;
        void openGuest().then((ok) => {
            if (ok) void nextTick(() => el?.focus());
            else el?.blur();
        });
    }

    async function submitGuest(to: IrobitTalkAnswerTarget, body: string): Promise<IrobitTalkAnswerSent | null> {
        if (!(await openGuest())) return null;
        guestTried.value = true;
        if (nameProblem.value || passwordProblem.value || captchaMissing.value) return null;
        busy.value = true;
        try {
            guestNameMemory.remember(guestName.value);
            const created = await sendComment(to.postId, body, {
                name: guestName.value.trim(),
                password: guestPassword.value,
                captchaToken: guestRules.value?.captchaRequired ? captchaToken.value : '',
            });
            const delayed = delayMinutes.value > 0;
            clearDraft();
            guestPassword.value = '';
            guestTried.value = false;
            guestOpen.value = false;
            // 비회원 답은 공개 지연 뒤에 보인다 — 부르는 쪽은 `delayed` 면 답 수·최근 답을 덮지 않는다
            toast.success(delayed ? t('irobitTalk.guestSentDelayed', { time: UtilIrobitTalk.delayText(t, delayMinutes.value) }) : t('irobitTalk.answerSent'));
            return { postId: to.postId, created, body, guest: true, delayed };
        } catch (e) {
            toast.error(UtilBoardMessages.of(t, e));
            return null;
        } finally {
            busy.value = false;
        }
    }

    /**
     * 답을 보낸다 — 손님이 칸을 아직 안 열었으면 먼저 비회원 칸을 펼친다(또는 로그인 안내).
     * @returns {Promise<IrobitTalkAnswerSent | null>} 달았으면 새 댓글, 아니면 null.
     */
    async function submit(): Promise<IrobitTalkAnswerSent | null> {
        const to = target();
        const sending = body.value;
        if (!to || busy.value) return null;
        if (!user.value) {
            if (!guestOpen.value) {
                await openGuest();
                return null;
            }
            if (!UtilIrobitTalk.sendable(sending, UtilIrobitTalk.ANSWER_MAX)) return null;
            return submitGuest(to, sending);
        }
        if (!UtilIrobitTalk.sendable(sending, UtilIrobitTalk.ANSWER_MAX)) return null;
        busy.value = true;
        try {
            const created = await sendComment(to.postId, sending, null);
            clearDraft();
            toast.success(t('irobitTalk.answerSent'));
            return { postId: to.postId, created, body: sending, guest: false, delayed: false };
        } catch (e) {
            toast.error(UtilBoardMessages.of(t, e));
            return null;
        } finally {
            busy.value = false;
        }
    }

    return {
        user,
        draft,
        emoticon,
        emoticonText,
        setEmoticon,
        busy,
        tooLong,
        guestBoard,
        guestOpen,
        guestName,
        guestPassword,
        captchaToken,
        captchaProblem,
        nameError,
        passwordError,
        captchaError,
        guestNote,
        guardFocus,
        submit,
    };
}
