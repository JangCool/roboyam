<template>
    <!--
        하이라이트 가젯(`HIGHLIGHT`) — 운영자가 고른 글(관리자 하이라이트)을 크게 보이는 영역. 무엇을 보일지는 관리 화면의 하이라이트가 정하고, 가젯은 모양만 정한다.
          · 첫 글 크게(`lead: HERO`, 기본형·다음식): 큰 글(사진 + 큰 제목 + 요약 + 메타 — 칸이 좁으면 사진이 위) → 나머지는 두 열 목록(제목 + 작은 사진).
          · 첫 글 크게 + 템플릿이 `heroSplit` 을 고름(아이로빗): 칸이 40rem 이상이면 큰 글(사진 + 제목 + 한 줄 요약 + 메타) 왼쪽 · 나머지 오른쪽 목록(작은 사진 + 제목·추천 + 메타).
            좁으면(40rem 미만) 설정 `narrow` 대로 — 기본(`DEFAULT`)은 위아래(큰 글 위 · 사진 목록 아래), `LIST`(home-news-contract)는 큰 글(3:1 사진 · 굵은 제목 한 줄 · 소개 글 두 줄 · [댓글 …… 게시판 · 추천])
            + 아래 글자 줄(제목 댓글 수 …… 게시판 [추천 고정 칸], 닉네임 없음). `LIST` 의 두 모양은 칸 폭 컨테이너 쿼리로 하나만 보인다(숨은 쪽은 `display:none` 이라 높이 재기·사진 받기에서 빠진다).
            한 열(모바일) + 템플릿 한 열 모양 `mobile.highlightScroll`(아이로빗): 모든 글을 옆으로 밀어 넘기는 슬라이드(한 장 88% — 낮은 5:2 사진 + 두 줄 제목 + 메타, 2026-11-05).
          · 첫 글 크게 아님(`lead: NONE`, 네이버형): 사진 왼쪽 + 굵은 제목 + 요약 + 메타가 한 행씩 쌓인다.
        운영자가 적은 노출 제목·요약·대표 이미지가 있으면 그것을 쓴다(없으면 글 제목·요약 없음·글 썸네일). 비었는데 영역 유지가 꺼져 있으면 템플릿이 자리째 뺀다.
        격자 모양(한 열 아님)에서는 글이 모자라도 설정 `count` 만큼 다 찼을 때의 모양·높이를 지킨다 — 보이지 않는 자리 칸(`UtilGadgetGhost`), 비었으면 빈 문구를 그 위에 겹친다(사용자 2026-12-02).
        community 와 다른 점: 찬성·반대 의견 슬라이드(`debate`)는 옮기지 않았다(토론은 글 상세에 있다 — `post-debate-contract.md`).
        찬반 토론 글(feed-debate-counts-contract, 사용자 2026-11-10 시안): 사진 안 위쪽 폭 전체 띠(`GadgetDebateBand` — 큰 사진은 이름표 포함 「찬 0 · 반 3 · 중 3」, 작은 사진은 색 숫자만 + 툴팁).
        사진을 그리지 않는 줄은 띠 대신 메타 줄(게시판 이름 다음)에 글자 색으로. 메타 줄 = 게시판 이름 → 추천 → 댓글 → 오른쪽 끝 [아바타 · 닉네임] · 날짜(조회수는 넣지 않는다).
        아이로빗 오른쪽 작은 목록 줄은 추천을 제목 줄 오른쪽 끝으로(제목은 추천 칸 앞에서 두 줄 말줄임 — 사용자 2026-11-10 추가 결정). 작성자는 가젯 설정 「작성자 보이기」(`showAuthor`, 기본 켬)를 따른다.
        마우스 올림 효과(설정 `hover`, `main.css`): 목록 줄(오른쪽 작은 목록 · 두 열 목록 · 행)은 옅은 바탕(`gadget-hover`), 큰 글·슬라이드(사진 카드)는 제목 밑줄(`gadget-hover-photo`) — 줄 모양은 그대로.
    -->
    <GadgetFrame :gadget="gadget" :empty="gadget.empty || real.length === 0" empty-icon="pi pi-star" :ghost="fillOn" :plain="newsCards">
        <!-- 모바일 뉴스형 카드(유형 `cardStyle`, 한 열에서만 — 최신글 가젯과 같은 카드, 시안 B안 2026-12-10): 글마다 카드, 운영자 노출 제목·요약·대표 이미지를 쓴다 -->
        <ul v-if="newsCards" class="m-0 flex list-none flex-col gap-2.5 p-0 pt-1" data-testid="home-highlight-news-list">
            <!-- 첫 글은 대표 글(`featured` — 큰 사진 · 「대표 추천」 배지 · 주 색상 테두리, 사용자 2026-12-10 「첫 항목은 나머지와 구분」) -->
            <GadgetPostNewsCard v-for="(h, i) in picks" :key="h.id" :item="UtilGadgetNewsCard.fromHighlight(h)" :featured="i === 0 && picks.length > 1" />
        </ul>
        <!-- 한 열(모바일) + 템플릿 한 열 모양(아이로빗) — 모든 글을 옆으로 밀어 넘기는 슬라이드(한 장씩 스냅, 다음 장이 조금 보인다). 사진은 낮게(5:2) 해 화면을 덜 차지한다(2026-11-05 사용자 결정) -->
        <!--
            모바일 목록형(템플릿 `mobile.listRows`) — 최신글 줄과 같은 틀(사용자 2026-11-19 「아추 최신글처럼」): 줄마다 선 · 위아래 10px · 왼쪽 사진 칸(64 × 48, 4:3) +
            제목 한 줄(살짝 굵게 500 · 댓글 수) + 정보 줄(게시판 · 시간 …… 추천). 사진이 없으면 최신글처럼 게시판 이모지, 없으면 옅은 첫 글자
        -->
        <ul v-else-if="listRows" class="m-0 list-none p-0" data-testid="home-highlight-rows">
            <li v-for="h in picks" :key="h.id" class="border-b border-surface last:border-b-0">
                <FoldedRow :reason="foldOf(h)" kind="post" class="py-2.5 text-sm" hide-class="pb-2">
                    <NuxtLink :to="`/posts/${h.post.id}`" class="gadget-hover flex items-start gap-3 py-2.5 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary" data-testid="home-highlight-row">
                        <GadgetThumb
                            v-if="cfg.thumbs !== 'NONE'"
                            :src="imageOf(h)"
                            :variant="variantOf(h)"
                            ratio="4 / 3"
                            :letter="boardLetterOf(h)"
                            :letter-color="h.post.board.color"
                            :emoji="h.post.board.emoji ?? null"
                            class="w-16 shrink-0"
                        />
                        <div class="min-w-0 flex-1">
                            <!-- 제목만 말줄임 칸에서 자르고 댓글 수는 그 밖(`shrink-0`) — 긴 제목에서 댓글 수가 같이 잘리지 않게(2026-12-01) -->
                            <p class="m-0 flex items-end text-[0.9375rem] font-medium leading-snug">
                                <span class="min-w-0 line-clamp-1 break-words">{{ titleOf(h) }}</span>
                                <span v-if="h.post.commentCount > 0" class="ml-1 shrink-0 whitespace-nowrap">
                                    <span class="text-xs font-semibold text-primary"><span class="sr-only">{{ t('home.commentCount', { n: h.post.commentCount }) }}</span><span aria-hidden="true">{{ h.post.commentCount }}</span></span>
                                </span>
                            </p>
                            <p class="m-0 mt-1.5 flex items-center gap-x-1 text-xs text-muted-color">
                                <span class="min-w-0 truncate">{{ localizedName(h.post.board.name, h.post.board.nameEn) }}</span>
                                <span aria-hidden="true">·</span>
                                <PostListDate :iso="h.post.createdAt" :mode="display.dateDisplay" class="shrink-0" />
                                <PostRowStats :row="h.post" :views="false" class="ml-auto" />
                            </p>
                        </div>
                    </NuxtLink>
                </FoldedRow>
            </li>
        </ul>
        <ul v-else-if="split && cfg.lead === 'HERO' && restScroll" class="gadget-scroll-row pt-1" :style="SLIDE" :aria-label="t('home.scrollRowLabel', { name: gadget.title })" data-testid="home-highlight-slides">
            <li v-for="h in picks" :key="h.id">
                <FoldedRow :reason="foldOf(h)" kind="post" class="py-3 text-sm" hide-class="pb-2">
                    <NuxtLink :to="`/posts/${h.post.id}`" class="gadget-hover-photo block rounded-lg pb-1 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary" data-testid="home-highlight-slide">
                        <GadgetThumb v-if="cfg.thumbs !== 'NONE'" :src="imageOf(h)" :variant="variantOf(h)" ratio="5 / 2" class="w-full">
                            <GadgetDebateBand v-if="h.post.debate" :debate="h.post.debate" size="lg" />
                        </GadgetThumb>
                        <p class="gadget-hover-title mt-2 line-clamp-2 break-words text-base font-bold leading-snug tracking-tight"><PostPurchaseChip :row="h.post" inline />{{ titleOf(h) }}</p>
                        <GadgetHighlightMeta :post="h.post" :debate="cfg.thumbs === 'NONE'" :author="cfg.showAuthor" class="mt-1.5" />
                    </NuxtLink>
                </FoldedRow>
            </li>
        </ul>

        <!-- 템플릿이 `heroSplit` 을 고를 때(아이로빗) — 칸이 40rem 이상이면 큰 글 왼쪽 + 사진 목록 오른쪽. 좁으면 기본은 큰 글 위 · 목록 아래 한 열, `narrow: LIST` 면 큰 글 + 글자 줄 -->
        <div v-else-if="split && cfg.lead === 'HERO' && first" class="pb-1 pt-1" data-testid="home-highlight-split">
            <!-- 좁은 칸(40rem 미만) 「큰 글 + 글자 줄」(`narrow: LIST`): 1번 = 3:1 사진 밑에 굵은 제목 한 줄 + 소개 글 두 줄 + [댓글 …… 게시판 · 추천] → 2번부터 = 제목 댓글 수 …… 게시판 [추천 고정 칸] -->
            <div v-if="narrowList" class="@min-[40rem]:hidden" data-testid="home-highlight-stack">
                <FoldedRow :reason="foldOf(first)" kind="post" class="py-3 text-sm" hide-class="pb-2">
                    <NuxtLink v-bind="ghostAttrs(first)" :to="`/posts/${first.post.id}`" class="gadget-hover-photo block rounded-lg focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary" data-testid="home-highlight-cover">
                        <GadgetThumb v-if="cfg.thumbs !== 'NONE'" :src="imageOf(first)" :variant="variantOf(first)" ratio="3 / 1" class="w-full rounded-lg">
                            <GadgetDebateBand v-if="first.post.debate" :debate="first.post.debate" size="lg" />
                        </GadgetThumb>
                        <p class="gadget-hover-title m-0 mt-2 line-clamp-1 break-words text-base font-bold leading-snug tracking-tight"><PostPurchaseChip :row="first.post" inline />{{ titleOf(first) }}</p>
                        <!-- 소개 글 = 하이라이트 요약(`summary`, 운영자가 적는 값) — 없으면 줄 없음 -->
                        <p v-if="first.summary" class="m-0 mt-1 line-clamp-2 text-[0.8125rem] leading-snug text-muted-color" data-testid="home-highlight-stack-summary">{{ first.summary }}</p>
                        <div class="mt-1 flex items-center gap-2">
                            <!-- 왼쪽 [댓글] …… 오른쪽 끝 게시판 이름 · 추천(아래 글자 줄과 같은 자리, 닉네임·날짜 없음 — 사용자 2026-11-15 추천을 오른쪽 끝으로) -->
                            <GadgetHighlightMeta :post="first.post" order="author" :board="false" :likes="false" :debate="cfg.thumbs === 'NONE'" :author="false" :date="false" class="min-w-0" />
                            <span class="ml-auto shrink-0 text-xs font-semibold" :class="UtilBoard.textStyle(first.post.board.color) ? '' : 'text-primary'" :style="UtilBoard.textStyle(first.post.board.color)">{{ localizedName(first.post.board.name, first.post.board.nameEn) }}</span>
                            <GadgetHighlightMeta tag="span" :post="first.post" order="author" :board="false" :comments="false" :author="false" :date="false" class="w-10 shrink-0 justify-end" />
                        </div>
                    </NuxtLink>
                </FoldedRow>
                <ul v-if="rest.length" class="m-0 mt-1.5 list-none border-t border-surface p-0 pt-1" data-testid="home-highlight-lines">
                    <li v-for="h in rest" :key="h.id" v-bind="ghostAttrs(h)">
                        <FoldedRow :reason="foldOf(h)" kind="post" class="py-2 text-sm" hide-class="pb-1">
                            <NuxtLink :to="`/posts/${h.post.id}`" class="gadget-hover flex items-center gap-2 py-1 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary">
                                <!-- 제목 · 댓글 수 …… 게시판(게시판 표시색 · 없으면 주 색상) · 추천(오른쪽 끝 고정 폭 칸, 오른쪽 맞춤 — 사용자 2026-11-15) -->
                                <FeedDebateCounts v-if="h.post.debate" :debate="h.post.debate" class="shrink-0 text-xs" />
                                <span class="min-w-0 truncate text-[0.9375rem] leading-snug"><PostPurchaseChip :row="h.post" inline />{{ titleOf(h) }}</span>
                                <span v-if="h.post.commentCount > 0" class="-ml-1 shrink-0 text-xs font-semibold text-primary"><span class="sr-only">{{ t('home.commentCount', { n: h.post.commentCount }) }}</span><span aria-hidden="true">{{ h.post.commentCount }}</span></span>
                                <span class="ml-auto shrink-0 text-xs font-semibold" :class="UtilBoard.textStyle(h.post.board.color) ? '' : 'text-primary'" :style="UtilBoard.textStyle(h.post.board.color)">{{ localizedName(h.post.board.name, h.post.board.nameEn) }}</span>
                                <GadgetHighlightMeta tag="span" :post="h.post" order="author" :board="false" :comments="false" :author="false" :date="false" class="w-10 shrink-0 justify-end" />
                            </NuxtLink>
                        </FoldedRow>
                    </li>
                </ul>
            </div>

            <!-- 큰 글 왼쪽 + 나머지 오른쪽 사진 목록(넓은 칸). 칸이 40rem 보다 좁으면 큰 글 위 · 목록 아래 한 열(`narrow: LIST` 면 숨기고 위 모양) -->
            <div class="gap-x-7 @min-[40rem]:grid-cols-[minmax(0,1.1fr)_minmax(0,1fr)]" :class="narrowList ? 'hidden @min-[40rem]:grid' : 'grid'">
                <FoldedRow :reason="foldOf(first)" kind="post" class="py-3 text-sm" hide-class="pb-2">
                    <NuxtLink v-bind="ghostAttrs(first)" :to="`/posts/${first.post.id}`" class="gadget-hover-photo block rounded-lg pb-3 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary @min-[40rem]:pb-0" data-testid="home-highlight-hero">
                        <GadgetThumb v-if="cfg.thumbs !== 'NONE'" :src="imageOf(first)" :variant="variantOf(first)" ratio="16 / 9" class="w-full">
                            <GadgetDebateBand v-if="first.post.debate" :debate="first.post.debate" size="lg" />
                        </GadgetThumb>
                        <p class="gadget-hover-title mt-3.5 line-clamp-2 break-words text-lg font-bold leading-snug tracking-tight @min-[40rem]:text-xl"><PostPurchaseChip :row="first.post" inline />{{ titleOf(first) }}</p>
                        <p v-if="first.summary" class="mt-1.5 line-clamp-1 text-sm text-muted-color" data-testid="home-highlight-summary">{{ first.summary }}</p>
                        <GadgetHighlightMeta :post="first.post" :debate="cfg.thumbs === 'NONE'" :author="cfg.showAuthor" class="mt-2" />
                    </NuxtLink>
                </FoldedRow>
                <ul v-if="rest.length" class="m-0 flex list-none flex-col border-t border-surface p-0 @min-[40rem]:border-t-0" data-testid="home-highlight-list">
                    <li v-for="h in rest" :key="h.id" v-bind="ghostAttrs(h)" class="border-b border-surface last:border-b-0 @min-[40rem]:first:-mt-3 @min-[40rem]:last:-mb-3">
                        <FoldedRow :reason="foldOf(h)" kind="post" class="py-3 text-sm" hide-class="pb-2">
                            <NuxtLink :to="`/posts/${h.post.id}`" class="gadget-hover flex items-center gap-3.5 py-2.5 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary">
                                <!-- 사진 안 모서리 작은 라벨(사용자 2026-11-10 최종 — 사진을 덜 가리게): 오른쪽 위 = 찬반 색 숫자(`GadgetDebateBand` sm), 왼쪽 아래 = 게시판 이름 -->
                                <GadgetThumb v-if="cfg.thumbs === 'ALL'" :src="imageOf(h)" :variant="variantOf(h)" ratio="16 / 10" class="w-[5.5rem] shrink-0">
                                    <GadgetDebateBand v-if="h.post.debate" :debate="h.post.debate" />
                                    <!-- 게시판 이름 라벨 — 게시판 표시색 그대로(말머리·게시판 칩과 같은 `tagStyle`: 같은 색 옅은 바탕 + 읽히게 보정한 글자색, 사용자 2026-11-10). 색이 없으면 흰 바탕 기본 글자 -->
                                    <span
                                        class="absolute bottom-[3px] left-[3px] max-w-[calc(100%-6px)] truncate rounded-[3px] px-1 text-[0.625rem] font-semibold leading-[14px]"
                                        :class="UtilBoard.tagStyle(h.post.board.color) ? '' : 'bg-surface-0 text-color dark:bg-surface-900'"
                                        :style="UtilBoard.tagStyle(h.post.board.color)"
                                        data-testid="home-highlight-board-label"
                                        >{{ localizedName(h.post.board.name, h.post.board.nameEn) }}</span
                                    >
                                </GadgetThumb>
                                <div class="min-w-0 flex-1">
                                    <!-- 제목(폭 전체, 두 줄 말줄임) → 아바타·닉네임 → 추천 → 댓글 · 오른쪽 끝 날짜(사용자 2026-11-10 최종 — 등급 뱃지는 뺀다) -->
                                    <p class="m-0 line-clamp-2 break-words text-sm font-semibold leading-snug"><PostPurchaseChip :row="h.post" inline />{{ titleOf(h) }}</p>
                                    <GadgetHighlightMeta :post="h.post" order="author" :board="cfg.thumbs !== 'ALL'" :debate="cfg.thumbs !== 'ALL'" :author="cfg.showAuthor" class="mt-1.5" />
                                </div>
                            </NuxtLink>
                        </FoldedRow>
                    </li>
                </ul>
            </div>
        </div>

        <template v-else-if="cfg.lead === 'HERO' && first">
            <FoldedRow :reason="foldOf(first)" kind="post" class="py-3 text-sm" hide-class="pb-2">
                <NuxtLink
                    v-bind="ghostAttrs(first)"
                    :to="`/posts/${first.post.id}`"
                    class="gadget-hover-photo grid gap-3 pb-4 pt-2 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary @min-[30rem]:gap-[1.125rem]"
                    :class="[cfg.thumbs === 'NONE' ? '' : '@min-[30rem]:grid-cols-[minmax(0,13rem)_minmax(0,1fr)]', rest.length ? 'border-b border-surface' : '']"
                    data-testid="home-highlight-hero"
                >
                    <GadgetThumb v-if="cfg.thumbs !== 'NONE'" :src="imageOf(first)" :variant="variantOf(first)" ratio="16 / 10" class="w-full">
                        <GadgetDebateBand v-if="first.post.debate" :debate="first.post.debate" size="lg" />
                    </GadgetThumb>
                    <div class="min-w-0">
                        <p class="gadget-hover-title line-clamp-3 break-words text-lg font-bold leading-snug tracking-tight @min-[30rem]:text-xl"><PostPurchaseChip :row="first.post" inline />{{ titleOf(first) }}</p>
                        <p v-if="first.summary" class="mt-2 line-clamp-3 text-sm leading-relaxed text-muted-color">{{ first.summary }}</p>
                        <GadgetHighlightMeta :post="first.post" :debate="cfg.thumbs === 'NONE'" :author="cfg.showAuthor" class="mt-2" />
                    </div>
                </NuxtLink>
            </FoldedRow>
            <ul v-if="rest.length" class="m-0 grid list-none p-0 @min-[36rem]:grid-cols-2 @min-[36rem]:gap-x-6" data-testid="home-highlight-list">
                <li v-for="h in rest" :key="h.id" v-bind="ghostAttrs(h)" class="border-b border-surface last:border-b-0">
                    <FoldedRow :reason="foldOf(h)" kind="post" class="py-3 text-sm" hide-class="pb-2">
                        <NuxtLink :to="`/posts/${h.post.id}`" class="gadget-hover flex items-start gap-3 py-3 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary">
                            <div class="min-w-0 flex-1">
                                <p class="line-clamp-2 break-words text-[0.9375rem] leading-snug"><PostPurchaseChip :row="h.post" inline />{{ titleOf(h) }}</p>
                                <GadgetHighlightMeta :post="h.post" :debate="!(cfg.thumbs === 'ALL' && hasImage(h))" :author="cfg.showAuthor" class="mt-1" />
                            </div>
                            <GadgetThumb v-if="cfg.thumbs === 'ALL' && hasImage(h)" :src="imageOf(h)" :variant="variantOf(h)" ratio="3 / 2" class="w-24 shrink-0">
                                <GadgetDebateBand v-if="h.post.debate" :debate="h.post.debate" />
                            </GadgetThumb>
                        </NuxtLink>
                    </FoldedRow>
                </li>
            </ul>
        </template>

        <!-- 행 — 사진 왼쪽 + 굵은 제목 + 요약 + 메타 -->
        <ul v-else class="m-0 list-none p-0" data-testid="home-highlight-list">
            <li v-for="(h, i) in picks" :key="h.id" v-bind="ghostAttrs(h)" class="border-b border-surface last:border-b-0">
                <FoldedRow :reason="foldOf(h)" kind="post" class="py-3 text-sm" hide-class="pb-2">
                    <NuxtLink :to="`/posts/${h.post.id}`" class="gadget-hover flex items-start gap-3 py-3 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary md:gap-3.5">
                        <GadgetThumb v-if="rowThumb(i)" :src="imageOf(h)" :variant="variantOf(h)" ratio="132 / 86" class="w-24 shrink-0 md:w-[8.25rem]">
                            <GadgetDebateBand v-if="h.post.debate" :debate="h.post.debate" />
                        </GadgetThumb>
                        <div class="min-w-0 flex-1">
                            <p class="line-clamp-2 break-words text-base font-bold leading-snug tracking-tight md:text-lg"><PostPurchaseChip :row="h.post" inline />{{ titleOf(h) }}</p>
                            <p v-if="h.summary" class="mt-0.5 hidden truncate text-sm text-muted-color @min-[28rem]:block" data-testid="home-highlight-summary">{{ h.summary }}</p>
                            <GadgetHighlightMeta :post="h.post" :debate="!rowThumb(i)" :author="cfg.showAuthor" class="mt-1" />
                        </div>
                    </NuxtLink>
                </FoldedRow>
            </li>
        </ul>
    </GadgetFrame>
