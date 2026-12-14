<template>
    <!--
        뉴스형(NEWS) 게시판 목록 — news-board-contract. 글마다 카드 한 장:
          [칩(말머리·상태·19) · 출처 · 날짜] → 굵은 제목(글 상세 링크) → 한 줄 요약(서버 `news.summary` — 본문 첫 문장, 말줄임) →
          구분선 → [원문 보기(주 색상 — 새 창, 글의 출처 주소) · 링크 복사(이 글 주소 — 게시판 설정 `newsCopyLink` 를 켰을 때만, 기본 끔)] …… 태그 · 댓글(아이콘 + 수, 누르면 카드 아래로 댓글 펼침).
        원문 주소가 없는 글(회원 글 등)은 「원문 보기」 대신 같은 자리에 「글 보기」(글 상세). 모바일·데스크톱 모두 1열(제목·요약을 길게 읽게) — 좁으면 태그를 숨기고 댓글 단추는 남긴다.
        카드 안에 링크가 여럿이라 카드 전체를 링크로 감싸지 않는다(`<a>` 중첩 금지) — 제목이 글 링크다. 댓글 수는 댓글 단추가 보여 주므로 제목 옆에는 두지 않는다.
        고정 공지는 위에 한 줄씩(다른 모양과 같다).
    -->
    <div>
        <BoardPinnedList :rows="pinned" :global="globalPinned" :irobit-talk="irobitTalk" :date-display="dateDisplay" :new-post-hours="newPostHours" :link-query="linkQuery" :active-id="activeId" />
        <ul class="m-0 mt-3 flex list-none flex-col gap-2.5 p-0" data-testid="board-news-list">
            <template v-for="(row, i) in rows" :key="row.id">
                <li class="overflow-hidden rounded-lg border" :class="row.id === activeId ? 'post-row-current border-primary' : 'border-surface bg-surface-0 dark:bg-surface-900'">
                    <p v-if="row.hiddenReason" class="m-0 flex items-center gap-1.5 px-4 py-5 text-sm text-muted-color">
                        <i class="pi pi-eye-slash text-xs" aria-hidden="true" />{{ t(row.hiddenReason === 'STAFF' ? 'board.hiddenPostStaff' : 'board.hiddenPost') }}
                    </p>
                    <FoldedRow v-else :reason="overrides.blockedOf(row.author.memberId, row.blocked)" kind="post" class="px-4 py-5 text-sm" hide-class="px-3 pb-2">
                        <article class="flex min-w-0 flex-col px-4 py-3.5" data-testid="board-news-card">
                            <div class="flex min-w-0 items-center gap-1.5 text-xs text-muted-color">
                                <PostRowChips :row="row" />
                                <span v-if="sourceLabel(row)" class="inline-flex min-w-0 max-w-[50%] items-center rounded border border-surface px-1.5 py-[3px] text-[0.6875rem] font-semibold leading-none" data-testid="board-news-source">
                                    <span class="chip-label truncate">{{ sourceLabel(row) }}</span>
                                </span>
                                <PostListDate :iso="row.createdAt" :mode="dateDisplay" class="shrink-0 tabular-nums" />
                            </div>
                            <NuxtLink
                                :to="UtilPost.link(row.id, linkQuery)"
                                :aria-current="row.id === activeId ? 'page' : undefined"
                                class="mt-1.5 block min-w-0 text-base font-bold leading-snug tracking-tight hover:underline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary md:text-[1.0625rem]"
                                data-testid="board-news-title"
                            >
                                <PostRowTitle :row="row" :new-post-hours="newPostHours" :chips="false" :comment-count="false" />
                            </NuxtLink>
                            <p v-if="row.news?.summary" class="m-0 mt-1 truncate text-sm leading-snug text-muted-color" :title="row.news.summary" data-testid="board-news-summary">{{ row.news.summary }}</p>
                            <div class="mt-2.5 flex min-w-0 items-center gap-1.5 border-t border-surface pt-2.5">
                                <Button
                                    v-if="row.news?.sourceUrl"
                                    as="a"
                                    :href="row.news.sourceUrl"
                                    target="_blank"
                                    rel="nofollow noopener noreferrer"
                                    :label="t('board.newsOriginal')"
                                    icon="pi pi-external-link"
                                    size="small"
                                    class="shrink-0"
                                    data-testid="board-news-original"
                                />
                                <Button v-else as="router-link" :to="UtilPost.link(row.id, linkQuery)" :label="t('board.newsRead')" icon="pi pi-file" size="small" class="shrink-0" data-testid="board-news-read" />
                                <Button v-if="showCopy" :label="t('board.newsCopyLink')" icon="pi pi-link" size="small" severity="secondary" text class="shrink-0" data-testid="board-news-copy" @click="copyLink(row.id)" />
                                <span v-if="row.news?.tags.length" class="ml-auto hidden min-w-0 items-center justify-end gap-1 overflow-hidden sm:flex" data-testid="board-news-tags">
                                    <span v-for="tag in row.news.tags" :key="tag" class="shrink-0 truncate rounded border border-surface px-1.5 py-[3px] text-[0.6875rem] font-semibold leading-none text-muted-color">
                                        <span class="opacity-60" aria-hidden="true">#</span>{{ tag }}
                                    </span>
                                </span>
                                <Button
                                    type="button"
                                    icon="pi pi-comment"
                                    :label="String(counts[row.id] ?? row.commentCount)"
                                    size="small"
                                    :severity="open.has(row.id) ? undefined : 'secondary'"
                                    text
                                    class="shrink-0 tabular-nums"
                                    :class="row.news?.tags.length ? 'ml-auto sm:ml-0' : 'ml-auto'"
                                    :aria-label="t('board.newsComments', { n: row.commentCount })"
                                    :aria-expanded="open.has(row.id)"
                                    :aria-controls="`news-comments-${row.id}`"
                                    data-testid="board-news-comment-toggle"
                                    @click="toggle(row.id)"
                                />
                            </div>
                        </article>
                        <BoardNewsComments
                            v-if="open.has(row.id)"
                            :id="`news-comments-${row.id}`"
                            :post-id="row.id"
                            :board="commentBoard"
                            :ai-post="row.author.ai ?? null"
                            @count="counts[row.id] = $event"
                        />
                    </FoldedRow>
                </li>
                <li v-if="UtilAd.feedAdAt(feedAd, i)" class="overflow-hidden rounded-lg border border-surface bg-surface-0 dark:bg-surface-900"><AdFeedRow :ad="UtilAd.feedAdAt(feedAd, i)!" variant="card" /></li>
            </template>
        </ul>
    </div>
