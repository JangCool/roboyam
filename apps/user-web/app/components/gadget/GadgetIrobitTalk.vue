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
            이모지 단추는 비회원도 연다(이모지만 — 로보티콘 팩은 회원 것). 홈에서 바로 그 글의 댓글(`POST /api/posts/{postId}/comments`, 100자 — 서버가 다시 검사)로 달고,
            성공하면 답 수 +1 · 최근 답을 내 답으로 바꾼다(다음 가젯 응답이 정본). 실패는 서버 문구로 알린다.
          · 질문 제목·「답 N」을 누르면 글 상세로 가지 않고 홈 위에 시트(`IrobitTalkSheet` — 시안 talk-sheet v2 A′)가 뜬다. 열림은 주소 쿼리 `?talk={postId}`(뒤로 가기로 닫힘, 홈 스크롤 그대로).
            링크 주소(href)는 글 상세 그대로라 새 창·가운데 클릭은 지금처럼 글 상세 — 일반 클릭만 가로챈다. 시트 칩을 누르면 가젯 칩도 같이 바뀐다. 답하기 칸은 가젯과 시트가 같은 `IrobitTalkAnswerForm`.
          · 끌어서 넘기기(사용자 2026-12-15): 본문을 마우스·손가락으로 왼쪽에서 오른쪽으로 끌면 다음 주제, 반대로 끌면 이전 주제(끝에서 처음으로 돈다).
            답하기 칸·단추에서 시작한 끌기는 넘기지 않는다. 끈 뒤의 클릭(질문 링크)은 버린다. 세로 스크롤은 그대로(touch-action: pan-y).
            넘기기 표시(사용자 2026-12-16 시안 B, 작게): 「자유 · 답은 댓글로…」 줄 오른쪽 옅은 주황 알약 「‹ 1/3 ›」(높이 18px · 10px) — 누르면 이전·다음, 주제가 하나면 없다.
          · 한 열(모바일): 머리는 카드 밖, 본문은 글 카드와 같은 면(`gadget-news-card`) 한 장 — 일정 가젯과 같은 모양.
        색은 주황 `#d97706`(공지 파랑과 구분) — 글자는 다크 모드에서 amber-400(`UtilIrobitTalk.TEXT_CLASS`).
    -->
    <GadgetFrame :gadget="frameGadget" :empty="false" :plain="cards" class="irobit-talk" :style="robotDarkStyle">
        <template #head>
            <div role="tablist" :aria-label="t('irobitTalk.topics')" class="flex shrink-0 grow-[999] items-center justify-end gap-0.5" data-testid="home-irobit-talk-chips">
                <button
                    v-for="topic in topics"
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

        <div
            v-if="current"
            :id="panelId"
            ref="panelEl"
            role="tabpanel"
            :aria-labelledby="tabId(current.key)"
            class="touch-pan-y"
            :class="cards ? 'gadget-news-card mt-1 px-3.5 pb-3.5 pt-3' : 'pt-2.5'"
            data-testid="home-irobit-talk"
            @pointerdown="swipeStart"
            @pointerup="swipeEnd"
            @pointercancel="swipeCancel"
            @click.capture="swipeClick"
        >
            <div class="flex min-w-0 items-center gap-2">
                <p class="m-0 min-w-0 flex-1 truncate text-xs text-muted-color" data-testid="home-irobit-talk-board">{{ t('irobitTalk.boardLine', { board: boardName }) }}</p>
                <!-- 넘기기 「‹ 1/3 ›」(사용자 2026-12-16 시안 B, 작게) — 주제가 둘 이상일 때만. 칩과 같은 옅은 주황 알약, 누르는 영역은 보이지 않게 넓힌다.
                     세로 가운데(사용자 2026-12-16): 화살은 가운데에 그린 선 그림(글꼴 아이콘은 글자 줄 위치에 따라 떠 보임), 숫자는 글자 상자를 대문자 높이~기준선으로 잘라(text-box) 알약 가운데에 -->
                <div v-if="topics.length >= 2" class="irobit-talk-pager flex h-[18px] shrink-0 items-center rounded-full" data-testid="home-irobit-talk-pager">
                    <button
                        type="button"
                        class="irobit-talk-pager-btn relative grid h-full w-[17px] cursor-pointer place-items-center rounded-full text-amber-700 focus-visible:outline-2 focus-visible:outline-amber-600 dark:text-amber-400"
                        :aria-label="t('irobitTalk.prevTopic')"
                        data-testid="home-irobit-talk-prev"
                        @click="turn(-1)"
                    >
                        <svg viewBox="0 0 6 10" class="block h-2 w-[5px]" aria-hidden="true"><path d="M4.6 1.2 1.2 5l3.4 3.8" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" /></svg>
                    </button>
                    <span class="block px-px text-[10px] font-semibold leading-none tabular-nums [text-box:trim-both_cap_alphabetic] text-amber-800/60 dark:text-amber-300/60" :aria-label="t('irobitTalk.pagerPosition', { n: currentIndex + 1, total: topics.length })"
                        ><b class="font-bold text-amber-700 dark:text-amber-400">{{ currentIndex + 1 }}</b>/{{ topics.length }}</span
                    >
                    <button
                        type="button"
                        class="irobit-talk-pager-btn relative grid h-full w-[17px] cursor-pointer place-items-center rounded-full text-amber-700 focus-visible:outline-2 focus-visible:outline-amber-600 dark:text-amber-400"
                        :aria-label="t('irobitTalk.nextTopic')"
                        data-testid="home-irobit-talk-next"
                        @click="turn(1, true)"
                    >
                        <svg viewBox="0 0 6 10" class="block h-2 w-[5px]" aria-hidden="true"><path d="M1.4 1.2 4.8 5 1.4 8.8" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" /></svg>
                    </button>
                </div>
            </div>
            <a
                :href="postHref"
                class="mt-1 line-clamp-2 text-base font-bold leading-snug tracking-[-0.01em] text-color hover:underline focus-visible:outline-2 focus-visible:outline-primary"
                aria-haspopup="dialog"
                draggable="false"
                data-testid="home-irobit-talk-question"
                @click="openSheet"
            >
                {{ current.post.title }}
            </a>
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
                <a
                    :href="postHref"
                    class="shrink-0 font-bold tabular-nums hover:underline focus-visible:outline-2 focus-visible:outline-primary"
                    :class="UtilIrobitTalk.TEXT_CLASS"
                    aria-haspopup="dialog"
                    draggable="false"
                    data-testid="home-irobit-talk-count"
                    @click="openSheet"
                >
                    {{ t('irobitTalk.answers', { n: current.commentCount.toLocaleString() }) }}
                </a>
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
            <!-- 답하기 칸 — 시트와 같은 부품(이모지·로보티콘 고르기 · 비회원 칸 · 100자, `IrobitTalkAnswerForm`) -->
            <IrobitTalkAnswerForm class="mt-2.5" :post-id="current.post.id" :board-slug="current.board.slug" :stock="current.key === 'STOCK'" testid="home-irobit-talk" @sent="onSent" />
        </div>
        <div v-else :class="cards ? 'gadget-news-card mt-1 px-3.5 py-5' : 'py-5'" class="flex flex-col items-center justify-center gap-1 text-center" data-testid="home-irobit-talk-empty">
            <p class="m-0 text-sm font-bold text-color">{{ t('irobitTalk.empty') }}</p>
            <p class="m-0 text-xs text-muted-color">{{ t('irobitTalk.emptyHint') }}</p>
        </div>
        <!-- 홈 위 시트(`?talk={postId}`) — 처음 열 때 부품을 받는다. Dialog 는 body 로 옮겨 그린다 -->
        <LazyIrobitTalkSheet v-if="sheetShown" :visible="sheetTopic !== null" :topics="topics" :topic="sheetShown" @close="closeSheet" @pick="sheetPick" @sent="onSent" />
    </GadgetFrame>
