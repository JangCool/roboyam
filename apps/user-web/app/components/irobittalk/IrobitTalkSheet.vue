<template>
    <!--
        홈 위에 겹쳐 뜨는 한 줄 토크 시트(사용자 확정 시안 「A′ — 질문에 답이 달리는 모양」, design/irobit-talk-sheet-mockup talk-sheet-v2.js `aprime`).
        가젯(`GadgetIrobitTalk`)의 질문·「답 N」을 누르면 열린다 — 열림은 주소 쿼리 `?talk={postId}`(가젯이 정한다, 뒤로 가기로 닫힘). 대화방(채팅)처럼 보이지 않게 말풍선 꼬리·오른쪽 정렬·날짜 구분선은 없다.
          · 모바일: 아래에서 올라오는 시트(화면 높이 86%, 손잡이·머리를 아래로 끌면 닫힘), PC(md 이상): 가운데 폭 480px 창. 초점 가두기·Esc·바깥 누르기는 PrimeVue Dialog(`AppSheet` 와 같은 방식).
          · 머리: 로봇 아이콘 + 「IROBIT 한 줄 토크」 + 주제 칩(가젯과 같은 데이터 — 누르면 시트 안에서 그 주제 질문으로) + ✕.
          · 질문: 로봇이 묻는 말풍선(`IrobitTalkBubble compact`) 안에 「{게시판} 게시판에서 묻습니다 · {날짜}」 + 굵은 질문.
          · 통계 줄: 최근 답한 회원 아바타 3 + 주황 「답 N」 + 정렬(최신 · 오래된 — 서버 댓글 API 가 주는 정렬만, 공감순은 없다).
          · 답 목록: 모두 왼쪽, 질문에서 내려오는 가는 주황 세로선에 가지처럼. 답 = 28px 아바타 + 꼬리 없는 둥근 카드(닉네임 · 「나」 · 시간 · 「새 답」 · 오른쪽 ♡ 수 / 답 글).
            내 답은 옅은 주황 바탕. 원댓글 중 보이는 것만(답글·지운·숨긴·공개 전 답은 뺀다). 더 있으면 「이전 답 더 보기」.
          · 아래 고정: 「‹ 지난 토크」(그 게시판의 한 줄 토크 말머리 목록) · 「할 말이 많다면 {게시판}에 글로 쓰기 ›」(글 상세의 같은 링크와 같은 곳) + 답하기 칸(가젯과 같은 `IrobitTalkAnswerForm`).
        다크 모드: 바탕은 Dialog 면, 주황 바탕은 투명 섞기(color-mix)라 그대로 읽히고 글자 주황은 `UtilIrobitTalk.TEXT_CLASS`.
    -->
    <Dialog
        :visible="visible"
        modal
        :closable="false"
        :draggable="false"
        dismissable-mask
        :position="desktop ? 'center' : 'bottom'"
        :aria-labelledby="titleId"
        :style="desktop ? { width: '30rem', maxWidth: 'calc(100vw - 2rem)', height: 'min(86dvh, 46rem)' } : { width: '100%', maxWidth: '100%', margin: '0', height: '86dvh', maxHeight: '86dvh' }"
        :pt="{ root: { class: desktop ? 'overflow-hidden' : 'overflow-hidden rounded-t-[18px]! rounded-b-none! border-x-0! border-b-0!' } }"
        @update:visible="onVisible"
        @show="focusClose"
        @after-hide="resetDrag"
    >
        <template #container>
            <div ref="panelEl" class="flex h-full min-h-0 flex-col" data-testid="irobit-talk-sheet">
                <!-- 손잡이 · 머리 — 모바일은 여기를 아래로 끌면 닫힌다(단추 위에서 시작한 끌기는 제외) -->
                <div class="shrink-0" :class="desktop ? 'pt-2.5' : 'touch-none'" @pointerdown="dragStart" @pointermove="dragMove" @pointerup="dragEnd" @pointercancel="dragEnd">
                    <div v-if="!desktop" class="mx-auto mb-0.5 mt-2 h-1 w-[38px] rounded-full bg-surface-300 dark:bg-surface-600" aria-hidden="true" />
                    <div class="flex items-center gap-2 pb-1 pl-4 pr-2.5 pt-1.5">
                        <!-- 머리 아이콘 — 홈 가젯 제목 아이콘과 같은 바탕(`gadget-icon` 옅은 주 색상 네모, main.css) --><span class="gadget-icon shrink-0" data-icon-bg="soft" aria-hidden="true">
                            <img :src="UtilIrobitTalk.ROBOT_URL" alt="" class="site-logo-light block size-[1.15em] object-contain" />
                            <img :src="UtilIrobitTalk.ROBOT_DARK_URL" alt="" class="site-logo-dark block size-[1.15em] object-contain" />
                        </span>
                        <h2 :id="titleId" class="m-0 min-w-0 truncate text-[15px] font-extrabold tracking-[-0.02em] text-color">{{ t('irobitTalk.title') }}</h2>
                        <div role="tablist" :aria-label="t('irobitTalk.topics')" class="ml-auto flex shrink-0 items-center gap-0.5" data-testid="irobit-talk-sheet-chips">
                            <button
                                v-for="item in topics"
                                :id="tabId(item.key)"
                                :key="item.key"
                                type="button"
                                role="tab"
                                :aria-selected="item.key === topic?.key"
                                :aria-controls="panelId"
                                :tabindex="item.key === topic?.key ? 0 : -1"
                                class="relative inline-flex h-5 shrink-0 cursor-pointer items-center justify-center whitespace-nowrap rounded-full px-[7px] text-[11px] font-bold leading-none focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-amber-600"
                                :class="item.key === topic?.key ? 'bg-[#d97706] text-white' : 'bg-[color-mix(in_srgb,#d97706_12%,transparent)] text-amber-700 dark:bg-[color-mix(in_srgb,#d97706_22%,transparent)] dark:text-amber-400'"
                                :data-testid="`irobit-talk-sheet-chip-${item.key}`"
                                @click="emit('pick', item.key)"
                                @keydown.right.prevent="step(1)"
                                @keydown.left.prevent="step(-1)"
                            >
                                <span class="chip-label">{{ t(`irobitTalk.topic.${item.key}`) }}</span>
                            </button>
                        </div>
                        <button
                            type="button"
                            class="grid size-8 shrink-0 cursor-pointer place-items-center rounded-full text-muted-color hover:bg-surface-100 hover:text-color focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800"
                            ref="closeEl"
                            :aria-label="t('common.close')"
                            data-testid="irobit-talk-sheet-close"
                            @click="emit('close')"
                        >
                            <i class="pi pi-times text-[15px]" aria-hidden="true" />
                        </button>
                    </div>
                </div>

                <template v-if="topic">
                    <div :id="panelId" role="tabpanel" :aria-labelledby="tabId(topic.key)" class="flex min-h-0 flex-1 flex-col">
                        <!-- 질문 — 로봇이 묻는 말풍선 -->
                        <div class="shrink-0 px-4 pb-3 pt-2">
                            <IrobitTalkBubble on compact>
                                <p class="m-0 truncate text-[11.5px] text-amber-800 dark:text-amber-300" data-testid="irobit-talk-sheet-board">
                                    {{ t('irobitTalk.askedIn', { board: boardName }) }} · {{ dateLabel }}
                                </p>
                                <p class="m-0 mt-0.5 break-words text-[17.5px] font-extrabold leading-[1.35] tracking-[-0.02em] text-color" data-testid="irobit-talk-sheet-question">{{ topic.post.title }}</p>
                            </IrobitTalkBubble>
                        </div>

                        <!-- 통계 줄 — 최근 답한 회원 · 답 N · 정렬 -->
                        <div class="flex shrink-0 items-center gap-1.5 border-b border-surface pb-2.5 pl-[62px] pr-4 text-[12.5px]">
                            <span v-if="topic.recentAvatars.length" class="flex shrink-0 items-center" role="img" :aria-label="t('irobitTalk.recentAnswerers')">
                                <img
                                    v-for="(a, i) in topic.recentAvatars"
                                    :key="`${a.nickname}-${i}`"
                                    :src="a.avatarUrl ?? UtilAvatar.FALLBACK_URL"
                                    alt=""
                                    class="size-[18px] rounded-full bg-surface-100 object-cover ring-2 ring-[var(--p-dialog-background)] dark:bg-surface-800"
                                    :class="i > 0 ? '-ml-1.5' : ''"
                                    loading="lazy"
                                    decoding="async"
                                />
                            </span>
                            <span class="shrink-0 font-extrabold tabular-nums" :class="UtilIrobitTalk.TEXT_CLASS" data-testid="irobit-talk-sheet-count">{{ t('irobitTalk.answers', { n: answerCount.toLocaleString() }) }}</span>
                            <div role="group" :aria-label="t('irobitTalk.sortLabel')" class="ml-auto flex shrink-0 gap-0.5">
                                <button
                                    v-for="s in SORTS"
                                    :key="s.value"
                                    type="button"
                                    :aria-pressed="list.sort.value === s.value"
                                    class="inline-flex h-[22px] cursor-pointer items-center rounded-full px-2 text-[11.5px] leading-none focus-visible:outline-2 focus-visible:outline-primary"
                                    :class="list.sort.value === s.value ? 'bg-surface-700 font-bold text-white dark:bg-surface-200 dark:text-surface-900' : 'text-muted-color hover:text-color'"
                                    :data-testid="`irobit-talk-sheet-sort-${s.value}`"
                                    @click="list.setSort(s.value)"
                                >
                                    <span class="chip-label">{{ t(s.label) }}</span>
                                </button>
                            </div>
                        </div>

                        <!-- 답 목록 -->
                        <div class="min-h-0 flex-1 overflow-y-auto overscroll-contain px-3.5 py-2.5" :aria-busy="list.state.value === 'loading'" data-testid="irobit-talk-sheet-list">
                            <p v-if="list.state.value === 'loading' && !list.answers.value.length" class="m-0 flex items-center gap-1.5 py-6 pl-2 text-sm text-muted-color" role="status">
                                <i class="pi pi-spin pi-spinner text-xs" aria-hidden="true" />{{ t('irobitTalk.answersLoading') }}
                            </p>
                            <div v-else-if="list.state.value === 'error'" class="flex flex-col items-start gap-2 py-6 pl-2 text-sm text-muted-color">
                                <p class="m-0">{{ list.errorMessage.value }}</p>
                                <Button type="button" :label="t('common.retry')" size="small" severity="secondary" variant="outlined" @click="reload" />
                            </div>
                            <p v-else-if="list.state.value === 'ready' && !list.answers.value.length" class="m-0 py-6 pl-2 text-sm text-muted-color" data-testid="irobit-talk-sheet-empty">{{ t('irobitTalk.answersEmpty') }}</p>
                            <ol v-else class="talk-thread m-0 list-none p-0">
                                <li v-for="c in list.answers.value" :key="c.id" class="talk-answer relative flex gap-2 pl-[22px]" data-testid="irobit-talk-sheet-answer">
                                    <img :src="avatarOf(c)" alt="" class="mt-0.5 size-7 shrink-0 rounded-full bg-surface-100 object-cover dark:bg-surface-800" loading="lazy" decoding="async" />
                                    <div
                                        class="min-w-0 flex-1 rounded-xl px-[11px] pb-2 pt-[7px]"
                                        :class="c.mine ? 'bg-[color-mix(in_srgb,#d97706_10%,transparent)] dark:bg-[color-mix(in_srgb,#d97706_18%,transparent)]' : 'bg-surface-100 dark:bg-surface-800'"
                                    >
                                        <p class="m-0 flex min-w-0 items-center gap-[5px] text-[11.5px] text-muted-color">
                                            <span class="min-w-0 truncate font-bold text-color">{{ nameOf(c) }}</span>
                                            <span v-if="c.mine" class="inline-flex h-4 shrink-0 items-center justify-center rounded bg-[#d97706] px-1 text-[10px] font-extrabold leading-none text-white">
                                                <span class="chip-label">{{ t('irobitTalk.mine') }}</span>
                                            </span>
                                            <span class="shrink-0">{{ time.ago(c.createdAt) }}</span>
                                            <span v-if="list.fresh.value.has(c.id)" class="shrink-0 text-[10.5px] font-bold" :class="UtilIrobitTalk.TEXT_CLASS">· {{ t('irobitTalk.newAnswer') }}</span>
                                            <button
                                                type="button"
                                                class="-my-1 -mr-1.5 ml-auto inline-flex shrink-0 cursor-pointer items-center gap-1 rounded-full px-1.5 py-1 leading-none focus-visible:outline-2 focus-visible:outline-primary"
                                                :class="c.liked ? 'text-rose-600 dark:text-rose-400' : 'text-surface-400 hover:text-color'"
                                                :aria-label="t('irobitTalk.likeLabel', { n: c.likeCount })"
                                                :aria-pressed="c.liked"
                                                :disabled="list.reacting.value === c.id"
                                                data-testid="irobit-talk-sheet-like"
                                                @click="like(c)"
                                            >
                                                <i :class="c.liked ? 'pi pi-heart-fill' : 'pi pi-heart'" class="text-[11px]" aria-hidden="true" />
                                                <span v-if="c.likeCount > 0" class="tabular-nums">{{ c.likeCount.toLocaleString() }}</span>
                                            </button>
                                        </p>
                                        <p class="talk-body m-0 mt-px break-words text-sm leading-[1.45] text-color"><EmoticonText :text="bodyOf(c)" /></p>
                                    </div>
                                </li>
                            </ol>
                            <button
                                v-if="list.hasMore.value"
                                type="button"
                                class="ml-[22px] mt-1 cursor-pointer rounded px-2 py-1.5 text-[0.8125rem] font-semibold hover:underline focus-visible:outline-2 focus-visible:outline-primary"
                                :class="UtilIrobitTalk.TEXT_CLASS"
                                data-testid="irobit-talk-sheet-more"
                                @click="list.more()"
                            >
                                {{ list.sort.value === 'LATEST' ? t('irobitTalk.olderAnswers') : t('irobitTalk.moreAnswers') }}
                            </button>
                        </div>

                        <!-- 아래 고정 — 지난 토크 · 글로 쓰기 · 답하기 칸 -->
                        <div class="shrink-0 border-t border-surface px-3.5 pb-[max(0.875rem,env(safe-area-inset-bottom))] pt-2">
                            <div class="mx-1 mb-2 flex items-center justify-between gap-3 text-xs text-muted-color">
                                <NuxtLink :to="pastTo" class="shrink-0 rounded hover:text-color hover:underline focus-visible:outline-2 focus-visible:outline-primary" data-testid="irobit-talk-sheet-past">
                                    ‹ {{ t('irobitTalk.pastTalks') }}
                                </NuxtLink>
                                <NuxtLink :to="writeTo" class="min-w-0 truncate rounded hover:underline focus-visible:outline-2 focus-visible:outline-primary" data-testid="irobit-talk-sheet-write">
                                    {{ t('irobitTalk.sheetWriteLead') }} <span class="font-bold" :class="UtilIrobitTalk.TEXT_CLASS">{{ t('irobitTalk.writeMoreLink', { board: boardName }) }} ›</span>
                                </NuxtLink>
                            </div>
                            <IrobitTalkAnswerForm
                                :post-id="topic.post.id"
                                :board-slug="topic.board.slug"
                                :stock="topic.key === 'STOCK'"
                                :placeholder="t('irobitTalk.answerPlaceholderSheet')"
                                testid="irobit-talk-sheet"
                                @sent="onSent"
                            />
                        </div>
                    </div>
                </template>
            </div>
        </template>
    </Dialog>
