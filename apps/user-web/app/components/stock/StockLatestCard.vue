<template>
    <!--
        주식 최신글 카드(stock-page-contract) — 글 줄은 홈 「최신글」 가젯의 목록형 줄과 같은 모양(사용자 2026-12-13 「홈 최신글 가젯처럼」):
        왼쪽 사진(64 × 48 — 사진 없는 글은 게시판 목록 이모지 + 옅은 게시판 색, 이모지도 없으면 첫 글자) · 제목 한 줄(15px · 500) + 파란 댓글 수 · 아래 「게시판 · 시간」 …… 오른쪽 끝 추천.
        말머리는 사진 왼쪽 위 모서리의 작은 꼬리표(어두운 반투명 바탕 · 흰 9px 굵은 글자 · 길면 말줄임 — 사용자 2026-12-13).
        `fill`(lg 이상 — 옆 카드 둘 높이에 맞춰 늘어난 칸)이면 카드 높이에 들어가는 만큼 줄을 그리고 줄 위아래 여백을 늘려 아래 빈틈 없이 꼭 채운다 — 줄 높이는 꽉 찼을 때 기준이라 글이 적으면 그만큼만 그리고 아래는 빈다. 아니면 `rows` 줄.
        차단한 회원·단어의 글은 접어 둔다(`FoldedRow`). 불러오는 중 · 오류(다시 시도) · 빈 목록을 다룬다.
    -->
    <section class="gadget-card flex flex-col" :aria-labelledby="headingId" data-testid="stock-info">
        <div class="gadget-head flex h-11 min-w-0 shrink-0 items-center gap-1.5 md:h-12">
            <i class="pi pi-clock text-sm text-primary" aria-hidden="true" />
            <h2 :id="headingId" class="m-0 truncate text-base font-bold">{{ t('stock.infoTitle') }}</h2>
            <span class="flex-1" />
            <NuxtLink :to="moreTo" class="gadget-more shrink-0 whitespace-nowrap rounded text-[0.8125rem] text-muted-color hover:text-color hover:underline focus-visible:outline-2 focus-visible:outline-primary">
                {{ t('stock.infoMore') }} ›
            </NuxtLink>
        </div>

        <div ref="body" class="min-h-0" :class="fill ? 'flex-1 overflow-hidden' : ''" data-testid="stock-info-body">
            <div v-if="status === 'loading'" role="status" :aria-label="t('stock.postsLoading')">
                <div v-for="n in rows" :key="n" class="flex items-center gap-3 border-b border-surface py-2.5 last:border-b-0" aria-hidden="true">
                    <div class="aspect-[4/3] w-16 shrink-0 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                    <div class="h-3.5 flex-1 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                </div>
            </div>
            <div v-else-if="status === 'error'" class="flex h-full flex-col justify-center">
                <ErrorState :title="t('stock.postsLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
            </div>
            <div v-else-if="posts.length === 0" class="flex h-full flex-col justify-center">
                <EmptyState :title="t('stock.infoEmpty')" icon="pi pi-file" />
            </div>
            <ul v-else ref="list" class="m-0 list-none p-0" :style="padStyle">
                <li v-for="row in shown" :key="row.id" class="border-b border-surface last:border-b-0" data-testid="stock-info-row">
                    <FoldedRow :reason="overrides.blockedOf(row.author.memberId, row.blocked)" kind="post" class="py-2.5 text-sm" hide-class="pb-2">
                        <NuxtLink
                            :to="`/posts/${row.id}`"
                            class="stock-info-link gadget-hover flex items-start gap-3 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                        >
                            <GadgetThumb
                                :src="row.thumbnailUrl"
                                ratio="4 / 3"
                                :emoji="row.board.emoji ?? null"
                                :letter="letterOf(row)"
                                :letter-color="row.board.color"
                                class="w-16 shrink-0 rounded"
                            >
                                <span
                                    v-if="row.prefix"
                                    class="absolute top-0.5 left-0.5 z-[1] max-w-[calc(100%-0.25rem)] truncate rounded-[3px] bg-slate-900/70 px-1 text-[0.5625rem] font-bold leading-[1.35] text-white"
                                    data-testid="stock-info-prefix"
                                    >{{ row.prefix.name }}</span
                                >
                            </GadgetThumb>
                            <div class="min-w-0 flex-1">
                                <p class="m-0 flex items-end text-[0.9375rem] font-medium leading-snug">
                                    <span class="min-w-0 line-clamp-1 break-words">{{ row.title }}</span>
                                    <span v-if="row.commentCount > 0" class="ml-1 shrink-0 whitespace-nowrap text-xs font-semibold text-primary">
                                        <span class="sr-only">{{ t('home.commentCount', { n: row.commentCount }) }}</span><span aria-hidden="true">{{ row.commentCount }}</span>
                                    </span>
                                </p>
                                <p class="m-0 mt-1.5 flex flex-wrap items-center gap-x-1 gap-y-0.5 text-xs text-muted-color">
                                    <span class="shrink-0">{{ localizedName(row.board.name, row.board.nameEn) }}</span>
                                    <span aria-hidden="true">·</span>
                                    <PostListDate :iso="row.createdAt" :mode="display.dateDisplay" class="shrink-0" />
                                    <PostRowStats :row="row" :views="false" class="ml-auto" />
                                </p>
                            </div>
                        </NuxtLink>
                    </FoldedRow>
                </li>
            </ul>
        </div>
    </section>
