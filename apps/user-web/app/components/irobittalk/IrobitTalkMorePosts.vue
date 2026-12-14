<template>
    <!--
        한 줄 토크 질문 글 아래 「이 이야기 더 하는 곳」(irobit-talk-contract 「게시판 글·목록」, 시안 final-flow-irobit-asks.png ④) — 머리 「이 이야기 더 하는 곳 · {게시판}」 + 오른쪽 「게시판 가기 ›」(주황),
        같은 게시판 최근 글 3줄(제목 한 줄 말줄임 · 댓글 수). 줄이 없으면 그리지 않는다(받지 못했을 때도).
    -->
    <section v-if="rows.length" class="content-card" :aria-labelledby="headingId" data-testid="irobit-talk-more">
        <div class="flex items-center gap-2 border-b border-surface pt-3.5 pb-3">
            <h2 :id="headingId" class="m-0 min-w-0 truncate text-base font-semibold">
                {{ t('irobitTalk.moreTitle') }} <span class="ml-1 text-xs font-normal text-muted-color">{{ boardName }}</span>
            </h2>
            <NuxtLink :to="boardTo" class="ml-auto shrink-0 rounded text-[0.8125rem] font-semibold hover:underline focus-visible:outline-2 focus-visible:outline-primary" :class="UtilIrobitTalk.TEXT_CLASS">
                {{ t('irobitTalk.moreGo') }} ›
            </NuxtLink>
        </div>
        <ul class="m-0 list-none p-0">
            <li v-for="row in rows" :key="row.id" class="border-b border-surface last:border-b-0">
                <NuxtLink :to="`/posts/${encodeURIComponent(row.id)}`" class="flex items-center gap-2 py-2.5 text-sm hover:underline focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary">
                    <span class="min-w-0 flex-1 truncate">{{ row.title }}</span>
                    <span v-if="row.commentCount > 0" class="shrink-0 text-xs font-semibold tabular-nums text-primary">{{ row.commentCount.toLocaleString() }}</span>
                </NuxtLink>
            </li>
        </ul>
    </section>
</template>

<script setup lang="ts">
import type { PostRow } from '~/composables/board/api/usePostApi.types';
import UtilIrobitTalk from '~/utils/util-irobit-talk';

interface Props {
    /** 같은 게시판 최근 글(최대 3) */
    rows: PostRow[];
    /** 게시판 이름(언어에 맞춘 이름) */
    boardName: string;
    /** 게시판 목록 주소 */
    boardTo: string;
}

withDefaults(defineProps<Props>(), {});

const { t } = useI18n();
const headingId = useId();
</script>