</template>

<script setup lang="ts">
import UtilRichEmoticon from '#layers/rich-editor/utils/util-rich-emoticon';
import UtilRichJjal from '#layers/rich-editor/utils/util-rich-jjal';
import type { Gadget, IrobitTalkTopic, IrobitTalkTopicKey } from '~/composables/gadget/api/useGadgetApi.types';
import type { IrobitTalkAnswerSent } from '~/composables/irobittalk/useIrobitTalkAnswer.types';
import UtilAvatar from '~/utils/util-avatar';
import UtilEmoticonMessages from '~/utils/util-emoticon-messages';
import UtilGadget from '~/utils/util-gadget';
import UtilIrobitTalk from '~/utils/util-irobit-talk';

interface Props {
    gadget: Gadget;
}

const props = withDefaults(defineProps<Props>(), {});

const { t } = useI18n();
const { localizedName } = useLocalizedName();
const { user } = useAuth();
const route = useRoute();
const router = useRouter();

/** 한 열(모바일) — 본문을 글 카드와 같은 면 한 장에 */
const cards = useGadgetStacked();

const uid = useId();
const panelId = `${uid}-panel`;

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

/** 주제 목록 — 방금 단 답을 덮은 값(가젯 본문과 시트가 같이 본다) */
const topics = computed<IrobitTalkTopic[]>(() =>
    (talk.value?.topics ?? []).map((topic) => {
        const mine = localAnswers.value[topic.post.id];
        return mine ? { ...topic, commentCount: topic.commentCount + mine.added, latestComment: { nickname: mine.nickname, body: mine.body, createdAt: mine.createdAt } } : topic;
    }),
);

