<template>
    <!--
        글 목록 가젯(`POST_LIST`)의 모바일 뉴스형 카드 묶음 하나(쪽 넘기기면 한 쪽, 아니면 목록 전체 — `UtilGadgetNewsCard`, 시안 B안 2026-12-10). 글마다 카드(`EACH`, 첫 글 크게 아님)는 `GadgetPostList` 가 직접 그린다.
          · 카드 한 장(`ONE`, 뉴스·공지 — 사용자 2026-12-10): [첫 글 카드 내용(`flat`) + 구분선] + 원래 목록 줄. 첫 글을 크게 보이지 않으면 원래 목록 줄만. 카드 상자는 `GadgetPostList` 가 태그 탭까지 감싸 그린다.
          · 글마다 카드(`EACH`) + 첫 글 크게: 첫 글 카드 → 아래 카드 상자 안 나머지 원래 목록 줄.
        첫 글 카드 제목은 설정 제목 줄 수가 1이면 한 줄 말줄임(뉴스 — 사용자 2026-12-10).
    -->
    <div :class="one ? '' : 'pt-1'">
        <div v-if="one">
            <ul v-if="lead && first" class="m-0 list-none p-0">
                <GadgetPostNewsCard :item="UtilGadgetNewsCard.fromPost(first)" :new-hours="cfg.newBadgeHours" :one-line="cfg.titleLines === 1" flat />
            </ul>
            <ul v-if="rest.length" class="m-0 list-none px-3.5 py-1" :class="lead && first ? 'border-t border-surface' : ''" data-testid="home-post-list">
                <GadgetPostRow v-for="(row, i) in rest" :key="row.id" :row="row" :cfg="cfg" :rank="ranked ? rankBase + skip + i + 1 : null" />
            </ul>
        </div>
        <template v-else>
            <ul v-if="first" class="m-0 list-none p-0">
                <GadgetPostNewsCard :item="UtilGadgetNewsCard.fromPost(first)" :new-hours="cfg.newBadgeHours" :one-line="cfg.titleLines === 1" />
            </ul>
            <ul v-if="rest.length" class="gadget-news-card m-0 mt-2.5 list-none px-3.5 py-1" data-testid="home-post-list">
                <GadgetPostRow v-for="(row, i) in rest" :key="row.id" :row="row" :cfg="cfg" :rank="ranked ? rankBase + skip + i + 1 : null" />
            </ul>
        </template>
    </div>
</template>

<script setup lang="ts">
import type { PostFeedRow } from '~/composables/board/api/usePostApi.types';
import type { PostListConfig } from '~/composables/gadget/api/useGadgetApi.types';
import UtilGadgetNewsCard from '~/utils/util-gadget-news-card';

interface Props {
    /** 이 묶음의 글(쪽 하나 또는 전체) */
    rows: PostFeedRow[];
    /** 글 목록 설정(정규화한 것) */
    cfg: PostListConfig;
    /** 카드 한 장(`ONE`)인가 — 아니면 첫 글 카드 + 아래 목록 상자(`EACH` + 첫 글 크게) */
    one: boolean;
    /** 첫 글을 카드로(첫 글을 크게 보이는 설정 `lead: THUMB`·`HERO`) */
    lead: boolean;
    /** 순위 번호를 보이는가 · 이 묶음 앞의 글 수(쪽 넘기기 — 순위 번호를 그만큼 민다) */
    ranked?: boolean;
    rankBase?: number;
}

const props = withDefaults(defineProps<Props>(), { ranked: false, rankBase: 0 });

/** 첫 글 카드 — 카드 한 장인데 첫 글을 크게 보이지 않으면 없음(전부 원래 목록 줄) */
const first = computed(() => (props.lead || !props.one ? (props.rows[0] ?? null) : null));
const skip = computed(() => (first.value ? 1 : 0));
const rest = computed(() => (first.value ? props.rows.slice(1) : props.rows));
</script>
