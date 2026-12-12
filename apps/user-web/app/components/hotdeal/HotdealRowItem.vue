<template>
    <!--
        핫딜 한 줄(가격 줄 목록형) — 핫딜 게시판 목록(`HotdealPostList`)과 가젯 `HOT_DEALS`(`compact`)가 같이 쓴다. 링크는 줄 전체, 끝난 딜(종료·기간 지남)은 흐리게.
        · 목록(사용자 시안 확정 2026-11-08 — 기존 핫딜 UI 는 두고 칩·추천·조회만 바꿨다. 칩 위치 설정 `chipPosition` 과 상관없이 이 모양 고정):
            윗줄(줄 폭 전체, 사진보다 위) = 왼쪽 칩[딜 배지(광고(사업자 글)/제휴·수수료/종료·품절·기간 종료/품절 알림 N/얼마 안 남음/마감 임박/HOT/링크 바뀜·가격 수정) + 말머리(없으면 흐린 「일반」)·처리 상태·19]
                     | 얇은 세로선 | 상점 아이콘 + 몰 이름 · 오른쪽 끝 추천·조회(`PostRowStats` — 차례·강조 기준·색은 운영자 설정)
            → 사진(왼쪽) + 제목·[댓글 수] / 할인율 · 딜가 굵게 · 정상가 취소선 · 배송비 / 작성자(사업자 글은 상호 + 「사업자」) · 시각 · 댓글(모바일은 작성자 줄이 사진 밑 줄 폭 전체 · 오른쪽 끝 추천 · 조회 · 날짜, 윗줄 숫자 없음, 댓글은 제목 옆 숫자만 — 2026-11-12)
        · `compact` + `topLine`(가젯 모바일 뉴스형 카드 — 사용자 2026-12-10 「핫딜 게시판 목록처럼」): 윗줄(줄 폭 전체, 사진보다 위) = 왼쪽 칩[딜 배지 + 말머리(없으면 흐린 「일반」)] | 얇은 세로선 | 상점 아이콘 + 몰 이름 …… 오른쪽 끝 날짜
          → 사진 + 제목(한 줄) / 가격.
        · `compact`(가젯): 사진 · 배지 · 제목(한 줄 말줄임 — 새 글 N 은 잘리지 않음, N 은 가젯 설정 `newBadge` 로 끔) / 몰 이름(6자 넘으면 「…」) · 가격 한 줄 — 말머리·메타 줄·수정 이력 배지·「배송비 모름」 없이 좁게(이전 모양 그대로). 제휴 배지는 딜마다 — `deal.affiliateCommission`(그 제휴 링크 규칙이 「수수료 받는 중」)이면 「제휴·수수료」, 아니면 「제휴」 제목은 15px(×글자 배율) 굵게 — 최신글·뉴스 둘째 줄과 같은 크기(사용자 2026-12-12).
    -->
    <NuxtLink
        v-if="!compact"
        :to="UtilPost.link(row.id, linkQuery)"
        :aria-current="current ? 'page' : undefined"
        class="block px-4 py-3 hover:bg-surface-50 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary md:px-1 dark:hover:bg-surface-900"
        :class="over ? 'opacity-55' : ''"
        :data-deal-view="deal?.view"
        data-testid="hotdeal-row"
    >
        <div class="mb-1.5 flex items-center justify-between gap-2" data-testid="hotdeal-row-top">
            <div class="flex min-w-0 flex-wrap items-center gap-x-1.5 gap-y-1">
                <PostRowChips :row="row" general>
                    <template v-if="deal" #default><HotdealBadges :deal="deal" /></template>
                </PostRowChips>
                <template v-if="deal?.storeName">
                    <span class="h-[11px] w-px shrink-0 bg-hairline-strong" aria-hidden="true" />
                    <span class="inline-flex min-w-0 items-center gap-1 text-xs leading-none text-muted-color" data-testid="hotdeal-row-store">
                        <i class="pi pi-shop text-[0.6875rem]" aria-hidden="true" />
                        <span class="sr-only">{{ t('hotdeal.storeNav') }}</span>
                        <span class="max-w-[10rem] truncate">{{ deal.storeName }}</span>
                    </span>
                </template>
            </div>
            <!-- 데스크톱만 — 모바일은 추천·조회를 작성자 줄의 날짜 왼쪽에(사용자 2026-11-12) -->
            <PostRowStats :row="row" class="ml-auto max-md:hidden" />
        </div>
        <div class="flex items-start gap-3">
            <HotdealThumb :url="deal?.image?.url ?? row.thumbnailUrl" class="size-16 md:size-[4.5rem]" />
            <div class="min-w-0 flex-1">
                <p class="line-clamp-2 text-sm leading-snug">
                    <PostRowTitle :row="row" :new-post-hours="newPostHours" :show-prefix="false" :chips="false" />
                </p>
                <p v-if="deal" class="mt-1 flex min-w-0 flex-wrap items-baseline gap-x-2">
                    <HotdealPriceLine :deal="deal" shipping />
                </p>
                <!-- 데스크톱 — 작성자 줄은 사진 옆 칸 안 -->
                <p class="mt-1 flex flex-wrap items-center gap-x-1.5 text-xs text-muted-color max-md:hidden">
                    <PostAuthorLabel :author="author" avatar menu />
                    <span aria-hidden="true">·</span>
                    <PostListDate :iso="row.createdAt" :mode="dateDisplay" />
                    <span aria-hidden="true">·</span>
                    <span>{{ t('hotdeal.commentsShort', { n: row.commentCount }) }}</span>
                </p>
            </div>
        </div>
        <!-- 모바일 — 작성자 줄을 사진 밑까지 줄 폭 전체로, 오른쪽 끝에 추천 · 조회 · 날짜(댓글 수는 제목 옆 숫자만 — 사용자 2026-11-12) -->
        <p class="mt-2 flex items-center gap-x-1.5 text-xs text-muted-color md:hidden" data-testid="hotdeal-row-author-mobile">
            <PostAuthorLabel :author="author" avatar menu class="min-w-0" />
            <!-- 날짜는 닉네임 바로 오른쪽, 추천·조회는 오른쪽 끝(사용자 2026-11-12 — 게시판 목록과 같게) -->
            <span aria-hidden="true">·</span>
            <PostListDate :iso="row.createdAt" :mode="dateDisplay" class="shrink-0" />
            <PostRowStats :row="row" class="ml-auto" />
        </p>
    </NuxtLink>
    <!-- 가젯 모바일 뉴스형 카드 — 윗줄 [배지 …… 날짜] → 사진 + 제목 / 몰 이름 · 가격 -->
    <NuxtLink
        v-else-if="topLine"
        :to="UtilPost.link(row.id, linkQuery)"
        class="block py-2.5 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
        :class="over ? 'opacity-55' : ''"
        :data-deal-view="deal?.view"
        data-testid="hotdeal-row"
    >
        <div class="mb-1.5 flex min-w-0 items-center gap-2" data-testid="hotdeal-row-top">
            <div class="flex min-w-0 items-center gap-x-1.5">
                <PostRowChips :row="row" general>
                    <template v-if="deal" #default><HotdealBadges :deal="deal" :revision="false" :short-affiliate="!deal.affiliateCommission" /></template>
                </PostRowChips>
                <template v-if="deal?.storeName">
                    <span class="h-[11px] w-px shrink-0 bg-hairline-strong" aria-hidden="true" />
                    <span class="inline-flex min-w-0 items-center gap-1 text-xs leading-none text-muted-color" data-testid="hotdeal-row-store">
                        <i class="pi pi-shop text-[0.6875rem]" aria-hidden="true" />
                        <span class="sr-only">{{ t('hotdeal.storeNav') }}</span>
                        <span class="min-w-0 truncate">{{ deal.storeName }}</span>
                    </span>
                </template>
            </div>
            <PostListDate v-if="date" :iso="row.createdAt" :mode="dateDisplay" class="ml-auto shrink-0 text-xs text-muted-color" data-testid="hotdeal-row-date" />
        </div>
        <div class="flex items-start gap-3">
            <HotdealThumb v-if="thumb" :url="deal?.image?.url ?? row.thumbnailUrl" class="size-12" />
            <div class="min-w-0 flex-1">
                <p class="flex min-w-0 items-center text-[0.9375rem] font-bold leading-snug">
                    <PostRowTitle :row="row" :new-post-hours="newPostHours" :show-prefix="false" :pinned-mark="false" :comment-count="false" truncate class="min-w-0 flex-1" />
                </p>
                <p v-if="deal" class="mt-1 flex min-w-0 flex-wrap items-baseline gap-x-2">
                    <HotdealPriceLine :deal="deal" shipping compact />
                </p>
            </div>
        </div>
    </NuxtLink>
    <NuxtLink
        v-else
        :to="UtilPost.link(row.id, linkQuery)"
        class="flex items-start gap-3 py-2 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
        :class="over ? 'opacity-55' : ''"
        :data-deal-view="deal?.view"
        data-testid="hotdeal-row"
    >
        <HotdealThumb v-if="thumb" :url="deal?.image?.url ?? row.thumbnailUrl" class="size-12" />
        <div class="min-w-0 flex-1">
            <!-- 한 줄 — 배지는 그대로, 제목 글자만 말줄임(끝의 새 글 N 은 늘 보인다 — 사용자 2026-12-03) -->
            <p class="flex min-w-0 items-center text-[0.9375rem] font-bold leading-snug">
                <HotdealBadges v-if="deal" :deal="deal" :revision="false" :short-affiliate="!deal.affiliateCommission" class="mr-1 shrink-0" />
                <PostRowTitle :row="row" :new-post-hours="newPostHours" :show-prefix="false" :pinned-mark="false" :comment-count="false" truncate class="min-w-0 flex-1" />
            </p>
            <p v-if="deal" class="mt-1 flex min-w-0 flex-wrap items-baseline gap-x-2">
                <!-- 몰 이름 — 6자까지, 넘으면 「…」(전체는 title — 사용자 2026-12-03) -->
                <span class="max-w-[10rem] truncate text-xs text-muted-color" :title="storeShort !== deal.storeName ? deal.storeName : undefined">{{ storeShort }}</span>
                <HotdealPriceLine :deal="deal" shipping compact />
                <!-- 가젯 설정 「날짜 보이기」(`dates`) — 가격 줄 오른쪽 끝(알뜰구매 2026-12-04) -->
                <PostListDate v-if="date" :iso="row.createdAt" :mode="dateDisplay" class="ml-auto shrink-0 text-xs text-muted-color" data-testid="hotdeal-row-date" />
            </p>
        </div>
    </NuxtLink>
