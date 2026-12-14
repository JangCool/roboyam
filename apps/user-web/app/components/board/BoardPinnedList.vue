<template>
    <!-- 카드형·갤러리형 위의 고정 공지 — 한 줄씩(제목·날짜). 목록형은 표·줄 안에 고정 공지를 같이 그린다. 전체 공지(`global`)는 그 위에 「공지」 줄 -->
    <BoardGlobalNoticeList :rows="global" :date-display="dateDisplay" :irobit-talk="irobitTalk" />
    <ul v-if="rows.length" class="-mx-4 m-0 list-none p-0 md:mx-0">
        <li v-for="row in rows" :key="row.id" class="border-b border-surface" :class="row.id === activeId ? 'post-row-current' : 'bg-surface-100 dark:bg-surface-800/60'">
            <NuxtLink :to="UtilPost.link(row.id, linkQuery)" :aria-current="row.id === activeId ? 'page' : undefined" class="flex items-center gap-2 px-4 py-2.5 text-sm focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary md:px-3">
                <span class="min-w-0 flex-1 truncate"><PostRowTitle :row="row" :new-post-hours="newPostHours" /></span>
                <PostListDate :iso="row.createdAt" :mode="dateDisplay" class="shrink-0 text-xs text-muted-color" />
            </NuxtLink>
        </li>
    </ul>
</template>

<script setup lang="ts">
import type { LocationQueryRaw } from 'vue-router';
import type { BoardDateDisplay } from '~/composables/board/api/useBoardApi.types';
import type { GlobalNoticeRow, IrobitTalkPin, PostRow } from '~/composables/board/api/usePostApi.types';
import UtilPost from '~/utils/util-post';

interface Props {
    rows: PostRow[];
    /** 전체 공지 — 고정 공지보다 위 */
    global?: GlobalNoticeRow[];
    dateDisplay: BoardDateDisplay;
    newPostHours: number;
    /** 글 링크에 붙일 목록 문맥 쿼리(post-detail-board-list-contract) — 같은 게시판 고정 공지에만(전체 공지에는 붙이지 않는다) */
    linkQuery?: LocationQueryRaw | null;
    /** 지금 보는 글 — 강조 */
    activeId?: string | null;
    /** 한 줄 토크 고정 줄(irobit-talk-contract) — 전체 공지 줄 아래 */
    irobitTalk?: IrobitTalkPin | null;
}

const props = withDefaults(defineProps<Props>(), { global: () => [], linkQuery: null, activeId: null, irobitTalk: null });
</script>