</template>

<script setup lang="ts">
import type { RouteLocationRaw } from 'vue-router';
import type { PostFeedRow } from '~/composables/board/api/usePostApi.types';

interface Props {
    posts: PostFeedRow[];
    status: 'loading' | 'ready' | 'error';
    errorMessage?: string;
    /** 「더보기 ›」 주소 */
    moreTo: RouteLocationRaw;
    /** `fill` 이 아닐 때(또는 불러오는 중) 줄 수 */
    rows?: number;
}

const props = withDefaults(defineProps<Props>(), { errorMessage: '', rows: 9 });
const emit = defineEmits<{ retry: [] }>();

const { t } = useI18n();
const overrides = useBlockOverrides();
const { display } = useBoardDisplay();
const { localizedName } = useLocalizedName();
const headingId = useId();

/** lg 이상 — 카드가 옆 카드(라이브 뉴스 + 공시 소식) 높이로 늘어나 그 높이를 줄로 꼭 채운다 */
const fill = useMediaQuery('(min-width: 64rem)');

/** 사진도 이모지도 없을 때의 게시판 첫 글자 */
function letterOf(row: PostFeedRow): string {
    return (Array.from(localizedName(row.board.name, row.board.nameEn).trim())[0] ?? '?').toUpperCase();
}

const body = ref<HTMLElement | null>(null);
const list = ref<HTMLElement | null>(null);
/** 채우기 — 그릴 줄 수와 줄 위아래 여백(px). null 이면 기본(`rows` 줄 · 10px) */
const filled = ref<{ count: number; pad: number } | null>(null);
/** 줄 위아래 여백의 최소(px) — 이보다 좁아지면 줄을 하나 덜 그린다 */
const MIN_PAD = 6;
/** 기본 줄 위아래 여백(px, `py-2.5`) */
const BASE_PAD = 10;

const shown = computed(() => props.posts.slice(0, filled.value?.count ?? props.rows));
const padStyle = computed(() => ({ '--row-pad': `${filled.value?.pad ?? BASE_PAD}px` }));

/** 카드 몸통 높이에 맞춰 줄 수와 여백을 다시 잰다 — 줄 내용 높이(여백 뺀 것)는 첫 줄에서 잰다 */
function measure(): void {
    if (!fill.value || !body.value || !list.value) {
        filled.value = null;
        return;
    }
    const link = list.value.querySelector<HTMLElement>('.stock-info-link');
    const height = body.value.getBoundingClientRect().height;
    if (!link || height <= 0) return;
    const pad = filled.value?.pad ?? BASE_PAD;
    const content = link.getBoundingClientRect().height - pad * 2;
    // 줄 n 개 = 내용 n 개 + 구분선 n-1 개 + 여백 2n 개.
    // 여백은 꽉 찼을 때(들어가는 줄 수 max) 기준으로 정한다 — 글이 적어도(1·2개) 줄이 늘어나지 않고 그 높이 그대로, 남는 아래는 비운다(사용자 2026-12-13)
    const max = Math.max(1, Math.floor((height + 1) / (content + 1 + MIN_PAD * 2)));
    const count = Math.min(props.posts.length, max);
    const next = (height - (max - 1) - content * max) / (2 * max);
    if (filled.value?.count === count && Math.abs(filled.value.pad - next) < 0.1) return;
    filled.value = { count, pad: Math.max(next, MIN_PAD) };
}

let observer: ResizeObserver | null = null;
onMounted(() => {
    if (typeof ResizeObserver === 'undefined') return;
    observer = new ResizeObserver(() => measure());
    if (body.value) observer.observe(body.value);
});
onBeforeUnmount(() => observer?.disconnect());
watch(
    () => [props.posts, props.status, fill.value],
    () => nextTick(measure),
);
</script>

<style scoped>
.stock-info-link {
    padding-block: var(--row-pad);
}
</style>
