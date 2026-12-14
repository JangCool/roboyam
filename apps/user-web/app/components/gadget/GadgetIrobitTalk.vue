<template>
    <!--
        IROBIT 한 줄 토크 가젯(`IROBIT_TALK` — irobit-talk-contract 「홈 가젯」, 시안 talk-irobit-en.png · talk-chip-sizes.png 가운데 · desktop-talk-lower-abc.png B). 휴대폰·PC 같은 모양.
          · 머리: 로봇 아이콘(사이트 로고 로봇 — 꾸미기 아이콘 자리를 이 그림으로) + 「IROBIT 한 줄 토크」(자간 -0.02em, 좁으면 말줄임) + 오른쪽 주제 칩(커뮤니티 · AI·로봇 · 주식).
            칩은 글자 10.5px · 안 여백 2/5px · 간격 2px · 높이 18px, 누르는 영역은 보이지 않게 위아래로 넓힌다(44px). 처음 칩 = 올라온 주제 중 무작위(사용자 2026-12-14 — 볼 때마다 셋 중 하나, `data.initialTopic` 은 고를 수 없을 때만).
            칩을 누르면(PC 는 마우스를 올려도) 그 주제 질문으로 바뀐다. 질문 없는 주제의 칩은 없다(서버가 빼고 `UtilGadget.irobitTalk` 가 한 번 더 거른다). 셋 다 없어도 자리는 두고 「아직 올라온 질문이 없어요」를 보인다.
          · 본문: 「{게시판} · 답은 댓글로 달려요」 → 굵은 질문(16px, 누르면 질문 글) → 최근 답한 회원 아바타 3 + 「답 N」(주황) + 최근 답 한 줄(“…”) → 「한 줄로 답하기…」 칸 + 주황 「답하기」.
            본문에 「아이로빗이 묻습니다」 같은 문구·로봇 말풍선은 넣지 않는다.
          · 답하기: 회원은 바로, 비회원도 그 게시판이 비회원 댓글을 받으면 칸을 누를 때 아래에 이름·비밀번호(+ 자동입력 방지)가 펼쳐져 거기서 단다(사용자 2026-12-14 「가젯 안에 펼치기」).
            비회원 답은 게시판의 공개 지연(기본 180분)을 그대로 따른다 — 올린 뒤 「N시간 뒤에 보여요」 안내, 답 수·최근 답은 덮지 않는다. 게시판이 비회원 댓글을 막으면 지금처럼 로그인 안내(`useLoginPrompt('comment')`).
            이모지·로보티콘 단추는 회원만(비회원은 로그인 안내). 홈에서 바로 그 글의 댓글(`POST /api/posts/{postId}/comments`, 100자 — 서버가 다시 검사)로 달고,
            성공하면 답 수 +1 · 최근 답을 내 답으로 바꾼다(다음 가젯 응답이 정본). 실패는 서버 문구로 알린다.
          · 한 열(모바일): 머리는 카드 밖, 본문은 글 카드와 같은 면(`gadget-news-card`) 한 장 — 일정 가젯과 같은 모양.
        색은 주황 `#d97706`(공지 파랑과 구분) — 글자는 다크 모드에서 amber-400(`UtilIrobitTalk.TEXT_CLASS`).
    -->
    <GadgetFrame :gadget="frameGadget" :empty="false" :plain="cards" class="irobit-talk" :style="robotDarkStyle">
        <template #head>
            <div role="tablist" :aria-label="t('irobitTalk.topics')" class="flex shrink-0 grow-[999] items-center justify-end gap-0.5" data-testid="home-irobit-talk-chips">
                <button
                    v-for="topic in talk?.topics ?? []"
                    :id="tabId(topic.key)"
                    :key="topic.key"
                    type="button"
                    role="tab"
                    :aria-selected="topic.key === current?.key"
                    :aria-controls="panelId"
                    :tabindex="topic.key === current?.key ? 0 : -1"
                    class="irobit-talk-chip relative inline-flex h-[18px] shrink-0 cursor-pointer items-center justify-center whitespace-nowrap rounded-full px-[5px] py-[2px] text-[10.5px] font-bold leading-none focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-amber-600"
                    :class="topic.key === current?.key ? 'bg-[#d97706] text-white' : 'irobit-talk-chip--soft text-amber-700 dark:text-amber-400'"
                    :data-testid="`home-irobit-talk-chip-${topic.key}`"
                    @click="pick(topic.key)"
                    @pointerenter="onHover($event, topic.key)"
                    @keydown.right.prevent="step(1)"
                    @keydown.left.prevent="step(-1)"
                >
                    <span class="chip-label">{{ t(`irobitTalk.topic.${topic.key}`) }}</span>
                </button>
            </div>
        </template>

        <div v-if="current" :id="panelId" role="tabpanel" :aria-labelledby="tabId(current.key)" :class="cards ? 'gadget-news-card mt-1 px-3.5 pb-3.5 pt-3' : 'pt-2.5'" data-testid="home-irobit-talk">
            <p class="m-0 truncate text-xs text-muted-color" data-testid="home-irobit-talk-board">{{ t('irobitTalk.boardLine', { board: boardName }) }}</p>
            <NuxtLink
                :to="postPath"
                class="mt-1 line-clamp-2 text-base font-bold leading-snug tracking-[-0.01em] text-color hover:underline focus-visible:outline-2 focus-visible:outline-primary"
                data-testid="home-irobit-talk-question"
            >
                {{ current.post.title }}
            </NuxtLink>
            <div class="mt-1.5 flex min-w-0 items-center gap-2 text-[0.8125rem]">
                <span v-if="current.recentAvatars.length" class="flex shrink-0 items-center" role="img" :aria-label="t('irobitTalk.recentAnswerers')">
                    <img
                        v-for="(a, i) in current.recentAvatars"
                        :key="`${a.nickname}-${i}`"
                        :src="a.avatarUrl ?? UtilAvatar.FALLBACK_URL"
                        alt=""
                        class="size-5 rounded-full bg-surface-100 object-cover ring-2 ring-[var(--gadget-card-bg)] dark:bg-surface-800"
                        :class="i > 0 ? '-ml-1.5' : ''"
                        loading="lazy"
                        decoding="async"
                    />
                </span>
                <NuxtLink :to="postPath" class="shrink-0 font-bold tabular-nums hover:underline focus-visible:outline-2 focus-visible:outline-primary" :class="UtilIrobitTalk.TEXT_CLASS" data-testid="home-irobit-talk-count">
                    {{ t('irobitTalk.answers', { n: current.commentCount.toLocaleString() }) }}
                </NuxtLink>
                <span v-if="current.latestComment" class="min-w-0 flex-1 truncate text-muted-color" data-testid="home-irobit-talk-latest">
                    <span class="sr-only">{{ t('irobitTalk.latestAnswer', { nickname: current.latestComment.nickname, body: latestText }) }}</span>
                    <!-- 로보티콘은 글자 높이 작은 그림(사용자 2026-12-14 — 「(로보티콘)」 글자 대신). 카탈로그에 없으면 「(로보티콘)」 -->
                    <span aria-hidden="true"
                        >“<template v-for="(seg, i) in latestSegments" :key="i"
                            ><img
                                v-if="seg.kind === 'emoticon' && emoticons.resolve(seg.id)"
                                :src="emoticons.resolve(seg.id)!.url"
                                alt=""
                                class="mx-px inline-block size-[1.35em] object-contain align-[-0.3em]"
                                loading="lazy"
                                decoding="async" /><template v-else>{{ seg.kind === 'text' ? seg.text : t('emoticon.summaryWord') }}</template></template
                        >”</span
                    >
                </span>
            </div>
            <form class="mt-2.5 flex items-center gap-2" data-testid="home-irobit-talk-form" @submit.prevent="submit">
                <label :for="inputId" class="sr-only">{{ t('irobitTalk.answerPlaceholder') }}</label>
                <!-- 이모지·로보티콘 고르기(사용자 2026-12-14) — 칸 안 왼쪽 앞. 로보티콘은 토큰 글자(`:emo-ID:`)로 들어가 아래 칩으로 미리 보인다(짤은 없음). 주식 칩이면 불장콘이 이모지 바로 옆. 손님은 로그인 안내 -->
                <div class="relative min-w-0 flex-1">
                    <span class="absolute left-1 top-1/2 z-[1] -translate-y-1/2">
                        <LazyEmoticonPicker v-if="user" icon :lead-pack="leadPack" :disabled="busy" button-class="size-8! p-0! rounded-full!" @emoji="insertEmoji" @emoticon="insertEmoji(UtilRichEmoticon.token($event))" />
                        <button
                            v-else
                            type="button"
                            class="grid size-8 cursor-pointer place-items-center rounded-full text-muted-color hover:text-color focus-visible:outline-2 focus-visible:outline-amber-600"
                            :aria-label="t('emoticon.pickerButton')"
                            data-testid="home-irobit-talk-emoji-guest"
                            @click="prompt('comment')"
                        >
                            <i class="pi pi-face-smile" aria-hidden="true" />
                        </button>
                    </span>
                    <input
                        :id="inputId"
                        ref="inputEl"
                        v-model="draft"
                        type="text"
                        enterkeyhint="send"
                        autocomplete="off"
                        :maxlength="UtilIrobitTalk.ANSWER_MAX"
                        :placeholder="t('irobitTalk.answerPlaceholder')"
                        :readonly="!user && !guestOpen"
                        :aria-invalid="tooLong || undefined"
                        class="irobit-talk-input h-10 w-full min-w-0 rounded-full border bg-transparent pl-10 pr-4 text-sm text-color placeholder:text-muted-color focus-visible:outline-2 focus-visible:-outline-offset-1 focus-visible:outline-amber-600"
                        data-testid="home-irobit-talk-input"
                        @focus="guardFocus"
                    />
                </div>
                <button
                    type="submit"
                    :disabled="busy"
                    class="inline-flex h-10 shrink-0 cursor-pointer items-center justify-center rounded-full bg-[#d97706] px-4 text-sm font-bold text-white hover:brightness-105 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-amber-600 disabled:cursor-default disabled:opacity-60"
                    data-testid="home-irobit-talk-submit"
                >
                    {{ t('irobitTalk.answerSubmit') }}
                </button>
            </form>
            <!-- 비회원 칸 — 이름 · 비밀번호(수정·삭제용) · 자동입력 방지. 댓글 폼과 같은 부품(`BoardGuestFields` 의 `comment` 배치)을 위아래로 -->
            <div v-if="!user && guestOpen && guestBoard" class="talk-guest-grid mt-2 grid gap-1.5" data-testid="home-irobit-talk-guest">
                <BoardGuestFields
                    v-model:name="guestName"
                    v-model:password="guestPassword"
                    v-model:captcha-token="captchaToken"
                    :rules="guestBoard.guestRules"
                    :name-error="nameError"
                    :password-error="passwordError"
                    :captcha-error="captchaError"
                    :submitting="busy"
                    layout="comment"
                    @update:captcha-problem="captchaProblem = $event"
                />
                <p class="m-0 px-1 text-xs text-muted-color [grid-area:note]">{{ guestNote }}</p>
            </div>
            <LazyEmoticonTokenPreview v-if="hasToken" :text="draft" class="mt-1.5" @remove="draft = UtilRichEmoticon.removeAt(draft, $event)" />
            <p v-if="tooLong" class="m-0 mt-1 px-1 text-xs text-red-600 dark:text-red-400" role="alert">{{ t('irobitTalk.answerTooLong', { max: UtilIrobitTalk.ANSWER_MAX }) }}</p>
        </div>
        <div v-else :class="cards ? 'gadget-news-card mt-1 px-3.5 py-5' : 'py-5'" class="flex flex-col items-center justify-center gap-1 text-center" data-testid="home-irobit-talk-empty">
            <p class="m-0 text-sm font-bold text-color">{{ t('irobitTalk.empty') }}</p>
            <p class="m-0 text-xs text-muted-color">{{ t('irobitTalk.emptyHint') }}</p>
        </div>
    </GadgetFrame>
