<template>
    <!--
        멘탈회복센터(stock-page-contract 「세션 정리 결정 — 1층·2층」, 사용자 2026-12-08) — 카드 하나에 층 둘. 「센터」 건물의 층으로 나눠 카드 제목과 겹치지 않게 한다.
        · 두 층 모두 홈 가젯 글 목록 모양(사용자 2026-12-08 「홈가젯 형식으로」) — 줄마다 왼쪽 작은 사진 · 제목 · 게시판 이름 · 날짜 …… 오른쪽 추천 수, 층마다 4줄.
          두 층은 늘 위아래 행(1층 위 · 2층 아래 — 사용자 2026-12-09 「1층 2층 행으로 구분, 좌우 칼럼으로 나누지 말고」).
          카드 안쪽 폭이 32rem 이상(칸 폭 기준 `@container` — 데스크톱)이면 층마다 썸네일 4칸(위 사진 · 아래 제목 두 줄 · 게시판 · 날짜 · 추천, 사용자 「섬네일 방식」), 좁으면(모바일) 줄 목록.
        · 1층 개미 응급실(설정 1층 게시판) — 최근 글(사진 없는 글은 빈 썸네일). 2층 현실도피 상영관(설정 2층 게시판) — 사진 있는 글만. 설정이 비었거나 글이 없으면 2층을 그리지 않는다.
        층마다 「더보기 ›」가 그 층 첫 게시판으로 간다(칸 위 게시판 이름표는 없다 — 층이 구분해 준다).
        1층은 옅은 회색 바탕(음영)으로 2층과 나누고, 이름 옆에 「전방/후방 주의」 뱃지(카드 제목 옆이 아니다 — 사용자 2026-12-09 「전방/후방 주의로 경고 뱃지 바꿔」).
        보기 조건(`access` — ALL·MEMBER·ADULT)은 카드 전체에 하나: 막히면(`lock`) 두 층을 함께 흐리게(blur) 덮고 닿지 못하게(`inert`) 한 뒤 가운데 자물쇠 + 안내 + 단추
        (비회원 「로그인하면 볼 수 있어요」 + [로그인] — 로그인 뒤 이 화면으로 · 인증 전 회원 「본인인증하면 볼 수 있어요」 + [본인인증] — `verify` 를 알리면 부르는 쪽이 본인인증 확인을 띄운다).
        감추는 것은 편의다 — 서버가 막는다(막힌 사람에게는 사진 주소를 비워 보낸다). 막혀서 주소만 빈 사진 글(`hasImage`)은 단색 면 + 사진 아이콘.
    -->
    <section class="gadget-card" :aria-labelledby="headingId" data-testid="stock-rest">
        <div class="gadget-head flex h-11 min-w-0 items-center gap-1.5 md:h-12">
            <!-- 멘탈회복센터 — 메뉴 아이콘과 같은 초록 하트비트(사용자 2026-12-08 시안) -->
            <TablerIcon name="heartbeat" class="size-[1.125rem] shrink-0 text-green-600 dark:text-green-400" data-testid="stock-rest-icon" />
            <h2 :id="headingId" class="m-0 shrink-0 text-base font-bold">{{ t('stock.restTitle') }}</h2>
            <span class="min-w-0 truncate text-xs text-muted-color max-sm:hidden">{{ t('stock.restSubtitle') }}</span>
        </div>

        <div v-if="status === 'loading'" role="status" :aria-label="t('stock.restLoading')" class="@container">
            <div class="grid gap-4">
                <div v-for="floor in 2" :key="floor" class="grid @lg:grid-cols-4 @lg:gap-3" aria-hidden="true">
                    <div v-for="n in ROWS" :key="n" class="flex items-center gap-3 py-2.5 @lg:flex-col @lg:items-stretch @lg:gap-2">
                        <div class="aspect-[16/10] w-[4.5rem] shrink-0 animate-pulse rounded-md bg-surface-100 @lg:w-full dark:bg-surface-800" />
                        <div class="flex min-w-0 flex-1 flex-col gap-1.5">
                            <div class="h-4 w-3/4 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                            <div class="h-3 w-1/3 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                        </div>
                    </div>
                </div>
            </div>
        </div>
        <ErrorState v-else-if="status === 'error' || !list" :title="t('stock.restLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
        <EmptyState v-else-if="floors.length === 0" :title="t('stock.restEmpty')" icon="pi pi-image" />
        <div v-else class="@container relative">
            <div class="grid gap-4" :class="locked ? 'pointer-events-none select-none blur-md' : ''" :inert="locked" :aria-hidden="locked ? 'true' : undefined" data-testid="stock-rest-floors">
                <section
                    v-for="floor in floors"
                    :key="floor.no"
                    class="min-w-0"
                    :class="floor.no === 1 ? '-mx-2 rounded-lg bg-surface-100/70 px-2 pb-1 pt-2 @lg:pb-3 dark:bg-surface-800/60' : 'pt-2'"
                    :aria-labelledby="`${headingId}-f${floor.no}`"
                    :data-testid="`stock-rest-floor${floor.no}`"
                >
                    <div class="mb-2 flex min-w-0 items-center gap-1.5">
                        <span class="inline-flex shrink-0 items-center rounded bg-green-100 px-1.5 py-0.5 text-[0.6875rem] font-bold leading-none text-green-800 tabular-nums dark:bg-green-950 dark:text-green-200">
                            <span class="chip-label">{{ t('stock.restFloorNo', { n: floor.no }) }}</span>
                        </span>
                        <h3 :id="`${headingId}-f${floor.no}`" class="m-0 min-w-0 truncate text-sm font-semibold">{{ floor.name }}</h3>
                        <!-- 후방 주의 — 1층 이름 옆(사용자 2026-12-08 「1층에 후방주의 뱃지, 가젯 타이틀이 아니고」) -->
                        <span v-if="floor.no === 1" class="inline-flex shrink-0 items-center rounded bg-amber-100 px-1.5 py-0.5 text-[0.6875rem] font-semibold leading-none text-amber-800 dark:bg-amber-950 dark:text-amber-200" data-testid="stock-rest-caution">
                            <span class="chip-label">{{ t('stock.restCaution') }}</span>
                        </span>
                        <span class="flex-1" />
                        <NuxtLink
                            v-if="lock === 'NONE'"
                            :to="`/boards/${floor.boardSlug}`"
                            class="shrink-0 whitespace-nowrap rounded text-[0.8125rem] text-muted-color hover:text-color hover:underline focus-visible:outline-2 focus-visible:outline-primary"
                            :data-testid="`stock-rest-more${floor.no}`"
                        >
                            {{ t('stock.restMore') }} ›
                        </NuxtLink>
                    </div>
                    <p v-if="floor.items.length === 0" class="m-0 py-6 text-center text-xs text-muted-color">{{ t('stock.restEmpty') }}</p>
                    <ul v-else class="m-0 grid list-none p-0 @lg:grid-cols-4 @lg:gap-3" data-testid="stock-rest-list">
                        <li v-for="item in floor.items.slice(0, ROWS)" :key="item.id" class="relative min-w-0 border-b border-surface last:border-b-0 @lg:border-b-0">
                            <NuxtLink
                                :to="`/posts/${item.id}`"
                                class="gadget-hover flex min-w-0 items-center gap-3 py-2.5 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary @lg:flex-col @lg:items-stretch @lg:gap-2 @lg:py-0 @lg:pr-0"
                                data-testid="stock-rest-item"
                            >
                                <span class="relative block aspect-[16/10] w-[4.5rem] shrink-0 overflow-hidden rounded-md bg-surface-200 @lg:w-full dark:bg-surface-700">
                                    <img v-if="item.imageUrl && !locked" :src="item.imageUrl" alt="" class="size-full object-cover" loading="lazy" decoding="async" />
                                    <i v-else-if="item.hasImage" class="pi pi-image absolute left-1/2 top-1/2 -translate-x-1/2 -translate-y-1/2 text-base text-surface-400 dark:text-surface-500" aria-hidden="true" />
                                    <EmptyThumb v-else class="absolute inset-0" data-testid="stock-rest-empty-thumb" />
                                </span>
                                <span class="flex min-w-0 flex-1 flex-col">
                                    <!-- 휴대폰: 「채팅에 인용」 단추를 제목 줄 오른쪽 끝에 고정 — 제목이 잘려도 단추는 보인다(예전엔 줄 오른쪽 아래에 떠 추천 수와 겹쳤다, 사용자 2026-12-14) -->
                                    <span class="flex min-w-0 items-center gap-0.5">
                                        <span class="gadget-hover-title min-w-0 flex-1 truncate text-[0.9375rem] font-bold leading-snug @lg:line-clamp-2 @lg:whitespace-normal @lg:text-sm">{{ item.title }}</span>
                                        <span v-if="!locked" class="inline-flex shrink-0 @lg:hidden">
                                            <StockChatQuoteButton small :label="item.title" class="-my-1" data-testid="stock-rest-quote" @quote="emit('quote', `post:${item.id}`)" />
                                        </span>
                                    </span>
                                    <span class="mt-1 flex min-w-0 items-center gap-1 text-xs text-muted-color">
                                        <span class="min-w-0 truncate font-semibold text-primary">{{ localizedName(item.boardName, item.boardNameEn) }}</span>
                                        <span aria-hidden="true">·</span>
                                        <PostListDate :iso="item.createdAt" :mode="display.dateDisplay" class="shrink-0 tabular-nums" />
                                        <span class="ml-auto inline-flex shrink-0 items-center gap-0.5 pl-2 tabular-nums">
                                            <i class="pi pi-thumbs-up text-[0.6875rem]" aria-hidden="true" /><span class="sr-only">{{ t('board.likesShort', { n: item.likeCount, like: likeLabel }) }}</span><span aria-hidden="true">{{ item.likeCount.toLocaleString() }}</span>
                                        </span>
                                    </span>
                                </span>
                            </NuxtLink>
                            <!-- 넓은 화면(4칸 카드): 그림 오른쪽 위에 그대로 -->
                            <span v-if="!locked" class="absolute right-1 top-1 hidden @lg:block">
                                <StockChatQuoteButton small :label="item.title" class="bg-card/85 shadow-sm backdrop-blur-sm" data-testid="stock-rest-quote-wide" @quote="emit('quote', `post:${item.id}`)" />
                            </span>
                        </li>
                    </ul>
                </section>
            </div>

            <div v-if="locked" class="absolute inset-0 flex flex-col items-center justify-center gap-1.5 px-4 text-center" data-testid="stock-rest-lock">
                <span class="grid size-11 place-items-center rounded-full bg-card shadow-sm" aria-hidden="true"><i class="pi pi-lock text-lg" /></span>
                <p class="m-0 mt-1 text-[0.9375rem] font-bold">{{ lock === 'LOGIN' ? t('stock.restLockLogin') : t('stock.restLockIdentity') }}</p>
                <p class="m-0 text-xs text-muted-color">{{ lock === 'LOGIN' ? t('stock.restLockLoginText') : t('stock.restLockIdentityText') }}</p>
                <Button v-if="lock === 'LOGIN'" as="router-link" :to="loginTo" :label="t('stock.restLogin')" size="small" class="mt-1.5" data-testid="stock-rest-login" />
                <Button v-else type="button" :label="t('stock.restVerify')" size="small" class="mt-1.5" data-testid="stock-rest-verify" @click="emit('verify')" />
            </div>
        </div>
    </section>
