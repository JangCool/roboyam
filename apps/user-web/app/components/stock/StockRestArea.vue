<template>
    <!--
        휴게소(stock-page-contract 「휴게소」) — 지정 게시판(전방·후방)의 최근 사진 글 격자: PC 4열 × 2줄(8개) · 모바일 2열 × 2줄(4개 — 나머지는 숨김).
        보기 조건(`access` — ALL·MEMBER·ADULT)에 막히면(`lock`) 사진 격자를 흐리게(blur) 덮고 닿지 못하게(`inert`) 한 뒤, 가운데 자물쇠 + 안내 + 단추
        (비회원 「로그인하면 볼 수 있어요」 + [로그인] — 로그인 뒤 이 화면으로 · 인증 전 회원 「본인인증하면 볼 수 있어요」 + [본인인증] — `verify` 를 알리면 부르는 쪽이 본인인증 확인을 띄운다).
        감추는 것은 편의다 — 서버가 막는다(막힌 사람에게는 사진 주소를 비워 보낼 후보). 사진이 없으면 단색 면 + 사진 아이콘 자리.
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
            <span class="flex-1" />
            <NuxtLink
                v-if="list?.boardSlug && lock === 'NONE'"
                :to="`/boards/${list.boardSlug}`"
                class="gadget-more shrink-0 whitespace-nowrap rounded text-[0.8125rem] text-muted-color hover:text-color hover:underline focus-visible:outline-2 focus-visible:outline-primary"
            >
                {{ t('stock.toBoard') }} ›
            </NuxtLink>
        </div>

        <div v-if="status === 'loading'" role="status" :aria-label="t('stock.restLoading')" class="grid grid-cols-2 gap-2.5 md:grid-cols-4">
            <div v-for="n in 8" :key="n" class="aspect-[4/3] animate-pulse rounded-[var(--gadget-thumb-radius)] bg-surface-100 dark:bg-surface-800" :class="n > 4 ? 'max-md:hidden' : ''" aria-hidden="true" />
        </div>
        <ErrorState v-else-if="status === 'error' || !list" :title="t('stock.restLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
        <EmptyState v-else-if="list.items.length === 0" :title="t('stock.restEmpty')" icon="pi pi-image" />
        <div v-else class="relative">
            <ul class="m-0 grid list-none grid-cols-2 gap-2.5 p-0 md:grid-cols-4" :class="locked ? 'pointer-events-none select-none blur-md' : ''" :inert="locked" :aria-hidden="locked ? 'true' : undefined" data-testid="stock-rest-grid">
                <li v-for="(item, i) in list.items.slice(0, 8)" :key="item.id" :class="i >= 4 ? 'max-md:hidden' : ''">
                    <NuxtLink :to="`/posts/${item.id}`" class="group block rounded focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary" data-testid="stock-rest-item">
                        <span class="relative block aspect-[4/3] overflow-hidden rounded-[var(--gadget-thumb-radius)] bg-surface-200 dark:bg-surface-700">
                            <img v-if="item.imageUrl && !locked" :src="item.imageUrl" alt="" class="size-full object-cover" loading="lazy" decoding="async" />
                            <i v-else class="pi pi-image absolute left-1/2 top-1/2 -translate-x-1/2 -translate-y-1/2 text-2xl text-surface-400 dark:text-surface-500" aria-hidden="true" />
                            <span class="absolute left-1.5 top-1.5 inline-flex items-center rounded bg-black/55 px-1.5 py-0.5 text-[0.6875rem] font-semibold leading-none text-white">
                                <span class="chip-label">{{ localizedName(item.boardName, item.boardNameEn) }}</span>
                            </span>
                        </span>
                        <span class="mt-1.5 block truncate text-[0.8125rem] group-hover:underline">{{ item.title }}</span>
                        <span class="block text-[0.6875rem] tabular-nums text-muted-color">{{ t('stock.restStats', { likes: item.likeCount, comments: item.commentCount }) }}</span>
                    </NuxtLink>
                </li>
            </ul>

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
import type { StockRestList } from '~/composables/stock/api/useStockApi.types';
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
/** 로그인 뒤 이 화면으로 돌아온다 */
const loginTo = UtilRedirect.toLogin(UtilStock.PATH);
</script>