const current = computed<IrobitTalkTopic | null>(() => {
    const data = talk.value;
    if (!data) return null;
    const list = topics.value;
    return list.find((v) => v.key === picked.value) ?? list.find((v) => v.key === data.initialTopic) ?? list[0] ?? null;
});

const boardName = computed(() => (current.value ? localizedName(current.value.board.name, current.value.board.nameEn) : ''));
/** 질문 글 주소 — 링크의 href(새 창·가운데 클릭은 글 상세로). 일반 클릭은 시트를 연다 */
const postHref = computed(() => (current.value ? router.resolve(`/posts/${encodeURIComponent(current.value.post.id)}`).href : '/'));

function pick(key: IrobitTalkTopicKey): void {
    picked.value = key;
}

/** PC 는 마우스를 올려도 바뀐다 — 터치·펜은 누를 때만(올림 신호가 누름과 함께 와 두 번 바뀌지 않게) */
function onHover(e: PointerEvent, key: IrobitTalkTopicKey): void {
    if (e.pointerType === 'mouse') pick(key);
}

/** 화살표로 칩 옮기기(탭 목록 키보드 규칙) */
function step(delta: number): void {
    const list = topics.value;
    if (list.length === 0 || !current.value) return;
    const at = list.findIndex((v) => v.key === current.value!.key);
    const next = list[(at + delta + list.length) % list.length]!;
    pick(next.key);
    document.getElementById(tabId(next.key))?.focus();
}

/* ── 끌어서 넘기기 — 왼쪽 → 오른쪽 = 다음 주제, 오른쪽 → 왼쪽 = 이전 주제 ── */
const panelEl = ref<HTMLElement | null>(null);
/** 넘기는 거리(px) — 이보다 짧거나 세로로 더 움직였으면 넘기지 않는다 */
const SWIPE_MIN_PX = 40;
let swipeFrom: { x: number; y: number; id: number } | null = null;
/** 방금 끌어서 넘겼다 — 뒤따르는 클릭(질문 링크)을 버린다 */
let swiped = false;

function swipeStart(e: PointerEvent): void {
    swiped = false;
    if (e.button !== 0 || topics.value.length < 2) return;
    // 답하기 칸 · 단추 · 입력에서 시작한 끌기는 그 부품 몫
    if ((e.target as HTMLElement | null)?.closest('input, textarea, button, select, [contenteditable="true"], form')) return;
    swipeFrom = { x: e.clientX, y: e.clientY, id: e.pointerId };
    // 마우스로 끌 때 글자가 잡히지 않게
    if (e.pointerType === 'mouse') e.preventDefault();
}
function swipeEnd(e: PointerEvent): void {
    const from = swipeFrom;
    swipeFrom = null;
    if (!from || from.id !== e.pointerId) return;
    const dx = e.clientX - from.x;
    const dy = e.clientY - from.y;
    if (Math.abs(dx) < SWIPE_MIN_PX || Math.abs(dx) < Math.abs(dy) * 1.5) return;
    swiped = true;
    turn(dx > 0 ? 1 : -1);
}
/** 지금 주제의 차례(0부터) — 넘기기 「1/3」 */
const currentIndex = computed(() => Math.max(0, topics.value.findIndex((v) => v.key === current.value?.key)));
/**
 * 다음(+1) · 이전(-1) 주제로 — 끝에서 처음으로 돈다. 새 주제가 밀려 들어온다.
 * @param {number} delta - +1 다음, -1 이전.
 * @param {boolean} fromRight - 오른쪽에서 들어온다(「›」 단추). 끌기는 손가락을 따라 끈 쪽에서 들어온다.
 */
function turn(delta: number, fromRight = false): void {
    const list = topics.value;
    if (list.length < 2) return;
    pick(list[(currentIndex.value + delta + list.length) % list.length]!.key);
    if (!window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
        const x = fromRight ? 28 : delta * -28;
        panelEl.value?.animate([{ transform: `translateX(${x}px)`, opacity: 0.35 }, { transform: 'translateX(0)', opacity: 1 }], { duration: 220, easing: 'ease-out' });
    }
}
function swipeCancel(): void {
    swipeFrom = null;
}
function swipeClick(e: MouseEvent): void {
    if (!swiped) return;
    swiped = false;
    e.preventDefault();
    e.stopPropagation();
}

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

