<template>
    <!--
        「{고른 항목} 이야기」 카드(stock-page-contract, 시안 차트 아래) — 머리(아이콘 · 제목 · 오늘 채팅 언급 수 · 태그된 글 수 · 「이 종목 채팅만 보기 ›」) + 이 종목을 태그한 글 줄(말머리 칩 · 제목 · [댓글 수] · 날짜).
        해외 추정 항목은 같은 종목의 이야기다(서버가 맞춘다). 채팅 종목이 아니면(`chatKey` 없음) 채팅 단추를 그리지 않는다 — 누르면 `chat-only` 를 알리고, 부르는 쪽이 채팅 거르기를 그 종목으로 바꾼다(모바일은 채팅 탭으로).
        `narrowXl` 이면 xl(오른쪽 좁은 열)에서 머리 숫자를 머리 아래 한 줄로 내리고 단추 이름을 짧게 둔다.
        글이 없으면 안내 한 줄(글을 쓸 때 종목을 달면 모인다). 모바일은 머리 숫자를 짧게(「언급 · 글」), 단추 이름은 「채팅 보기」.
    -->
    <section class="gadget-card" :aria-labelledby="headingId" data-testid="stock-story">
        <div class="gadget-head flex h-11 min-w-0 items-center gap-1.5 md:h-12">
            <i class="pi pi-comment text-sm text-primary" aria-hidden="true" />
            <h2 :id="headingId" class="m-0 min-w-0 truncate text-base font-bold">{{ t('stock.storyTitle', { name }) }}</h2>
            <span v-if="story" class="ml-1 shrink-0 text-xs tabular-nums text-muted-color" :class="narrowXl ? 'xl:hidden' : ''">
                <span class="max-md:hidden">{{ t('stock.storyStats', { mentions: story.mentions, posts: story.postCount }) }}</span>
                <span class="md:hidden">{{ t('stock.storyStatsShort', { mentions: story.mentions, posts: story.postCount }) }}</span>
            </span>
            <span class="flex-1" />
            <button
                v-if="story?.chatKey && story.mentions > 0"
                type="button"
                class="inline-flex min-h-8 shrink-0 cursor-pointer items-center whitespace-nowrap rounded-full bg-primary/10 px-2.5 text-xs font-bold text-primary hover:bg-primary/15 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                data-testid="stock-story-chat"
                @click="chatOnly"
            >
                <span class="max-md:hidden" :class="narrowXl ? 'xl:hidden' : ''">{{ t('stock.storyChatOnly') }} ›</span>
                <span class="md:hidden" :class="narrowXl ? 'xl:inline' : ''">{{ t('stock.storyToChat') }} ›</span>
            </button>
        </div>

        <p v-if="story && narrowXl" class="m-0 -mt-1 mb-1.5 hidden text-xs tabular-nums text-muted-color xl:block">{{ t('stock.storyStats', { mentions: story.mentions, posts: story.postCount }) }}</p>

        <div v-if="status === 'loading'" role="status" :aria-label="t('stock.storyLoading')">
            <div v-for="n in 3" :key="n" class="border-t border-hairline py-2.5 first:border-t-0" aria-hidden="true">
                <div class="h-3.5 animate-pulse rounded bg-surface-100 dark:bg-surface-800" :class="n % 2 ? 'w-10/12' : 'w-2/3'" />
            </div>
        </div>
        <ErrorState v-else-if="status === 'error' || !story" :title="t('stock.storyLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
        <p v-else-if="story.posts.length === 0" class="m-0 border-t border-hairline pt-2.5 text-[0.8125rem] text-muted-color" data-testid="stock-story-empty">{{ t('stock.storyEmpty') }}</p>
        <ul v-else class="m-0 list-none p-0">
            <li v-for="post in story.posts" :key="post.id" class="border-t border-hairline first:border-t-0">
                <NuxtLink :to="`/posts/${post.id}`" class="group flex min-w-0 items-center gap-2 py-2 text-sm focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary" data-testid="stock-story-row">
                    <span v-if="post.prefix" class="inline-flex shrink-0 items-center rounded bg-surface-100 px-1.5 py-0.5 text-[0.6875rem] font-semibold leading-none text-muted-color dark:bg-surface-800">
                        <span class="chip-label">{{ post.prefix }}</span>
                    </span>
                    <span class="min-w-0 flex-1 truncate group-hover:underline">{{ post.title }}</span>
                    <span v-if="post.commentCount > 0" class="shrink-0 text-xs font-semibold tabular-nums text-primary">
                        <span aria-hidden="true">[{{ post.commentCount }}]</span>
                        <span class="sr-only">{{ t('stock.storyComments', { n: post.commentCount }) }}</span>
                    </span>
                    <PostListDate :iso="post.createdAt" :mode="display.dateDisplay" class="shrink-0 text-xs tabular-nums text-muted-color" />
                </NuxtLink>
            </li>
        </ul>
    </section>
</template>

<script setup lang="ts">
import type { StockStory } from '~/composables/stock/api/useStockApi.types';

interface Props {
    /** 고른 항목의 보이는 이름 */
    name: string;
    story: StockStory | null;
    status: 'loading' | 'ready' | 'error';
    errorMessage?: string;
    /** xl 에서 좁은 열(약 20rem)에 놓인다 — 머리 숫자를 아랫줄로 */
    narrowXl?: boolean;
}

const props = withDefaults(defineProps<Props>(), { errorMessage: '', narrowXl: false });

const emit = defineEmits<{ chatOnly: [key: string]; retry: [] }>();

const { t } = useI18n();
/** 날짜 표시 방식 — 사이트 정보(페이지가 `ensureLoaded`)를 읽기만 한다 */
const { display } = useBoardDisplay();
const headingId = useId();

function chatOnly(): void {
    const key = props.story?.chatKey;
    if (key) emit('chatOnly', key);
}
</script>
