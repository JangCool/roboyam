<template>
    <!--
        모바일 뉴스형 카드 한 장(가젯 유형 `cardStyle` — 한 열에서만, 시안 B안 2026-12-10, `UtilGadgetNewsCard`). 글 목록·하이라이트(아추!)·갤러리(영상·짤)가 같은 카드를 쓴다.
        뉴스 게시판 카드(`BoardPostNews`)와 같은 짜임에서 「원문 보기」를 뺐다:
          [게시판 칩 · 말머리(색 글자)] …… 날짜(오른쪽 끝) → 굵은 제목(두 줄까지, 글 링크) + 오른쪽 위 작은 사진 → 본문 한 줄(말줄임) →
          구분선 → 내용 보기(글 본문 전체 화면) · 링크 복사 …… 추천(누르면 바로 추천·다시 누르면 되돌림) · 댓글(아이콘 + 수, 누르면 카드 아래로 댓글 펼침 + 새 댓글 칸 — 뉴스 게시판과 같다. 댓글 수를 모르는 칸(갤러리)은 단추 없음).
        사진을 누르면 사진 전체 화면(사진 없는 글자 칸은 글로), 제목을 누르면 글 상세로 간다(사용자 2026-12-11).
        사진은 오른쪽 위에 떠 있고(float) 본문 줄이 그것을 비켜 흐른다 — 제목이 두 줄이면 본문 줄은 사진 밑이라 폭 전체, 한 줄이면 사진 옆에서 말줄임.
        그래서 본문 줄은 새 서식 문맥을 만들지 않는 `overflow-clip` 으로 자른다(`truncate` 의 overflow hidden 은 사진 옆에 갇힌다).
        `flat` 이면 카드 면·테두리 없이 내용만(카드 한 장 모양 `ONE` — 감싼 상자가 카드다). 가젯 틀은 카드 없이(`GadgetFrame` `plain`) 이 카드에만 가젯 카드 면 색·테두리(`gadget-news-card`)를 쓴다(시안 B안). 카드 안에 링크·단추가 여럿이라 카드 전체를 링크로 감싸지 않는다 — 제목이 글 링크다.
    -->
    <li :class="flat ? '' : 'gadget-news-card overflow-hidden'" :style="featured && !flat ? FEATURED_BORDER : undefined" :data-featured="featured ? '' : undefined" data-testid="home-post-news-card">
        <FoldedRow :reason="foldReason" kind="post" class="px-3 py-4 text-sm" hide-class="px-3 pb-2">
            <!-- 대표 글(`featured` — 아추! 첫 글): 카드 맨 위 폭 전체 낮은 사진(3:1 — 2:1 은 너무 커서 줄임, 사용자 2026-12-10. 아추 좁은 칸 큰 글과 같은 비율) -->
            <!-- 사진이 있으면 누르면 전체 화면(사용자 2026-12-11 「섬네일 누르면 전체화면」), 없으면(글자 칸) 글로 -->
            <component
                :is="item.thumbnailUrl ? 'button' : NuxtLinkComp"
                v-if="featured"
                v-bind="item.thumbnailUrl ? { type: 'button', 'aria-label': t('home.imageViewerOpen') } : { to: `/posts/${item.id}`, tabindex: -1, 'aria-hidden': 'true' }"
                class="block w-full cursor-pointer p-0 text-left"
                data-testid="home-post-news-cover"
                @click="openImage"
            >
                <GadgetThumb :src="item.thumbnailUrl" :variant="thumbVariant" ratio="3 / 1" :letter="boardLetter" :letter-color="item.board.color" :emoji="item.board.emoji" class="w-full">
                    <!-- 사진 왼쪽 위 — 대표 글 배지(「오늘의 픽」, 사용자 2026-12-11 「섬네일 좌측 상단에」) 다음에 GIF·영상 표시 -->
                    <span class="pointer-events-none absolute left-2 top-2 flex items-center gap-1">
                        <span class="inline-flex items-center gap-1 rounded bg-primary px-1.5 py-[3px] text-[0.6875rem] font-bold leading-none text-primary-contrast shadow-sm" data-testid="home-post-news-featured">
                            <i class="pi pi-star-fill text-[0.5625rem]" aria-hidden="true" /><span class="chip-label">{{ t('home.featuredPick') }}</span>
                        </span>
                        <span v-if="item.kind" class="inline-flex items-center rounded bg-surface-950/75 px-1.5 py-[3px] text-[0.625rem] font-bold leading-none text-surface-0">
                            {{ item.kind === 'GIF' ? t('home.badgeGif') : t('home.badgeVideo') }}
                        </span>
                    </span>
                </GadgetThumb>
            </component>
            <article class="px-3.5 pt-3">
                <div class="flex min-w-0 items-center gap-1.5 text-xs text-muted-color">
                    <span class="inline-flex min-w-0 max-w-[55%] items-center rounded border border-surface px-1.5 py-[3px] text-[0.6875rem] font-semibold leading-none text-color" data-testid="home-post-news-board">
                        <span class="chip-label truncate">{{ boardName }}</span>
                    </span>
                    <PostPrefixTag v-if="item.prefix" :prefix="item.prefix" mode="TEXT" class="min-w-0 truncate font-bold!" />
                    <!-- 대표 글 배지는 사진 위(화면 읽기 프로그램은 사진 링크를 건너뛰므로 여기서 읽힌다) -->
                    <span v-if="featured" class="sr-only">{{ t('home.featuredPick') }}</span>
                    <PostListDate :iso="item.createdAt" :mode="display.dateDisplay" class="ml-auto shrink-0 pl-2 tabular-nums" />
                </div>
                <div class="mt-1.5 flow-root">
                    <component
                        :is="item.thumbnailUrl ? 'button' : NuxtLinkComp"
                        v-if="!featured"
                        v-bind="item.thumbnailUrl ? { type: 'button', 'aria-label': t('home.imageViewerOpen') } : { to: `/posts/${item.id}`, tabindex: -1, 'aria-hidden': 'true' }"
                        class="float-right ml-3 block w-14 cursor-pointer overflow-hidden rounded-[5px] p-0"
                        data-testid="home-post-news-thumb"
                        @click="openImage"
                    >
                        <GadgetThumb :src="item.thumbnailUrl" :variant="thumbVariant" ratio="4 / 3" :letter="boardLetter" :letter-color="item.board.color" :emoji="item.board.emoji" class="w-full">
                            <span v-if="item.kind" class="pointer-events-none absolute left-0.5 top-0.5 inline-flex items-center rounded bg-surface-950/75 px-1 py-0.5 text-[0.5rem] font-bold leading-none text-surface-0">
                                {{ item.kind === 'GIF' ? t('home.badgeGif') : t('home.badgeVideo') }}
                            </span>
                        </GadgetThumb>
                    </component>
                    <NuxtLink
                        :to="`/posts/${item.id}`"
                        class="font-bold leading-[1.4] tracking-tight hover:underline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
                        :class="[featured ? 'text-[1.0625rem]' : 'text-base', oneLine ? 'block truncate' : 'line-clamp-2 break-words']"
                        data-testid="home-post-news-title"
                    >
                        <span>{{ item.title }}</span>
                        <span v-if="isNew" class="ml-1 inline-flex items-center justify-center rounded bg-primary px-1.5 py-1 align-[2px] text-[0.625rem] font-bold leading-none text-primary-contrast" data-testid="home-post-new">
                            <span class="chip-label" aria-hidden="true">{{ t('home.newMark') }}</span><span class="sr-only">{{ t('home.newLabel') }}</span>
                        </span>
                    </NuxtLink>
                    <p v-if="line" class="m-0 mt-1 overflow-clip text-ellipsis whitespace-nowrap text-[0.8125rem] leading-[1.4] text-muted-color" data-testid="home-post-news-excerpt">{{ line }}</p>
                </div>
                <div class="mt-2.5 flex min-w-0 items-center gap-1 border-t border-surface py-1">
                    <!-- 내용 보기(글 본문 전체 화면) · 링크 복사 …… 추천(누르면 바로 추천, 다시 누르면 되돌림 — 수가 바로 바뀐다) · 댓글 -->
                    <Button :label="t('home.newsViewContent')" icon="pi pi-file" size="small" severity="secondary" text class="-ml-2.5 shrink-0" aria-haspopup="dialog" data-testid="home-post-news-view" @click="viewOpen = true" />
                    <Button :label="t('board.newsCopyLink')" icon="pi pi-link" size="small" severity="secondary" text class="shrink-0" data-testid="home-post-news-copy" @click="copyLink" />
                    <Button
                        type="button"
                        :icon="liked ? 'pi pi-thumbs-up-fill' : 'pi pi-thumbs-up'"
                        :label="likeCount.toLocaleString()"
                        size="small"
                        :severity="liked ? undefined : 'secondary'"
                        text
                        class="ml-auto shrink-0 tabular-nums"
                        :class="commentCount === null ? '-mr-2.5' : ''"
                        :aria-label="t('board.likesShort', { n: likeCount })"
                        :aria-pressed="liked"
                        data-testid="home-post-news-likes"
                        @click="toggleLike"
                    />
                    <Button
                        v-if="commentCount !== null"
                        type="button"
                        icon="pi pi-comment"
                        :label="String(commentCount)"
                        size="small"
                        :severity="open || commentCount > 0 ? undefined : 'secondary'"
                        text
                        class="-mr-2.5 shrink-0 tabular-nums"
                        :aria-label="t('board.newsComments', { n: commentCount })"
                        :aria-expanded="open"
                        :aria-controls="`gadget-news-comments-${uid}`"
                        data-testid="home-post-news-comments"
                        @click="toggleComments"
                    />
                </div>
            </article>
            <BoardNewsComments v-if="open" :id="`gadget-news-comments-${uid}`" :post-id="item.id" :board="board" :ai-post="item.ai" autofocus-new @count="count = $event" />
            <GadgetImageViewer :src="imageOpen ? item.thumbnailUrl : null" :alt="item.title" @close="imageOpen = false" />
            <GadgetPostQuickView v-if="viewMounted" v-model:visible="viewOpen" :post-id="item.id" :title="item.title" />
        </FoldedRow>
    </li>