</template>

<script setup lang="ts">
import type { Gadget, HomeHighlight } from '~/composables/gadget/api/useGadgetApi.types';
import UtilGadget from '~/utils/util-gadget';
import UtilGadgetGhost from '~/utils/util-gadget-ghost';
import UtilGadgetNewsCard from '~/utils/util-gadget-news-card';
import UtilBoard from '~/utils/util-board';

interface Props {
    gadget: Gadget;
}

const props = withDefaults(defineProps<Props>(), {});

const { t } = useI18n();
const { localizedName } = useLocalizedName();

const overrides = useBlockOverrides();
const options = useGadgetLookOptions();
/** 큰 글 왼쪽 + 나머지 오른쪽 목록 — 템플릿이 고른 세부 모양(기본 false) */
const split = options.heroSplit;
/** 한 열(모바일)이고 템플릿이 골랐을 때만 — 나머지 글은 가로로 미는 카드 줄 · 큰 글 사진은 카드 끝까지 */
const stacked = useGadgetStacked();
const restScroll = computed(() => stacked.value && options.mobile.highlightScroll);
/** 모바일 목록형(템플릿 `mobile.listRows`, 한 열일 때만) — 켜면 큰 글·슬라이드 대신 글 줄 */
const listRows = useGadgetListRows();
const { display } = useBoardDisplay();
/** 사진 없는 줄의 빈 썸네일 글자 — 게시판 이름 첫 글자 하나(최신글 줄과 같다) */
function boardLetterOf(h: HomeHighlight): string {
    return (Array.from(localizedName(h.post.board.name, h.post.board.nameEn).trim())[0] ?? '?').toUpperCase();
}
/** 슬라이드 한 장 폭 — 다음 장이 조금 보여 밀 수 있다는 걸 알린다 */
const SLIDE = { '--row-item': '88%' };