</template>

<script setup lang="ts">
import type { LocationQueryRaw } from 'vue-router';
import type { BoardDateDisplay } from '~/composables/board/api/useBoardApi.types';
import type { PostRow } from '~/composables/board/api/usePostApi.types';
import UtilHotdeal from '~/utils/util-hotdeal';
import UtilPost from '~/utils/util-post';

interface Props {
    row: PostRow;
    newPostHours: number;
    dateDisplay?: BoardDateDisplay;
    /** 가젯용 좁은 줄 — 말머리·작성자·추천·조회·시각 줄을 뺀다 */
    compact?: boolean;
    /** 좁은 줄의 사진(가젯 설정 `thumbnails` — 기본 켬) */
    thumb?: boolean;
    /** 좁은 줄의 날짜(가젯 설정 `dates` — 가젯 기본 켬, 가격 줄 오른쪽 끝) */
    date?: boolean;
    /** 글 링크에 붙일 목록 문맥 쿼리(post-detail-board-list-contract) — 게시판 목록·글 상세 아래 목록만 */
    linkQuery?: LocationQueryRaw | null;
    /** 지금 보는 글(글 상세 아래 목록) — 링크에 `aria-current="page"`(바탕 강조는 줄을 감싼 목록이 준다) */
    current?: boolean;
    /** 좁은 줄의 윗줄 모양(가젯 모바일 뉴스형 카드) — 배지 …… 날짜를 사진 위 한 줄로 */
    topLine?: boolean;
}

const props = withDefaults(defineProps<Props>(), { dateDisplay: 'STANDARD', compact: false, thumb: true, date: false, linkQuery: null, current: false, topLine: false });

const { t } = useI18n();
const deal = computed(() => props.row.deal ?? null);
const over = computed(() => (deal.value ? UtilHotdeal.isOver(deal.value.view) : false));
/** 가젯 줄의 몰 이름 — 6자 넘으면 여섯 글자 + 「…」(글자는 코드 포인트로 센다) */
const STORE_SHORT_MAX = 6;
const storeShort = computed(() => {
    const chars = Array.from(deal.value?.storeName ?? '');
    return chars.length > STORE_SHORT_MAX ? `${chars.slice(0, STORE_SHORT_MAX).join('')}…` : chars.join('');
});
/** 사업자 글이면 상호 + 「사업자」 */
const author = computed(() => UtilHotdeal.authorOf(props.row.author, deal.value));
</script>