</template>

<script setup lang="ts">
import UtilRichEmoticon from '#layers/rich-editor/utils/util-rich-emoticon';
import UtilRichJjal from '#layers/rich-editor/utils/util-rich-jjal';
import type { Gadget, IrobitTalkTopic, IrobitTalkTopicKey } from '~/composables/gadget/api/useGadgetApi.types';
import UtilAvatar from '~/utils/util-avatar';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilEmoticon from '~/utils/util-emoticon';
import UtilEmoticonMessages from '~/utils/util-emoticon-messages';
import UtilGadget from '~/utils/util-gadget';
import UtilIrobitTalk from '~/utils/util-irobit-talk';
import UtilPost from '~/utils/util-post';
import UtilPostMessages from '~/utils/util-post-messages';
import type { BoardDetail } from '~/composables/board/api/useBoardApi.types';
import type { GuestCaptchaProblem } from '~/composables/board/useGuestCaptcha.types';

interface Props {
    gadget: Gadget;
}

const props = withDefaults(defineProps<Props>(), {});

const { t } = useI18n();
const { localizedName } = useLocalizedName();
const { user } = useAuth();
const { prompt } = useLoginPrompt();
const toast = useAppToast();
const commentApi = useCommentApi();

/** 한 열(모바일) — 본문을 글 카드와 같은 면 한 장에 */
const cards = useGadgetStacked();