</template>

<script setup lang="ts">
import type { BoardDetail } from '~/composables/board/api/useBoardApi.types';
import type { NewsCardItem } from '~/components/gadget/GadgetPostNewsCard.types';
import { NuxtLink } from '#components';
import { ApiError } from '~/composables/common/useApiClient';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilBoard from '~/utils/util-board';
import UtilPost from '~/utils/util-post';

interface Props {
    /** 카드 값(`UtilGadgetNewsCard.fromPost`·`fromHighlight`·`fromGallery`) */
    item: NewsCardItem;
    /** 새 글 표시 시간(글 목록 설정 `newBadgeHours`) — 0 이면 표시 없음 */
    newHours?: number;
    /** 카드 면·테두리 없이 내용만(감싼 상자가 카드 — 카드 한 장 모양 `ONE`) */
    flat?: boolean;
    /**
     * 대표 글(아추! 첫 글 — 나머지와 구분, 사용자 2026-12-10): 카드 맨 위 폭 전체 낮은 사진(3:1, 오른쪽 작은 사진 대신) ·
     * 게시판·말머리 오른쪽 「★ 오늘의 픽」 배지(주 색상) · 제목 한 단계 크게 · 테두리 주 색상
     */
    featured?: boolean;
    /** 제목 한 줄(넘치면 …) — 글 목록 설정 제목 줄 수 1(뉴스, 사용자 2026-12-10). 아니면 두 줄까지 */
    oneLine?: boolean;
}