</template>

<script setup lang="ts">
import UtilRichText from '#layers/rich-editor/utils/util-rich-text';
import UtilTime from '#layers/display-time/utils/util-time';
import type { CommentSort, CommentView } from '~/composables/board/api/useCommentApi.types';
import type { IrobitTalkTopic, IrobitTalkTopicKey } from '~/composables/gadget/api/useGadgetApi.types';
import type { IrobitTalkAnswerSent } from '~/composables/irobittalk/useIrobitTalkAnswer.types';
import UtilAnonymousMessages from '~/utils/util-anonymous-messages';
import UtilAvatar from '~/utils/util-avatar';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilIrobitTalk from '~/utils/util-irobit-talk';

interface Props {
    /** 열려 있는가 — 부르는 쪽이 주소 쿼리로 정한다 */
    visible: boolean;
    /** 가젯과 같은 주제 목록(방금 단 답을 덮은 값) */
    topics: IrobitTalkTopic[];
    /** 시트가 보이는 주제 — 없으면 머리만 */
    topic: IrobitTalkTopic | null;
}

const props = withDefaults(defineProps<Props>(), {});

const emit = defineEmits<{
    close: [];
    pick: [key: IrobitTalkTopicKey];
    sent: [value: IrobitTalkAnswerSent];
}>();