const uid = useId();
const panelId = `${uid}-panel`;
const inputId = `${uid}-input`;

function tabId(key: IrobitTalkTopicKey): string {
    return `${uid}-tab-${key}`;
}

/** 읽은 데이터 — 없으면 null(질문이 하나도 없음 — 빈 안내를 보인다) */
const talk = computed(() => UtilGadget.irobitTalk(props.gadget.data));

/**
 * 틀에 넘길 가젯 — 제목이 비면 기본 이름, 머리 아이콘은 사이트 로고 로봇 — 배경은 다른 가젯 아이콘과 같은 운영자 꾸미기 그대로(옅은 주황은 다크 모드에서 안 보였다, 사용자 2026-12-14)
 */
const frameGadget = computed<Gadget>(() => ({
    ...props.gadget,
    title: props.gadget.title || t('irobitTalk.title'),
    style: {
        ...props.gadget.style,
        iconSource: 'UPLOAD',
        iconUpload: { fileId: '', url: UtilIrobitTalk.ROBOT_URL, svg: false },
    },
}));

/** 다크 모드 머리 로봇 그림 주소(아래 `<style>` 이 쓴다) */
const robotDarkStyle = { '--irobit-robot-dark': `url('${UtilIrobitTalk.ROBOT_DARK_URL}')` };

