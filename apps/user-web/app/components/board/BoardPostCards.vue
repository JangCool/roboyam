<template>
    <!-- 카드형(CARD) — 썸네일 + 제목 + 작성자·날짜·추천·댓글. 모바일 1열 · 데스크톱 2열. 고정 공지는 위에 한 줄씩 -->
    <div>
        <BoardPinnedList :rows="pinned" :global="globalPinned" :irobit-talk="irobitTalk" :date-display="dateDisplay" :new-post-hours="newPostHours" :link-query="linkQuery" :active-id="activeId" />
        <ul class="m-0 mt-3 grid list-none grid-cols-1 gap-3 p-0 md:grid-cols-2">
            <template v-for="(row, i) in rows" :key="row.id">
            <!-- 개척자 강조 글(pioneer-history-contract 규칙 10) — 색만(옅은 호박색 바탕 + 왼쪽 호박색 띠) -->
            <li
                class="overflow-hidden rounded-lg border"
                :class="row.id === activeId ? 'post-row-current border-primary' : row.pioneerHighlight ? 'border-amber-300 bg-amber-50 shadow-[inset_3px_0_0_#f59e0b] dark:border-amber-500/40 dark:bg-amber-400/[0.08] dark:shadow-[inset_3px_0_0_#fbbf24]' : 'border-surface bg-surface-0 dark:bg-surface-900'"
                :data-pioneer-highlight="row.pioneerHighlight ? '' : undefined"
            >
                <p v-if="row.hiddenReason" class="flex items-center gap-1.5 px-4 py-6 text-sm text-muted-color">
                    <i class="pi pi-eye-slash text-xs" aria-hidden="true" />{{ t(row.hiddenReason === 'STAFF' ? 'board.hiddenPostStaff' : 'board.hiddenPost') }}
                </p>
                <FoldedRow v-else :reason="overrides.blockedOf(row.author.memberId, row.blocked)" kind="post" class="px-4 py-6 text-sm" hide-class="px-3 pb-2">
                    <!-- 칩·추천·날짜 자리는 칩 위치(`chipPosition`)를 따른다 — 「제목 위」면 윗줄이 카드 폭 전체(썸네일보다 위). 카드는 원래 조회 수를 보이지 않는다 -->
                    <NuxtLink :to="UtilPost.link(row.id, linkQuery)" :aria-current="row.id === activeId ? 'page' : undefined" class="block p-3 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary">
                        <PostRowFrame :row="row" :position="chipPosition" :views="false" row-class="gap-3" body-class="flex flex-col">
                            <template #start>
                                <div class="aspect-[4/3] w-28 shrink-0 overflow-hidden rounded-md bg-surface-100 dark:bg-surface-800">
                                    <img v-if="row.thumbnailUrl" :src="row.thumbnailUrl" alt="" class="size-full object-cover" loading="lazy" />
                                    <div v-else class="grid size-full place-items-center text-muted-color" aria-hidden="true"><i class="pi pi-file" /></div>
                                </div>
                            </template>
                            <template #default="{ chips, stats, dateInline }">
                                <p class="line-clamp-2 text-sm font-medium leading-snug"><PostRowTitle :row="row" :new-post-hours="newPostHours" :chips="chips" /></p>
                                <p class="mt-auto flex flex-wrap items-center gap-x-1.5 pt-1 text-xs text-muted-color">
                                    <PostAuthorLabel :author="row.author" avatar menu :blocked="row.blocked === 'USER'" />
                                    <template v-if="stats">
                                        <span aria-hidden="true">·</span>
                                        <PostListDate :iso="row.createdAt" :mode="dateDisplay" />
                                        <span aria-hidden="true">·</span>
                                        <span>{{ t('board.likesShort', { n: row.likeCount, like: likeLabel }) }}</span>
                                    </template>
                                    <!-- 「제목 위」 — 날짜만 닉네임(등급) 바로 뒤에(조회·추천은 윗줄 오른쪽 끝) -->
                                    <template v-if="dateInline">
                                        <span aria-hidden="true">·</span>
                                        <PostListDate :iso="row.createdAt" :mode="dateDisplay" />
                                    </template>
                                </p>
                            </template>
                        </PostRowFrame>
                    </NuxtLink>
                </FoldedRow>
            </li>
            <!-- 한 줄 광고는 카드 한 칸이 아니라 두 열을 가로지르는 한 줄 -->
            <li v-if="UtilAd.feedAdAt(feedAd, i)" class="overflow-hidden rounded-lg border border-surface bg-surface-0 md:col-span-2 dark:bg-surface-900"><AdFeedRow :ad="UtilAd.feedAdAt(feedAd, i)!" variant="card" /></li>
            </template>
        </ul>
    </div>
</template>

<script setup lang="ts">
import UtilAd from '~/utils/util-ad';
import UtilPost from '~/utils/util-post';
import type { BoardPostListProps } from '~/components/board/BoardPostList.types';

interface Props extends BoardPostListProps {}

const props = withDefaults(defineProps<Props>(), { feedAd: null, chipPosition: 'ABOVE', linkQuery: null, activeId: null, irobitTalk: null });

const { t } = useI18n();

/** 추천 이름(게시판 기본 설정 「추천 이름」 — 떡상 등) */

const likeLabel = usePostLikeLabel();
/** 차단한 회원·단어의 글은 접힌 칸 — 서버의 `blocked`(서버 후보)에 이 기기에서 방금 바꾼 것을 겹친다 */
const overrides = useBlockOverrides();
</script>