const props = withDefaults(defineProps<Props>(), { newHours: 0, flat: false, featured: false, oneLine: false });
/** 대표 글 카드 테두리 — 주 색상을 카드 테두리에 섞는다 */
const FEATURED_BORDER = { borderColor: 'color-mix(in srgb, var(--p-primary-color) 55%, var(--gadget-card-border))' };

const { t } = useI18n();
const uid = useId();
const { now } = useGadgetShared();
const { display } = useBoardDisplay();
const { localizedName } = useLocalizedName();
const overrides = useBlockOverrides();
const toast = useAppToast();
const { copy } = useCopyText();
const { user } = useAuth();
const { prompt } = useLoginPrompt();
const postApi = usePostApi();
const boardApi = useBoardApi();
/** 사진 칸을 링크로 그릴 때의 컴포넌트(사진이 없으면 글로 간다) */
const NuxtLinkComp = NuxtLink;

/** 사진 전체 화면 — 사진이 있을 때만(없으면 칸이 링크라 글로 간다) */
const imageOpen = ref(false);
function openImage(e: MouseEvent): void {
    if (!props.item.thumbnailUrl) return;
    e.preventDefault();
    imageOpen.value = true;
}

/** 내용 보기(글 본문 전체 화면) — 처음 열 때 붙인다 */
const viewOpen = ref(false);
const viewMounted = ref(false);
watch(viewOpen, (v) => {
    if (v) viewMounted.value = true;
});