/**
 * 고른 주제 — 처음은 올라온 주제 중 무작위(볼 때마다 다르게). 서버에서 그린 값을 화면이 이어받아야 깜빡이지 않아 `useState` 에 두고,
 * 서버 렌더 · 화면 안에서 홈으로 다시 올 때만 새로 뽑는다(이어받는 중엔 그대로). 가젯 응답이 바뀌어 그 주제가 없어지면 가장 최근 질문의 주제로
 */
const picked = useState<IrobitTalkTopicKey | null>(`irobit-talk-pick-${props.gadget.id}`, () => null);
if (import.meta.server || !useNuxtApp().isHydrating) {
    const topics = talk.value?.topics ?? [];
    picked.value = topics.length ? topics[Math.floor(Math.random() * topics.length)]!.key : null;
}
/** 내가 방금 단 답 — 글 ID 별로 답 수 · 최근 답을 덮는다(다음 가젯 응답이 정본) */
const localAnswers = ref<Record<string, { added: number; nickname: string; body: string; createdAt: string }>>({});

const current = computed<IrobitTalkTopic | null>(() => {
    const data = talk.value;
    if (!data) return null;
    const topic = data.topics.find((v) => v.key === picked.value) ?? data.topics.find((v) => v.key === data.initialTopic) ?? data.topics[0] ?? null;
    if (!topic) return null;
    const mine = localAnswers.value[topic.post.id];
    if (!mine) return topic;
    return { ...topic, commentCount: topic.commentCount + mine.added, latestComment: { nickname: mine.nickname, body: mine.body, createdAt: mine.createdAt } };
});

const boardName = computed(() => (current.value ? localizedName(current.value.board.name, current.value.board.nameEn) : ''));
const postPath = computed(() => (current.value ? `/posts/${encodeURIComponent(current.value.post.id)}` : '/'));