/**
 * 답을 달았다(가젯 칸·시트 칸 모두) — 회원 답이면 그 글의 답 수 +1 · 최근 답을 내 답으로.
 * 비회원 답은 공개 지연이 있어 덮지 않는다(지금까지와 같다)
 */
function onSent(sent: IrobitTalkAnswerSent): void {
    if (sent.guest) return;
    const prev = localAnswers.value[sent.postId];
    localAnswers.value = {
        ...localAnswers.value,
        [sent.postId]: { added: (prev?.added ?? 0) + 1, nickname: user.value?.nickname ?? '', body: sent.body.slice(0, 80), createdAt: sent.created.createdAt },
    };
}

/* ── 홈 위 시트 — 열림은 주소 쿼리 `?talk={postId}`(뒤로 가기로 닫힘). 가젯의 주제 중 그 글이 있을 때만 연다 ── */

/** 시트가 보이는 질문 — 쿼리의 글이 이 가젯 주제에 없으면 null(열지 않는다) */
const sheetTopic = computed<IrobitTalkTopic | null>(() => {
    const id = route.query.talk;
    return typeof id === 'string' && id ? (topics.value.find((v) => v.post.id === id) ?? null) : null;
});
/**
 * 시트에 그리는 질문 — 마지막으로 연 질문을 닫힌 뒤에도 잡아 둔다(닫히며 내려가는 동안 빈 시트가 되지 않게). 처음 열 때 시트 부품을 받는다(홈 첫 화면에 싣지 않는다)
 */
const sheetShown = ref<IrobitTalkTopic | null>(null);
watch(
    sheetTopic,
    (topic) => {
        if (topic) sheetShown.value = topic;
    },
    { immediate: true },
);
/** 이 가젯이 쿼리를 쌓아(push) 열었는가 — 그러면 닫기 = 뒤로 가기(쌓인 기록을 남기지 않는다) */
let sheetPushed = false;

/** 질문·「답 N」 클릭 — 일반 클릭만 시트로(새 창·새 탭·가운데 클릭은 링크 그대로 글 상세) */
function openSheet(e: MouseEvent): void {
    const topic = current.value;
    if (!topic || e.defaultPrevented || e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
    e.preventDefault();
    sheetPushed = true;
    void router.push({ query: { ...route.query, talk: topic.post.id } });
}

function closeSheet(): void {
    if (!sheetTopic.value) return;
    if (sheetPushed) {
        sheetPushed = false;
        router.back();
        return;
    }
    const query = { ...route.query };
    delete query.talk;
    void router.replace({ query });
}

/** 시트 안 칩 — 가젯 칩도 같이 바꾸고 쿼리는 갈아 끼운다(기록을 더 쌓지 않는다) */
function sheetPick(key: IrobitTalkTopicKey): void {
    const topic = topics.value.find((v) => v.key === key);
    if (!topic) return;
    pick(key);
    void router.replace({ query: { ...route.query, talk: topic.post.id } });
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
html[data-color-scheme='dark'] .irobit-talk-chip--soft {
    background: color-mix(in srgb, #d97706 22%, transparent);
}
/* 칩의 누르는 영역 — 보이지 않게 위아래로 넓힌다(18px → 44px), 옆 칩과 겹치지 않게 좌우는 간격의 절반만 */
.irobit-talk-chip::before {
    content: '';
    position: absolute;
    inset: -13px -1px;
}
/* 넘기기 알약 — 칩과 같은 옅은 주황, 단추는 올리면 조금 진하게. 누르는 영역은 위아래로 넓힌다(18px → 40px) */
.irobit-talk-pager {
    background: color-mix(in srgb, #d97706 9%, transparent);
}
html[data-color-scheme='dark'] .irobit-talk-pager {
    background: color-mix(in srgb, #d97706 18%, transparent);
}
.irobit-talk-pager-btn::before {
    content: '';
    position: absolute;
    inset: -11px -3px;
}
.irobit-talk-pager-btn:hover {
    background: color-mix(in srgb, #d97706 16%, transparent);
}
</style>

<style>
/* 다크 모드: 머리 아이콘 로봇을 어두운 바탕용 그림으로(틀이 그리는 그림이라 주소 대신 content 로 바꾼다 — 주소는 `robotDarkStyle`, scoped 의 :global 은 뒤 선택자를 버려 따로 둔다) */
html[data-color-scheme='dark'] .irobit-talk .gadget-icon img[src*='irobit-logo-ko-light'] {
    content: var(--irobit-robot-dark);
}
</style>
