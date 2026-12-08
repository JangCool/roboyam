<template>
    <!--
        멘탈회복센터(stock-page-contract 「세션 정리 결정 — 1층·2층」, 사용자 2026-12-08) — 카드 하나에 층 둘. 「센터」 건물의 층으로 나눠 카드 제목과 겹치지 않게 한다.
        · 1층 개미 응급실(설정 1층 게시판) — 최근 글 8칸(PC 4열 × 2줄 · 모바일 2열 × 2줄 = 4칸, 나머지 숨김). 사진이 없는 글은 빈 썸네일(`EmptyThumb` — 게시판 카드 가젯과 같은 모양).
        · 2층 현실도피 상영관(설정 2층 게시판) — 사진 있는 글만 한 줄(PC 4칸 · 모바일 2칸). 설정이 비었거나 글이 없으면 2층을 그리지 않는다.
        층마다 「더보기 ›」가 그 층 첫 게시판으로 간다(칸 위 게시판 이름표는 없다 — 층이 구분해 준다).
        1층은 옅은 회색 바탕(음영)으로 2층과 나눈다(사용자 2026-12-08 「1층만 음영처리」).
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
            <span class="inline-flex shrink-0 items-center rounded bg-amber-100 px-1.5 py-0.5 text-[0.6875rem] font-semibold leading-none text-amber-800 dark:bg-amber-950 dark:text-amber-200">
                <span class="chip-label">{{ t('stock.restCaution') }}</span>
            </span>
        </div>

        <div v-if="status === 'loading'" role="status" :aria-label="t('stock.restLoading')" class="flex flex-col gap-4">
            <div v-for="floor in SKELETON" :key="floor.no" class="grid grid-cols-2 gap-2.5 md:grid-cols-4" aria-hidden="true">
                <div v-for="n in floor.count" :key="n" class="aspect-[4/3] animate-pulse rounded-[var(--gadget-thumb-radius)] bg-surface-100 dark:bg-surface-800" :class="n > floor.mobile ? 'max-md:hidden' : ''" />
            </div>
        </div>
        <ErrorState v-else-if="status === 'error' || !list" :title="t('stock.restLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
        <EmptyState v-else-if="floors.length === 0" :title="t('stock.restEmpty')" icon="pi pi-image" />
        <div v-else class="relative">
            <div class="flex flex-col gap-4" :class="locked ? 'pointer-events-none select-none blur-md' : ''" :inert="locked" :aria-hidden="locked ? 'true' : undefined" data-testid="stock-rest-floors">
                <section
                    v-for="floor in floors"
                    :key="floor.no"
                    :class="floor.no === 1 ? '-mx-2 rounded-lg bg-surface-100/70 px-2 pb-2.5 pt-2 dark:bg-surface-800/60' : ''"
                    :aria-labelledby="`${headingId}-f${floor.no}`"
                    :data-testid="`stock-rest-floor${floor.no}`"
                >
                    <div class="mb-2 flex min-w-0 items-center gap-1.5">
                        <span class="inline-flex shrink-0 items-center rounded bg-green-100 px-1.5 py-0.5 text-[0.6875rem] font-bold leading-none text-green-800 tabular-nums dark:bg-green-950 dark:text-green-200">
                            <span class="chip-label">{{ t('stock.restFloorNo', { n: floor.no }) }}</span>
                        </span>
                        <h3 :id="`${headingId}-f${floor.no}`" class="m-0 min-w-0 truncate text-sm font-semibold">{{ floor.name }}</h3>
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
                    <ul v-else class="m-0 grid list-none grid-cols-2 gap-2.5 p-0 md:grid-cols-4" data-testid="stock-rest-grid">
                        <li v-for="(item, i) in floor.items.slice(0, floor.max)" :key="item.id" :class="i >= floor.mobile ? 'max-md:hidden' : ''">
                            <NuxtLink :to="`/posts/${item.id}`" class="group block rounded focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary" data-testid="stock-rest-item">
                                <span class="relative block aspect-[4/3] overflow-hidden rounded-[var(--gadget-thumb-radius)] bg-surface-200 dark:bg-surface-700">
                                    <img v-if="item.imageUrl && !locked" :src="item.imageUrl" alt="" class="size-full object-cover" loading="lazy" decoding="async" />
                                    <i v-else-if="item.hasImage" class="pi pi-image absolute left-1/2 top-1/2 -translate-x-1/2 -translate-y-1/2 text-2xl text-surface-400 dark:text-surface-500" aria-hidden="true" />
                                    <EmptyThumb v-else class="absolute inset-0" data-testid="stock-rest-empty-thumb" />
                                </span>
                                <span class="mt-1.5 block truncate text-[0.8125rem] group-hover:underline">{{ item.title }}</span>
                                <span class="block text-[0.6875rem] tabular-nums text-muted-color">{{ t('stock.restStats', { likes: item.likeCount, comments: item.commentCount }) }}</span>
                            </NuxtLink>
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

const emit = defineEmits<{ retry: []; verify: [] }>();

const { t } = useI18n();
const { localizedName } = useLocalizedName();
const headingId = useId();

const locked = computed(() => props.lock !== 'NONE');

/** 그릴 층 — 번호 · 이름 · 칸 수(PC `max` · 모바일 `mobile`). 2층은 설정이 비었거나(null) 사진 글이 없으면 뺀다 */
interface FloorView {
    no: 1 | 2;
    name: string;
    boardSlug: string;
    items: StockRestPost[];
    max: number;
    mobile: number;
}
const SKELETON = [
    { no: 1, count: 8, mobile: 4 },
    { no: 2, count: 4, mobile: 2 },
] as const;
const floors = computed<FloorView[]>(() => {
    const out: FloorView[] = [];
    const f1: StockRestFloor | null = props.list?.floor1 ?? null;
    const f2: StockRestFloor | null = props.list?.floor2 ?? null;
    if (f1) out.push({ no: 1, name: t('stock.restFloor1'), boardSlug: f1.boardSlug, items: f1.items, max: 8, mobile: 4 });
    if (f2 && f2.items.length) out.push({ no: 2, name: t('stock.restFloor2'), boardSlug: f2.boardSlug, items: f2.items, max: 4, mobile: 2 });
    // 1층 게시판이 없고 2층에도 글이 없으면 빈 상태 하나로
    return out.length === 1 && out[0]!.no === 1 && out[0]!.items.length === 0 ? [] : out;
});
/** 로그인 뒤 이 화면으로 돌아온다 */
const loginTo = UtilRedirect.toLogin(UtilStock.PATH);
</script>