function pick(key: IrobitTalkTopicKey): void {
    picked.value = key;
}

/** PC 는 마우스를 올려도 바뀐다 — 터치·펜은 누를 때만(올림 신호가 누름과 함께 와 두 번 바뀌지 않게) */
function onHover(e: PointerEvent, key: IrobitTalkTopicKey): void {
    if (e.pointerType === 'mouse') pick(key);
}

/** 화살표로 칩 옮기기(탭 목록 키보드 규칙) */
function step(delta: number): void {
    const list = talk.value?.topics ?? [];
    if (list.length === 0 || !current.value) return;
    const at = list.findIndex((v) => v.key === current.value!.key);
    const next = list[(at + delta + list.length) % list.length]!;
    pick(next.key);
    document.getElementById(tabId(next.key))?.focus();
}

const draft = ref('');
const busy = ref(false);
const tooLong = computed(() => UtilIrobitTalk.length(draft.value.trim()) > UtilIrobitTalk.ANSWER_MAX);

const inputEl = ref<HTMLInputElement | null>(null);
/** 넣은 로보티콘이 있으면 칸 아래 칩으로 보인다 */
const hasToken = computed(() => UtilRichEmoticon.has(draft.value));
/** 주식 칩이면 불장콘 팩을 고르기 창 맨 앞에 */
const leadPack = computed(() => (current.value?.key === 'STOCK' ? UtilEmoticon.STOCK_PACK_PATH : undefined));
/** 최근 답 한 줄 — 로보티콘·짤 토큰은 「(이모티콘)」 같은 말로 */
const latestText = computed(() => UtilEmoticonMessages.summary(t, current.value?.latestComment?.body));
const emoticons = useEmoticonCatalog();
/** 최근 답을 글자·로보티콘 조각으로 — 서버가 80자에서 잘라 끝에 남은 토큰 조각(`:emo-12`)은 지우고, 짤 토큰은 「(짤)」 글자로 */
const latestSegments = computed(() => {
    const body = (current.value?.latestComment?.body ?? '').replace(/:(?:emo|jjal)-\d*$/, '');
    const text = UtilRichJjal.has(body) ? UtilRichJjal.summarize(body, t('jjal.summaryWord')) : body;
    return UtilRichEmoticon.split(text);
});
watch(
    latestSegments,
    (segs) => {
        if (import.meta.client && segs.some((seg) => seg.kind === 'emoticon')) void emoticons.ensureLoaded();
    },
    { immediate: true },
);

/** 고른 이모지를 커서 자리에 넣고 칸으로 돌아간다(커서는 넣은 글자 뒤) */
function insertEmoji(value: string): void {
    const el = inputEl.value;
    const start = el?.selectionStart ?? draft.value.length;
    const end = el?.selectionEnd ?? start;
    draft.value = draft.value.slice(0, start) + value + draft.value.slice(end);
    void nextTick(() => {
        if (!el) return;
        el.focus();
        const at = start + value.length;
        el.setSelectionRange(at, at);
    });
}

/* ── 비회원 답(사용자 2026-12-14) — 그 게시판이 비회원 댓글을 받으면 이름·비밀번호를 펼쳐 바로 단다 ── */

const boardApi = useBoardApi();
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
/** 공개 지연 안내 — 0 이면 바로 보인다 */
const delayMinutes = computed(() => guestBoard.value?.policy.commentGuestDelayMinutes ?? 0);
const guestNote = computed(() => (delayMinutes.value > 0 ? t('irobitTalk.guestDelayNote', { time: UtilIrobitTalk.delayText(t, delayMinutes.value) }) : t('irobitTalk.guestNote')));

/** 주제를 바꾸면 그 게시판 규칙으로 다시(펼친 칸은 접는다) */
watch(
    () => current.value?.board.slug,
    () => {
        guestOpen.value = false;
        guestBoard.value = null;
    },
);