const { t } = useI18n();
const { localizedName } = useLocalizedName();
const { user } = useAuth();
const { prompt } = useLoginPrompt();
const toast = useAppToast();
const desktop = useIsDesktop();
const time = useDisplayTime();
const decorations = useMyDecoration();
const { bySlug } = useBoards();

const uid = useId();
const titleId = `${uid}-title`;
const panelId = `${uid}-panel`;

function tabId(key: IrobitTalkTopicKey): string {
    return `${uid}-tab-${key}`;
}

const SORTS: { value: CommentSort; label: string }[] = [
    { value: 'LATEST', label: 'irobitTalk.sortLatest' },
    { value: 'OLDEST', label: 'irobitTalk.sortOldest' },
];

const list = useIrobitTalkAnswers();

const boardName = computed(() => (props.topic ? localizedName(props.topic.board.name, props.topic.board.nameEn) : ''));
/** 질문 날짜 — 오늘(서비스 날짜) 올렸으면 「오늘」, 아니면 짧은 날짜(게시판 고정 줄과 같은 규칙) */
const dateLabel = computed(() => {
    const at = props.topic?.post.createdAt;
    if (!at) return '';
    const day = UtilTime.serviceDayOf(at);
    return day !== null && day === UtilTime.serviceDayOf(Date.now()) ? t('irobitTalk.today') : time.value.shortDate(at);
});
/** 답 수 — 목록을 받았으면 서버 수(+ 방금 단 답), 받기 전이면 가젯 값 */
const answerCount = computed(() => list.count.value ?? props.topic?.commentCount ?? 0);

