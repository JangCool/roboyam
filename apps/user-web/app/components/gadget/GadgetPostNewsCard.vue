<template>
    <!--
        모바일 뉴스형 카드 한 장(가젯 유형 `cardStyle` — 한 열에서만, 시안 B안 2026-12-10, `UtilGadgetNewsCard`). 글 목록·하이라이트(아추!)·갤러리(영상·짤)가 같은 카드를 쓴다.
        뉴스 게시판 카드(`BoardPostNews`)와 같은 짜임에서 「원문 보기」를 뺐다:
          [게시판 칩 · 말머리(색 글자)] …… 날짜(오른쪽 끝) → 굵은 제목(두 줄까지, 글 링크) + 오른쪽 위 작은 사진 → 본문 한 줄(말줄임) →
          구분선 → 링크 복사 …… 추천 수(표시만) · 댓글(아이콘 + 수, 누르면 카드 아래로 댓글 펼침 — 뉴스 게시판과 같다. 댓글 수를 모르는 칸(갤러리)은 단추 없음).
        사진은 오른쪽 위에 떠 있고(float) 본문 줄이 그것을 비켜 흐른다 — 제목이 두 줄이면 본문 줄은 사진 밑이라 폭 전체, 한 줄이면 사진 옆에서 말줄임.
        그래서 본문 줄은 새 서식 문맥을 만들지 않는 `overflow-clip` 으로 자른다(`truncate` 의 overflow hidden 은 사진 옆에 갇힌다).
        `flat` 이면 카드 면·테두리 없이 내용만(카드 한 장 모양 `ONE` — 감싼 상자가 카드다). 가젯 틀은 카드 없이(`GadgetFrame` `plain`) 이 카드에만 가젯 카드 면 색·테두리(`gadget-news-card`)를 쓴다(시안 B안). 카드 안에 링크·단추가 여럿이라 카드 전체를 링크로 감싸지 않는다 — 제목·사진이 글 링크다.
    -->
    <li :class="flat ? '' : 'gadget-news-card overflow-hidden'" :style="featured && !flat ? FEATURED_BORDER : undefined" :data-featured="featured ? '' : undefined" data-testid="home-post-news-card">
        <FoldedRow :reason="foldReason" kind="post" class="px-3 py-4 text-sm" hide-class="px-3 pb-2">
            <!-- 대표 글(`featured` — 아추! 첫 글): 카드 맨 위 폭 전체 낮은 사진(3:1 — 2:1 은 너무 커서 줄임, 사용자 2026-12-10. 아추 좁은 칸 큰 글과 같은 비율) -->
            <NuxtLink v-if="featured" :to="`/posts/${item.id}`" class="block" tabindex="-1" aria-hidden="true" data-testid="home-post-news-cover">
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
            </NuxtLink>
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
                    <NuxtLink v-if="!featured" :to="`/posts/${item.id}`" class="float-right ml-3 block w-14 overflow-hidden rounded-[5px]" tabindex="-1" aria-hidden="true">
                        <GadgetThumb :src="item.thumbnailUrl" :variant="thumbVariant" ratio="4 / 3" :letter="boardLetter" :letter-color="item.board.color" :emoji="item.board.emoji" class="w-full">
                            <span v-if="item.kind" class="pointer-events-none absolute left-0.5 top-0.5 inline-flex items-center rounded bg-surface-950/75 px-1 py-0.5 text-[0.5rem] font-bold leading-none text-surface-0">
                                {{ item.kind === 'GIF' ? t('home.badgeGif') : t('home.badgeVideo') }}
                            </span>
                        </GadgetThumb>
                    </NuxtLink>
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
                    <Button :label="t('board.newsCopyLink')" icon="pi pi-link" size="small" severity="secondary" text class="-ml-2.5 shrink-0" data-testid="home-post-news-copy" @click="copyLink" />
                    <span class="ml-auto inline-flex shrink-0 items-center gap-0.5 text-xs tabular-nums text-muted-color" :class="commentCount === null ? '' : 'mr-1'" data-testid="home-post-news-likes">
                        <i class="pi pi-thumbs-up text-[0.6875rem]" aria-hidden="true" /><span class="sr-only">{{ t('board.likesShort', { n: item.likeCount }) }}</span><span aria-hidden="true">{{ item.likeCount.toLocaleString() }}</span>
                    </span>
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
                        @click="open = !open"
                    />
                </div>
            </article>
            <BoardNewsComments v-if="open" :id="`gadget-news-comments-${uid}`" :post-id="item.id" :ai-post="item.ai" @count="count = $event" />
        </FoldedRow>
    </li>
</template>

<script setup lang="ts">
import type { NewsCardItem } from '~/components/gadget/GadgetPostNewsCard.types';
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