/**
 * 추천 토글(사용자 2026-12-11 「누르면 바로 추천, 다시 누르면 해제, 바로 카운트」) — 수·모양을 먼저 바꾸고 서버 값으로 맞춘다(실패하면 되돌린다).
 * 가젯 값에는 「내가 추천했나」가 없어(여럿이 같이 쓰는 캐시) 처음엔 추천 전으로 보이고, 이미 추천한 글을 누르면(`409 ALREADY_LIKED`) 되돌리기로 이어 간다.
 * 비회원은 로그인 안내, 내 글은 서버 안내(`CANNOT_LIKE_OWN`)를 알림으로.
 */
const liked = ref(false);
const likeCount = ref(props.item.likeCount);
watch(
    () => props.item.likeCount,
    (n) => {
        likeCount.value = n;
    },
);
const liking = ref(false);
async function toggleLike(): Promise<void> {
    if (liking.value) return;
    if (!user.value) {
        prompt('like');
        return;
    }
    const was = { liked: liked.value, count: likeCount.value };
    liked.value = !was.liked;
    likeCount.value = Math.max(0, was.count + (was.liked ? -1 : 1));
    liking.value = true;
    try {
        let result;
        if (was.liked) {
            result = await postApi.unlike(props.item.id);
        } else {
            try {
                result = await postApi.like(props.item.id);
            } catch (e) {
                if (!(e instanceof ApiError && e.code === 'ALREADY_LIKED')) throw e;
                result = await postApi.unlike(props.item.id);
            }
        }
        liked.value = result.liked;
        likeCount.value = result.likeCount;
    } catch (e) {
        liked.value = was.liked;
        likeCount.value = was.count;
        if (e instanceof ApiError && e.code === 'UNAUTHENTICATED') prompt('like');
        else toast.error(UtilBoardMessages.of(t, e));
    } finally {
        liking.value = false;
    }
}

/**
 * 댓글 펼치기 — 펼칠 때 게시판 정보(`GET /api/boards/{slug}` — 댓글 쓰기 판정 `viewer`)를 받아 새 댓글 칸을 연다(사용자 2026-12-11 「누르면 댓글 편집창」).
 * 게시판을 못 받으면 읽기만(예전과 같다)
 */
const board = ref<BoardDetail | null>(null);
async function toggleComments(): Promise<void> {
    open.value = !open.value;
    const slug = props.item.board.slug;
    if (!open.value || board.value || !slug) return;
    try {
        board.value = await boardApi.board(slug);
    } catch {
        board.value = null;
    }
}

/** 말머리는 늘 색 글자(뉴스 게시판 카드와 같다) */
providePrefixStyle(() => 'TEXT');

const boardName = computed(() => localizedName(props.item.board.name, props.item.board.nameEn));
/** 사진 없는 글의 칸 글자 — 게시판 이름 첫 글자(목록형 최신글과 같다) */
const boardLetter = computed(() => (Array.from(boardName.value.trim())[0] ?? '?').toUpperCase());
const thumbVariant = computed<'news' | 'default'>(() => (UtilBoard.isNews(props.item.board.slug) ? 'news' : 'default'));
const isNew = computed(() => props.newHours > 0 && UtilPost.isNew(props.item.createdAt, props.newHours, now.value));

/**
 * 본문 한 줄 — 서버의 본문 앞부분(`excerpt`)·하이라이트 요약. 목업: 서버가 아직 모든 줄에 싣지 않아 없으면 자리 문장을 보인다(화면 확정 뒤 서버 연결 때 지운다)
 */
const line = computed(() => props.item.excerpt ?? '본문 첫 문장이 이 자리에 한 줄로 보여요 — 서버 연결 전 목업 문장이에요.');

/** 댓글을 펼쳤는가 · 펼친 뒤 서버의 댓글 수(새 댓글을 쓰면 바뀐다) — 모르는 칸은 null */
const open = ref(false);
const count = ref<number | null>(null);
const commentCount = computed(() => (props.item.commentCount === null ? null : (count.value ?? props.item.commentCount)));

/** 이 글 주소 복사(공유용 — 뉴스 게시판 카드와 같다) */
async function copyLink(): Promise<void> {
    if (await copy(`${window.location.origin}/posts/${props.item.id}`)) toast.success(t('post.linkCopied'));
    else toast.error(t('post.linkCopyFailed'));
}

/** 접는 까닭 — 서버의 `blocked` 에 이 기기에서 방금 바꾼 차단을 겹친다 */
const foldReason = computed(() => overrides.blockedOf(props.item.authorId, props.item.blocked));
</script>