/** 「지난 토크」 — 그 게시판의 한 줄 토크 말머리 목록(말머리를 모르면 게시판 목록) */
const pastTo = computed(() => {
    const slug = props.topic?.board.slug ?? '';
    const prefix = bySlug(slug)?.prefixes.find((p) => p.commonKey === UtilIrobitTalk.PREFIX_KEY);
    return prefix ? `/boards/${encodeURIComponent(slug)}?prefix=${encodeURIComponent(prefix.id)}` : `/boards/${encodeURIComponent(slug)}`;
});
/** 「{게시판}에 글로 쓰기」 — 질문 글 화면의 같은 링크와 같은 곳 */
const writeTo = computed(() => `/write?board=${encodeURIComponent(props.topic?.board.slug ?? '')}`);

/** 열리거나 주제가 바뀌면 그 질문의 답을 받는다(닫으면 멈춘다) */
watch(
    () => [props.visible, props.topic?.post.id] as const,
    ([open, postId]) => {
        if (open && postId) void list.load(postId);
        else if (!open) list.stop();
    },
    { immediate: true },
);

function reload(): void {
    if (props.topic) void list.load(props.topic.post.id);
}

/** 화살표로 칩 옮기기(탭 목록 키보드 규칙) */
function step(delta: number): void {
    const all = props.topics;
    if (all.length === 0 || !props.topic) return;
    const at = all.findIndex((v) => v.key === props.topic!.key);
    const next = all[(at + delta + all.length) % all.length]!;
    emit('pick', next.key);
    document.getElementById(tabId(next.key))?.focus();
}