</template>

<script setup lang="ts">
import type { BoardDetail, BoardView } from '~/composables/board/api/useBoardApi.types';
import type { PostRow } from '~/composables/board/api/usePostApi.types';
import UtilAd from '~/utils/util-ad';
import UtilPost from '~/utils/util-post';
import type { BoardPostListProps } from '~/components/board/BoardPostList.types';

interface Props extends BoardPostListProps {
    /** 이 게시판(useBoardListView 의 listExtra) — 게시판 정보(BoardDetail)가 오면 댓글 펼침에서 바로 새 댓글을 쓴다 */
    board?: BoardView | BoardDetail | null;
}

const props = withDefaults(defineProps<Props>(), { feedAd: null, chipPosition: 'ABOVE', linkQuery: null, activeId: null, board: null, irobitTalk: null });

const { t } = useI18n();
const toast = useAppToast();
const { copy } = useCopyText();
/** 차단한 회원·단어의 글은 접힌 칸 — 서버의 `blocked`(서버 후보)에 이 기기에서 방금 바꾼 것을 겹친다 */
const overrides = useBlockOverrides();

/** 댓글을 펼친 글(여러 개를 동시에 펼칠 수 있다 — 쪽을 옮기면 부품이 새로 그려져 닫힌다) */
const open = reactive(new Set<string>());

/** 댓글을 펼치고 불러온 뒤·새 댓글 뒤의 댓글 수(서버 값) — 목록을 다시 읽지 않고 단추 수를 맞춘다 */
const counts = reactive<Record<string, number>>({});
/** 새 댓글 입력에 쓰는 게시판 정보 — 판정(`viewer`)이 있는 게시판 정보일 때만 */
const commentBoard = computed<BoardDetail | null>(() => (props.board && 'commentMin' in props.board ? (props.board as BoardDetail) : null));
/** 「링크 복사」 단추 — 게시판 설정(`newsCopyLink`, V323, 기본 끔)을 켰을 때만 */
const showCopy = computed(() => commentBoard.value?.newsCopyLink === true);

function toggle(id: string): void {
    if (open.has(id)) open.delete(id);
    else open.add(id);
}

/** 출처 칩 — 출처 이름, 없으면 원문 주소의 도메인(www. 뗌), 둘 다 없으면 없음 */
function sourceLabel(row: PostRow): string | null {
    const name = row.news?.sourceName;
    if (name) return name;
    const url = row.news?.sourceUrl;
    if (!url) return null;
    try {
        return new URL(url).hostname.replace(/^www\./, '');
    } catch {
        return null;
    }
}

/** 이 글 주소 복사(원문 주소가 아니라 사이트 글 — 공유용) */
async function copyLink(id: string): Promise<void> {
    if (await copy(`${window.location.origin}/posts/${id}`)) toast.success(t('post.linkCopied'));
    else toast.error(t('post.linkCopyFailed'));
}
</script>