const cfg = computed(() => UtilGadget.highlightConfig(props.gadget.config));
/** 좁은 칸을 「큰 글 + 글자 줄」로(`narrow: LIST`) — 기본은 위아래 한 열 */
const narrowList = computed(() => cfg.value.narrow === 'LIST');
/** 모바일 뉴스형 카드(유형 `cardStyle` + 한 열) — 큰 글·슬라이드·목록형 줄보다 먼저 */
const newsCards = computed(() => stacked.value && UtilGadgetNewsCard.on(props.gadget.config));
/** 받은 하이라이트 */
const real = computed(() => UtilGadget.highlights(props.gadget.data));
/**
 * 꽉 찬 높이(사용자 2026-12-02) — 격자 모양(한 열 아님)이면 설정 `count`(1~6, 기본 5 — 서버 `GadgetConfigs`)만큼 다 찼을 때의 모양을 지킨다:
 * 모자란 칸은 마지막 칸을 본뜬 보이지 않는 자리 칸, 하나도 없으면 가짜 칸(요약 있음)으로 「큰 글 1 + 나머지 count-1 줄」을 그대로 그린다(모양마다 같은 마크업 — 큰 글 왼쪽·좁은 칸 `LIST`·첫 글 크게 아님 모두).
 * 빈 문구는 그 위에 겹친다(`GadgetFrame` `ghost`). 한 열(목록형·슬라이드)은 받은 칸만
 */