function avatarOf(c: CommentView): string {
    return decorations.avatarOf(c.author.memberId, c.author.avatarUrl ?? null) ?? UtilAvatar.FALLBACK_URL;
}

function nameOf(c: CommentView): string {
    return UtilAnonymousMessages.authorName(t, c.author);
}

/** 답 글 — 한 줄 답은 평문(TEXT)이고, 옛 에디터 댓글(HTML)이면 글자만 */
function bodyOf(c: CommentView): string {
    const content = c.content ?? '';
    return c.contentFormat === 'HTML' ? UtilRichText.plainText(content) : content;
}

/** ♡ — 손님은 로그인 안내, 이미 누른 답은 알림(추천은 취소가 없다) */
async function like(c: CommentView): Promise<void> {
    if (!user.value) return prompt('like');
    if (c.liked) return toast.show(t('comment.alreadyLiked'));
    try {
        await list.like(c);
    } catch (e) {
        if (e instanceof ApiError && e.code === 'UNAUTHENTICATED') return prompt('like');
        toast.error(UtilBoardMessages.of(t, e));
    }
}

/** 답을 달았다 — 공개 지연 비회원 답이 아니면 목록 맨 위에 붙이고 가젯에도 알린다 */
function onSent(sent: IrobitTalkAnswerSent): void {
    if (!sent.delayed) list.prepend(sent.created);
    emit('sent', sent);
}