</template>

<script setup lang="ts">
import type { StockRestFloor, StockRestList, StockRestPost } from '~/composables/stock/api/useStockApi.types';
import UtilRedirect from '~/utils/util-redirect';
import UtilStock, { type StockRestLock } from '~/utils/util-stock';

interface Props {
    list: StockRestList | null;
    status: 'loading' | 'ready' | 'error';
    errorMessage?: string;
    /** 보는 사람에게 막혔는가 — `UtilStock.restLock` */
    lock?: StockRestLock;
}

const props = withDefaults(defineProps<Props>(), { errorMessage: '', lock: 'NONE' });

const emit = defineEmits<{ retry: []; verify: []; quote: [ref: string] }>();

const { t } = useI18n();

/** 추천 이름(게시판 기본 설정 「추천 이름」 — 떡상 등) */

const likeLabel = usePostLikeLabel();
const { localizedName } = useLocalizedName();
const { display } = useBoardDisplay();
/** 층마다 줄 수 */
const ROWS = 4;
const headingId = useId();

const locked = computed(() => props.lock !== 'NONE');

/** 그릴 층 — 번호 · 이름 · 「더보기」 게시판 · 글. 2층은 설정이 비었거나(null) 사진 글이 없으면 뺀다 */
interface FloorView {
    no: 1 | 2;
    name: string;
    boardSlug: string;
    items: StockRestPost[];
}
const floors = computed<FloorView[]>(() => {
    const out: FloorView[] = [];
    const f1: StockRestFloor | null = props.list?.floor1 ?? null;
    const f2: StockRestFloor | null = props.list?.floor2 ?? null;
    if (f1) out.push({ no: 1, name: t('stock.restFloor1'), boardSlug: f1.boardSlug, items: f1.items });
    if (f2 && f2.items.length) out.push({ no: 2, name: t('stock.restFloor2'), boardSlug: f2.boardSlug, items: f2.items });
    // 1층 게시판이 없고 2층에도 글이 없으면 빈 상태 하나로
    return out.length === 1 && out[0]!.no === 1 && out[0]!.items.length === 0 ? [] : out;
});
/** 로그인 뒤 이 화면으로 돌아온다 */
const loginTo = UtilRedirect.toLogin(UtilStock.PATH);
</script>