/** 비회원이 칸을 열 때 — 게시판이 비회원 댓글을 받으면 칸을 펼치고 true, 아니면 로그인 안내 후 false */
async function openGuest(): Promise<boolean> {
    const topic = current.value;
    if (!topic) return false;
    if (guestOpen.value && guestBoard.value) return true;
    let board = boardCache.get(topic.board.slug) ?? null;
    if (!board) {
        try {
            board = await boardApi.board(topic.board.slug);
            boardCache.set(topic.board.slug, board);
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

async function submitGuest(topic: IrobitTalkTopic, body: string): Promise<void> {
    if (!(await openGuest())) return;
    guestTried.value = true;
    if (nameProblem.value || passwordProblem.value || captchaMissing.value) return;
    busy.value = true;
    try {
        guestNameMemory.remember(guestName.value);
        await commentApi.create(topic.post.id, {
            content: body,
            contentFormat: 'TEXT',
            parentId: null,
            replyToId: null,
            guest: { name: guestName.value.trim(), password: guestPassword.value, captchaToken: guestRules.value?.captchaRequired ? captchaToken.value : '' },
        });
        draft.value = '';
        guestPassword.value = '';
        guestTried.value = false;
        guestOpen.value = false;
        // 비회원 답은 공개 지연 뒤에 보인다 — 답 수·최근 답은 덮지 않는다
        toast.success(delayMinutes.value > 0 ? t('irobitTalk.guestSentDelayed', { time: UtilIrobitTalk.delayText(t, delayMinutes.value) }) : t('irobitTalk.answerSent'));
    } catch (e) {
        toast.error(UtilBoardMessages.of(t, e));
    } finally {
        busy.value = false;
    }
}

async function submit(): Promise<void> {
    const topic = current.value;
    const body = draft.value.trim();
    if (!user.value) {
        if (!topic || busy.value) return;
        if (!guestOpen.value) {
            await openGuest();
            return;
        }
        if (!UtilIrobitTalk.sendable(body, UtilIrobitTalk.ANSWER_MAX)) return;
        await submitGuest(topic, body);
        return;
    }
    if (!topic || busy.value || !UtilIrobitTalk.sendable(body, UtilIrobitTalk.ANSWER_MAX)) return;
    busy.value = true;
    try {
        const created = await commentApi.create(topic.post.id, { content: body, contentFormat: 'TEXT', parentId: null, replyToId: null, guest: null });
        const prev = localAnswers.value[topic.post.id];
        localAnswers.value = {
            ...localAnswers.value,
            [topic.post.id]: { added: (prev?.added ?? 0) + 1, nickname: user.value?.nickname ?? '', body: body.slice(0, 80), createdAt: created.createdAt },
        };
        draft.value = '';
        toast.success(t('irobitTalk.answerSent'));
    } catch (e) {
        toast.error(UtilBoardMessages.of(t, e));
    } finally {
        busy.value = false;
    }
}
</script>

<style scoped>
/* 머리 제목 자간 — 폭 360 에서도 「IROBIT 한 줄 토크」가 칩과 함께 한 줄에 들어간다(더 좁으면 틀의 말줄임) */
.irobit-talk :deep(.gadget-head h2) {
    letter-spacing: -0.02em;
}
/* 고르지 않은 칩 — 옅은 주황 바탕(다크는 조금 진하게) */
.irobit-talk-chip--soft {
    background: color-mix(in srgb, #d97706 12%, transparent);
}
:global([data-color-scheme='dark']) .irobit-talk-chip--soft {
    background: color-mix(in srgb, #d97706 22%, transparent);
}
/* 칩의 누르는 영역 — 보이지 않게 위아래로 넓힌다(18px → 44px), 옆 칩과 겹치지 않게 좌우는 간격의 절반만 */
.irobit-talk-chip::before {
    content: '';
    position: absolute;
    inset: -13px -1px;
}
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

<style>
/* 다크 모드: 머리 아이콘 로봇을 어두운 바탕용 그림으로(틀이 그리는 그림이라 주소 대신 content 로 바꾼다 — 주소는 `robotDarkStyle`, scoped 의 :global 은 뒤 선택자를 버려 따로 둔다) */
html[data-color-scheme='dark'] .irobit-talk .gadget-icon img[src*='irobit-logo-ko-light'] {
    content: var(--irobit-robot-dark);
}
</style>