function onVisible(next: boolean): void {
    if (!next) emit('close');
}

/** 열리면 ✕ 에 초점 — 직접 그린 창(`#container`)이라 Dialog 가 초점 둘 곳을 못 찾는다. 입력칸에 두지 않는다(휴대폰 자판이 바로 뜬다) */
const closeEl = ref<HTMLButtonElement | null>(null);
function focusClose(): void {
    closeEl.value?.focus({ preventScroll: true });
}

/* ── 모바일: 손잡이·머리를 아래로 끌어 닫기 ── */

const panelEl = ref<HTMLElement | null>(null);
let dragY: number | null = null;
let dragDy = 0;

/** 끌 대상 — Dialog 의 바깥 면(시트 전체) */
function sheetRoot(): HTMLElement | null {
    return panelEl.value?.closest<HTMLElement>('.p-dialog') ?? null;
}

function dragStart(e: PointerEvent): void {
    if (desktop.value || e.button !== 0) return;
    if ((e.target as Element | null)?.closest('button, a')) return;
    dragY = e.clientY;
    dragDy = 0;
    (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
    const root = sheetRoot();
    if (root) root.style.transition = 'none';
}

function dragMove(e: PointerEvent): void {
    if (dragY === null) return;
    dragDy = Math.max(0, e.clientY - dragY);
    const root = sheetRoot();
    if (root) root.style.transform = `translateY(${dragDy}px)`;
}

function dragEnd(): void {
    if (dragY === null) return;
    dragY = null;
    const root = sheetRoot();
    if (!root) return;
    root.style.transition = 'transform 0.18s ease-out';
    if (dragDy > 96) {
        // 끝까지 내린 뒤 닫는다 — 모양은 닫힌 뒤(`after-hide`) 되돌린다
        root.style.transform = 'translateY(100%)';
        window.setTimeout(() => emit('close'), 160);
    } else {
        root.style.transform = '';
    }
}

function resetDrag(): void {
    const root = sheetRoot();
    if (root) {
        root.style.transform = '';
        root.style.transition = '';
    }
}
</script>

<style scoped>
/* 질문에서 내려오는 가는 주황 세로선 + 답마다 가지 — 투명 섞기라 다크에서도 그대로 */
.talk-answer + .talk-answer {
    margin-top: 0.625rem;
}
.talk-answer::before {
    content: '';
    position: absolute;
    left: 8px;
    top: -10px;
    bottom: -10px;
    border-left: 2px solid color-mix(in srgb, #d97706 28%, transparent);
}
.talk-answer:last-child::before {
    bottom: calc(100% - 19px);
}
.talk-answer::after {
    content: '';
    position: absolute;
    left: 8px;
    top: 17px;
    width: 10px;
    border-top: 2px solid color-mix(in srgb, #d97706 28%, transparent);
}
/* 한 줄 답 속 로보티콘·짤 — 댓글 본문보다 작게(시안 A′) */
.talk-body :deep(img.emoticon) {
    width: 48px;
    height: 48px;
}
.talk-body :deep(img.jjal) {
    max-width: min(100%, 120px);
    max-height: 120px;
}
</style>