const fillOn = useGadgetFillRows();
const fill = computed(() => UtilGadgetGhost.fill(real.value, UtilGadgetGhost.count(props.gadget.config, 'count', { initial: 5, min: 1, max: 6 }), fillOn.value, UtilGadgetGhost.highlight));
const picks = computed(() => fill.value.rows);
const first = computed(() => picks.value[0] ?? null);
const rest = computed(() => picks.value.slice(1));
/** 자리 칸의 속성(보이지 않게·포커스 없이) */
function ghostAttrs(h: HomeHighlight) {
    return UtilGadgetGhost.attrs(fill.value.ghosts.has(h));
}

/** 노출 제목 — 운영자가 적은 것, 없으면 글 제목 */
function titleOf(h: HomeHighlight): string {
    return h.title ?? h.post.title;
}

/** 대표 이미지가 있는 칸인가(자리 칸도 본뜬 칸 그대로 — 사진 칸 크기를 지킨다) */
function hasImage(h: HomeHighlight): boolean {
    return Boolean(h.imageUrl ?? h.post.thumbnailUrl);
}

/** 대표 이미지 — 운영자가 올린 것, 없으면 글 썸네일. 자리 칸은 그림을 받지 않는다(같은 크기 빈 썸네일) */
function imageOf(h: HomeHighlight): string | null {
    if (fill.value.ghosts.has(h)) return null;
    return h.imageUrl ?? h.post.thumbnailUrl;
}

/** 사진이 없을 때 빈 썸네일 모양 — 뉴스 게시판 글은 뉴스 면, 그 밖은 일반 글 */
function variantOf(h: HomeHighlight): 'news' | 'default' {
    return UtilBoard.isNews(h.post.board?.slug) ? 'news' : 'default';
}

/** 행 모양에서 그 줄에 사진을 그리는가 — 모두 · 맨 위 글만(첫 줄) */
function rowThumb(i: number): boolean {
    return cfg.value.thumbs === 'ALL' || (cfg.value.thumbs === 'FIRST' && i === 0);
}

/** 접는 까닭 — 차단한 회원·단어의 글이면 접힌 줄 */
function foldOf(h: HomeHighlight) {
    return overrides.blockedOf(h.post.author.memberId, h.post.blocked);
}
</script>
