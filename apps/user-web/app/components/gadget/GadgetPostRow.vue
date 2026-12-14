<template>
    <!--
        홈 글 목록 가젯의 글 한 줄(community `GadgetPostRow` + `GadgetRowMeta`·`GadgetRowTags`) — 줄 모양 5종(헤드라인·순위·기사·촘촘·뉴스형 한 줄)·사진 자리(오른쪽/왼쪽/없음)·표시 칸(게시판·말머리·댓글·시간·작성자·추천)·
        게시판 이름 색(자동 = 게시판 표시색 · 고정 색 · 회색)·순위 번호와 색·제목 줄 수·댓글 수(제목 뒤 숫자 — 제목만 말줄임으로 자르고 숫자는 늘 보인다 / 기사형 말풍선)·NEW/HOT·구입 경로 칩(보통 줄·뉴스형 한 줄 — 점검 D11)·구분선. `hero` 면 첫 글을 크게(큰 사진 + 제목),
        `leadThumb` 면 첫 글을 작은 사진 줄로(`lead: THUMB` — 왼쪽 작은 사진 + 제목 + 메타, 뉴스형 한 줄 목록이면 큰 사진 + 제목 줄 날짜 + 본문 앞부분 두 줄, home-news-contract).
        추천 표시(`likes`, 줄 정보 「추천 수」를 켰을 때): 글자 「추천 n」 · 엄지 아이콘 + 숫자(`GadgetHighlightMeta` 추천만) · 제목 앞 고정 폭 칸(촘촘·뉴스형 한 줄만, 그 밖은 아이콘).
        줄 간격(`rowSpacing`): 두 줄 줄(헤드라인·기사·순위)의 위아래 여백 보통 10px · 좁게 7px.
        차단한 회원·단어의 글은 다른 목록과 같은 접힌 줄(`FoldedRow`) — 순위 칸은 남겨 순서가 밀리지 않는다. 줄 전체가 글 링크라 작성자 이름은 링크가 아니다(`<a>` 중첩 금지).
        마우스 올림 효과(설정 `hover`, `main.css`): 보통 줄은 옅은 바탕(`gadget-hover` — 좌우로 8px 넓힘), 순위 줄은 줄 전체(`gadget-rank-row` — 순위 번호 + 글, 2026-11-16), 큰 글은 제목 밑줄.
    -->
    <!-- 모바일 목록형 인기글(한 줄 촘촘 줄) — 순위 칸과 글 줄을 줄 가운데로 맞춘다(`rankCenter`, 위아래 여백이 같은 한 줄이라 순위가 제목과 수직 가운데) -->
    <li :class="[cfg.dividers ? 'border-b border-surface last:border-b-0' : '', rank !== null ? ['gadget-rank-row flex', rankCenter ? 'items-center' : 'items-start'] : '']" :style="rowVars" data-testid="home-post-row">
        <!-- 모바일 목록형 인기글 — 1~3위 숫자는 빨간색(인기 표시, 사용자 2026-11-19 — 동그라미는 뺐다) -->
        <span
            v-if="rank !== null"
            class="relative w-6 shrink-0 text-left font-extrabold tabular-nums"
            :class="[rankCenter ? 'flex items-center text-[0.9375rem] leading-none' : ['leading-snug', rankSize, rankPad], rank > 3 ? 'text-muted-color' : rankRed ? 'text-red-600 dark:text-red-400' : '']"
            :style="rankRed ? undefined : rankStyle"
            data-testid="home-post-rank"
        >
            <span aria-hidden="true">{{ rank }}</span><span class="sr-only">{{ t('feed.rank', { n: rank }) }}</span>
        </span>
        <div class="min-w-0 flex-1">
            <FoldedRow :reason="foldReason" kind="post" class="py-2.5 text-sm" hide-class="pb-2">
                <!-- 첫 글을 크게 -->
                <NuxtLink v-if="hero" :to="`/posts/${row.id}`" class="gadget-hover-photo block pb-3 pt-1 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary" data-testid="home-post-hero">
                    <GadgetThumb :src="row.thumbnailUrl" :variant="thumbVariant" ratio="16 / 9" class="w-full" />
                    <p class="gadget-hover-title mt-2 line-clamp-2 break-words text-base font-bold leading-snug">
                        <PostPrefixTag v-if="prefixShown" :prefix="row.prefix!" :mode="prefixMode" inline :class="prefixClass" />
                        <span>{{ row.title }}</span>
                    </p>
                    <p class="mt-1 flex flex-wrap items-center gap-x-1 gap-y-0.5 text-xs text-muted-color">
                        <template v-for="(part, i) in metaParts" :key="part">
                            <span v-if="i > 0" aria-hidden="true">·</span>
                            <span v-if="part === 'board'" class="font-semibold" :class="boardClass" :style="boardStyle">{{ boardName }}</span>
                            <PostAuthorLabel v-else-if="part === 'author'" :author="row.author" avatar menu />
                            <GadgetHighlightMeta v-else-if="part === 'likes' && likesIcon" tag="span" :post="row" order="author" :board="false" :comments="false" :author="false" :date="false" />
                            <span v-else-if="part === 'likes'">{{ t('board.likesShort', { n: row.likeCount, like: likeLabel }) }}</span>
                            <span v-else-if="part === 'comments'">{{ t('home.commentCount', { n: row.commentCount }) }}</span>
                            <PostListDate v-else-if="part === 'time'" :iso="row.createdAt" :mode="display.dateDisplay" />
                        </template>
                    </p>
                </NuxtLink>

                <!-- 첫 글 사진 줄 — 뉴스형 한 줄 목록(`LINE`)의 한 열(모바일, 2026-11-15 사용자 「사진이 커서 제목이 안 보인다」): 제목이 맨 위에서 가로를 다 쓰고(한 줄 — 넘치면 …),
                     아래에 줄인 사진 + 본문 앞부분 세 줄(사진 높이 = 세 줄), 그 아래 정보 줄(가로 전체) = 왼쪽 말머리·추천(늘)·댓글 수 …… 오른쪽 날짜 -->
                <NuxtLink v-else-if="leadThumb && rowStyle === 'LINE' && stacked" :to="`/posts/${row.id}`" class="gadget-hover block py-0.5 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary" data-testid="home-post-lead-thumb">
                    <p class="m-0 truncate text-base leading-snug tracking-tight" :class="listRows ? 'font-medium' : 'font-bold'">{{ row.title }}</p>
                    <div class="mt-2 flex items-start gap-3">
                        <!-- 사진 높이 = 본문 세 줄(0.8125rem × 1.375 × 3) — 글자 크기 배율(`--text-scale`)을 같이 곱해 글자를 키워도 세 줄 높이를 따라간다, 폭은 16:10 -->
                        <GadgetThumb :src="row.thumbnailUrl" :variant="thumbVariant" ratio="16 / 10" class="w-[calc(5.375rem*var(--text-scale,1))] shrink-0 rounded-md" />
                        <p v-if="row.excerpt" class="m-0 line-clamp-3 min-w-0 flex-1 text-[0.8125rem] leading-snug text-muted-color" data-testid="home-post-lead-excerpt">{{ row.excerpt }}</p>
                    </div>
                    <!-- 사진 아래 정보 줄(가로 전체) — 왼쪽 말머리(없으면 게시판 이름)·추천·댓글 수 …… 오른쪽 끝 날짜(켠 것만) -->
                    <!-- 추천 수는 줄 정보 옵션과 관계없이 늘 보인다(0 이어도) — 다른 가젯과 같은 엄지 아이콘 + 숫자(2026-11-15 사용자) -->
                    <div class="mt-2 flex items-center gap-2 text-xs text-muted-color" data-testid="home-post-lead-meta">
                        <PostPrefixTag v-if="prefixShown" :prefix="row.prefix!" :mode="prefixMode ?? 'TEXT'" :class="prefixOutline ? 'shrink-0' : 'min-w-0 truncate font-semibold!'" />
                        <span v-else-if="cfg.meta.includes('BOARD')" class="min-w-0 truncate font-semibold" :class="boardClass" :style="boardStyle">{{ boardName }}</span>
                        <GadgetHighlightMeta tag="span" :post="row" order="author" :board="false" :comments="false" :author="false" :date="false" class="shrink-0" />
                        <span v-if="commentNumber" class="inline-flex shrink-0 items-baseline gap-1 font-semibold text-primary"><i class="pi pi-comment text-[0.6875rem]" aria-hidden="true" /><span class="sr-only">{{ t('home.commentCount', { n: row.commentCount }) }}</span><span aria-hidden="true">{{ row.commentCount }}</span></span>
                        <PostListDate v-if="timeShown" :iso="row.createdAt" :mode="display.dateDisplay" class="ml-auto shrink-0" />
                    </div>
                </NuxtLink>

                <!-- 첫 글 작은 사진 줄(`lead: THUMB`). 뉴스형 한 줄 목록(`LINE`)은 사진을 글 세 줄(제목 + 본문 앞부분 두 줄) 높이로 키우고(112px) 제목 줄 = [말머리] 굵은 제목 댓글 수 …… [추천] [날짜], 아래 메타 줄은 두지 않는다 -->
                <NuxtLink v-else-if="leadThumb" :to="`/posts/${row.id}`" class="gadget-hover flex items-center py-0.5 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary" :class="rowStyle === 'LINE' ? 'gap-4' : 'gap-3'" data-testid="home-post-lead-thumb">
                    <GadgetThumb :src="row.thumbnailUrl" :variant="thumbVariant" ratio="16 / 10" class="shrink-0" :class="rowStyle === 'LINE' ? 'w-28 rounded-lg' : 'w-20 rounded-md'" />
                    <div v-if="rowStyle === 'LINE'" class="min-w-0 flex-1">
                        <div class="flex items-center gap-2">
                            <PostPrefixTag v-if="prefixShown" :prefix="row.prefix!" :mode="prefixMode ?? 'TEXT'" :class="prefixOutline ? 'shrink-0' : 'shrink-0 text-sm! font-bold!'" />
                            <span v-else-if="cfg.meta.includes('BOARD')" class="shrink-0 text-xs font-semibold" :class="boardClass" :style="boardStyle">{{ boardName }}</span>
                            <span class="min-w-0 truncate text-base font-bold leading-snug tracking-tight">{{ row.title }}</span>
                            <span v-if="commentNumber" class="-ml-1 shrink-0 text-xs font-semibold text-primary"><span class="sr-only">{{ t('home.commentCount', { n: row.commentCount }) }}</span><span aria-hidden="true">{{ row.commentCount }}</span></span>
                            <span v-if="showLikes || timeShown" class="ml-auto flex shrink-0 items-center gap-2 text-xs text-muted-color">
                                <GadgetHighlightMeta v-if="showLikes && likesShape !== 'TEXT'" tag="span" :post="row" order="author" :board="false" :comments="false" :author="false" :date="false" />
                                <span v-else-if="showLikes">{{ t('board.likesShort', { n: row.likeCount, like: likeLabel }) }}</span>
                                <PostListDate v-if="timeShown" :iso="row.createdAt" :mode="display.dateDisplay" />
                            </span>
                        </div>
                        <p v-if="row.excerpt" class="m-0 mt-1.5 line-clamp-2 text-[0.8125rem] leading-snug text-muted-color" data-testid="home-post-lead-excerpt">{{ row.excerpt }}</p>
                    </div>
                    <div v-else class="min-w-0 flex-1">
                        <!-- 제목만 말줄임 칸(안쪽 span)에서 자르고 댓글 수는 그 밖(`shrink-0`) — 긴 제목에서 댓글 수가 「…」 뒤로 같이 잘리던 문제. 감싸개가 제목 줄 높이를 물려받아 마지막 줄 기준선에 맞는다 -->
                        <p class="flex items-end font-semibold leading-snug" :class="look === 'card' ? 'text-[0.9375rem]' : 'text-sm'">
                            <span class="min-w-0 line-clamp-2 break-words">
                                <PostPrefixTag v-if="prefixShown" :prefix="row.prefix!" :mode="prefixMode" inline :class="prefixClass" />
                                <PostPurchaseChip :row="row" inline />
                                <span>{{ row.title }}</span>
                            </span>
                            <span v-if="commentNumber" class="ml-1 shrink-0 whitespace-nowrap">
                                <span class="text-xs font-semibold text-primary"><span class="sr-only">{{ t('home.commentCount', { n: row.commentCount }) }}</span><span aria-hidden="true">{{ look === 'card' ? row.commentCount : `[${row.commentCount}]` }}</span></span>
                            </span>
                        </p>
                        <p v-if="metaParts.length" class="mt-1 flex flex-wrap items-center gap-x-1 gap-y-0.5 text-xs text-muted-color">
                            <template v-for="(part, i) in metaParts" :key="part">
                                <span v-if="i > 0" aria-hidden="true">·</span>
                                <span v-if="part === 'board'" class="font-semibold" :class="boardClass" :style="boardStyle">{{ boardName }}</span>
                                <PostAuthorLabel v-else-if="part === 'author'" :author="row.author" menu />
                                <GadgetHighlightMeta v-else-if="part === 'likes' && likesIcon" tag="span" :post="row" order="author" :board="false" :comments="false" :author="false" :date="false" />
                                <span v-else-if="part === 'likes'">{{ t('board.likesShort', { n: row.likeCount, like: likeLabel }) }}</span>
                                <PostListDate v-else-if="part === 'time'" :iso="row.createdAt" :mode="display.dateDisplay" />
                            </template>
                        </p>
                    </div>
                </NuxtLink>

                <!-- 모바일 목록형은 위아래 8px(인기글 줄과 같게, 사용자 2026-11-19) -->
                <!-- 뉴스형 한 줄(`LINE`) — [추천 고정 칸(`likes: LEAD`)] [말머리 색 글자(칩 배경 없음) — 글자 3자 고정 폭, 넘치면 …(말머리가 없으면 게시판 이름)] 한 줄 제목 + 댓글 수 …… [추천] [날짜](오른쪽 끝 — 켠 것만) -->
                <NuxtLink v-else-if="rowStyle === 'LINE'" :to="`/posts/${row.id}`" class="gadget-hover flex items-center gap-2 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary" :class="listRows ? 'py-2' : 'py-1'" data-testid="home-post-line">
                    <GadgetHighlightMeta v-if="likesLead" tag="span" :post="row" order="author" :board="false" :comments="false" :author="false" :date="false" class="w-10 shrink-0" data-testid="home-post-likes-lead" />
                    <PostPrefixTag
                        v-if="prefixShown"
                        :prefix="row.prefix!"
                        :mode="prefixMode ?? 'TEXT'"
                        :class="prefixOutline ? 'shrink-0' : 'inline-block w-[3em] shrink-0 truncate font-semibold!'"
                        :title="row.prefix!.name"
                    />
                    <span v-else-if="cfg.meta.includes('BOARD')" class="shrink-0 text-xs font-semibold" :class="boardClass" :style="boardStyle">{{ boardName }}</span>
                    <span v-if="isNew" class="inline-flex shrink-0 items-center justify-center rounded bg-primary px-1.5 py-1 text-[0.625rem] font-bold leading-none text-primary-contrast" data-testid="home-post-new">
                        <span class="chip-label" aria-hidden="true">{{ t('home.newMark') }}</span><span class="sr-only">{{ t('home.newLabel') }}</span>
                    </span>
                    <span v-if="isHot" class="inline-flex shrink-0 items-center justify-center rounded bg-red-600 px-1.5 py-1 text-[0.625rem] font-bold leading-none text-white dark:bg-red-500" data-testid="home-post-hot">
                        <span class="chip-label" aria-hidden="true">{{ t('home.hotMark') }}</span><span class="sr-only">{{ t('home.hotLabel') }}</span>
                    </span>
                    <PostPurchaseChip :row="row" />
                    <span class="min-w-0 truncate leading-snug" :class="look === 'card' ? 'text-[0.9375rem]' : 'text-sm'">{{ row.title }}</span>
                    <span v-if="commentNumber" class="-ml-1 shrink-0 text-xs font-semibold text-primary"><span class="sr-only">{{ t('home.commentCount', { n: row.commentCount }) }}</span><span aria-hidden="true">{{ look === 'card' ? row.commentCount : `[${row.commentCount}]` }}</span></span>
                    <span v-if="(showLikes && !likesLead) || timeShown" class="ml-auto flex shrink-0 items-center gap-2 text-xs text-muted-color">
                        <GadgetHighlightMeta v-if="showLikes && !likesLead && likesIcon" tag="span" :post="row" order="author" :board="false" :comments="false" :author="false" :date="false" class="w-10 justify-end" />
                        <span v-else-if="showLikes && !likesLead">{{ t('board.likesShort', { n: row.likeCount, like: likeLabel }) }}</span>
                        <PostListDate v-if="timeShown" :iso="row.createdAt" :mode="display.dateDisplay" class="min-w-11 text-right" />
                    </span>
                </NuxtLink>

                <!-- 보통 줄 -->
                <NuxtLink v-else :to="`/posts/${row.id}`" class="gadget-hover flex items-start gap-3 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary" :class="[rowPad, thumbRoom]">
                    <!-- 줄 사진은 글 두 줄(제목 + 메타) 높이를 넘지 않는다 — 제목 한 줄이면 그 높이에 꼭 맞추고(thumbFit), 두 줄이면 64×40(2026-11-06·11-15 사용자) -->
                    <span v-if="thumb === 'LEFT' && thumbFit" class="absolute left-0 block" :class="[thumbInset, thumbAspect]"><GadgetThumb :src="row.thumbnailUrl" :variant="thumbVariant" :ratio="thumbRatio" class="size-full" /></span>
                    <GadgetThumb v-else-if="thumb === 'LEFT'" :src="row.thumbnailUrl" :variant="thumbVariant" :ratio="listLook && !thumbSquare ? '4 / 3' : thumbRatio" :letter="listLook ? boardLetter : null" :letter-color="row.board.color" :emoji="listLook ? boardEmoji : null" class="shrink-0" :class="thumbSquare ? 'w-10' : 'w-16'" />
                    <!-- 촘촘(`COMPACT`)은 한 줄 — 제목 오른쪽에 메타(게시판·추천·시간)를 나란히 둔다(좁은 칸에 글 10개가 들어가게, 2026-11-06).
                         인기글(기간 탭, `dense`)만 한 줄 약 27px(글자 13px · 줄 높이 1.3 · 위아래 5px) — 하이라이트 가젯 높이에 10개가 들어가고, 덜 찬 쪽(11~15)도 줄 간격이 같다. 그 밖의 촘촘 목록은 위아래 4px(2026-11-06 사용자) -->
                    <div class="min-w-0 flex-1" :class="rowStyle === 'COMPACT' ? 'flex items-baseline gap-2' : ''">
                        <!-- 추천 제목 앞 고정 칸(`likes: LEAD` — 엄지 아이콘 + 숫자, 줄마다 같은 자리) -->
                        <GadgetHighlightMeta v-if="likesLead" tag="span" :post="row" order="author" :board="false" :comments="false" :author="false" :date="false" class="w-10 shrink-0" data-testid="home-post-likes-lead" />
                        <!-- 목록형 제목 살짝 굵게(500, 사용자 2026-11-19) — 두 줄 줄(최신글)은 모두, 모바일 인기글은 1위만 -->
                        <!-- 제목만 말줄임 칸(안쪽 span)에서 자르고 댓글 수는 그 밖(`shrink-0`) — 긴 제목에서 댓글 수가 「…」 뒤로 같이 잘리던 문제(운영 최신글 가젯, 2026-12-01) -->
                        <p class="flex items-end leading-snug" :class="[titleSize, rowStyle === 'COMPACT' ? ['min-w-0 flex-1', listRows && rank === 1 ? 'font-medium' : ''] : listLook && !thumbSquare ? 'font-medium' : '']">
                            <span class="min-w-0 break-words" :class="lines === 1 ? 'line-clamp-1' : 'line-clamp-2'">
                                <PostPrefixTag v-if="prefixInTitle" :prefix="row.prefix!" :mode="prefixMode" inline :class="prefixClass" />
                                <span v-if="isNew" class="mr-1 inline-flex items-center justify-center rounded bg-primary px-1.5 py-1 align-[1px] text-[0.625rem] font-bold leading-none text-primary-contrast" data-testid="home-post-new">
                                    <span class="chip-label" aria-hidden="true">{{ t('home.newMark') }}</span><span class="sr-only">{{ t('home.newLabel') }}</span>
                                </span>
                                <span v-if="isHot" class="mr-1 inline-flex items-center justify-center rounded bg-red-600 px-1.5 py-1 align-[1px] text-[0.625rem] font-bold leading-none text-white dark:bg-red-500" data-testid="home-post-hot">
                                    <span class="chip-label" aria-hidden="true">{{ t('home.hotMark') }}</span><span class="sr-only">{{ t('home.hotLabel') }}</span>
                                </span>
                                <span>{{ row.title }}</span>
                            </span>
                            <span v-if="commentNumber" class="ml-1 shrink-0 whitespace-nowrap">
                                <span class="text-xs font-semibold text-primary"><span class="sr-only">{{ t('home.commentCount', { n: row.commentCount }) }}</span><span aria-hidden="true">{{ look === 'card' ? row.commentCount : `[${row.commentCount}]` }}</span></span>
                            </span>
                        </p>
                        <p v-if="metaParts.length || bubble || prefixInMeta" class="flex items-center gap-x-1 gap-y-0.5 text-xs text-muted-color" :class="rowStyle === 'COMPACT' ? 'shrink-0 flex-nowrap' : [listLook ? 'mt-1.5' : 'mt-1', 'flex-wrap']">
                            <!-- 말머리 아래 줄(`prefixPlace: META`) — 줄 정보 맨 앞, 뒤 조각과는 칩이면 간격만 · 글자 모양이면 가운뎃점(알뜰구매 회원장터 2026-12-04) -->
                            <PostPrefixTag v-if="prefixInMeta" :prefix="row.prefix!" :mode="prefixMode" inline class="shrink-0" :class="prefixStyle === 'TEXT' ? '' : 'mr-0.5'" data-testid="home-post-prefix-meta" />
                            <span v-if="prefixInMeta && prefixStyle === 'TEXT' && inlineParts.length" aria-hidden="true">·</span>
                            <template v-for="(part, i) in inlineParts" :key="part">
                                <span v-if="i > 0" aria-hidden="true">·</span>
                                <!-- 목록형은 게시판 이름을 강조하지 않는다(보통 굵기 · 회색 — 사용자 2026-11-19) -->
                                <span v-if="part === 'board' && listLook" class="shrink-0">{{ boardName }}</span>
                                <span v-else-if="part === 'board'" class="shrink-0 font-semibold" :class="boardClass" :style="boardStyle">{{ boardName }}</span>
                                <PostAuthorLabel v-else-if="part === 'author'" :author="row.author" :avatar="rowStyle !== 'COMPACT'" menu />
                                <GadgetHighlightMeta v-else-if="part === 'likes' && likesIcon" tag="span" :post="row" order="author" :board="false" :comments="false" :author="false" :date="false" class="shrink-0" />
                                <span v-else-if="part === 'likes'" class="shrink-0">{{ t('board.likesShort', { n: row.likeCount, like: likeLabel }) }}</span>
                                <PostListDate v-else-if="part === 'time'" :iso="row.createdAt" :mode="display.dateDisplay" class="shrink-0" />
                            </template>
                            <!-- 목록형 — 추천은 정보 줄 오른쪽 끝, 함께 보는 글 줄과 같은 크기·모양(`PostRowStats`, 사용자 2026-11-19) -->
                            <PostRowStats v-if="likesEnd" :row="row" :views="false" class="ml-auto" data-testid="home-post-likes-end" />
                            <span v-if="bubble" class="ml-auto inline-flex shrink-0 items-baseline gap-1" data-testid="home-post-bubble">
                                <i class="pi pi-comment text-[0.6875rem]" aria-hidden="true" /><span class="sr-only">{{ t('home.commentCount', { n: row.commentCount }) }}</span><span aria-hidden="true">{{ row.commentCount }}</span>
                            </span>
                        </p>
                    </div>
                    <span v-if="thumb === 'RIGHT' && row.thumbnailUrl && thumbFit" class="absolute right-0 block" :class="[thumbInset, thumbAspect]"><GadgetThumb :src="row.thumbnailUrl" :variant="thumbVariant" :ratio="thumbRatio" class="size-full" /></span>
                    <GadgetThumb v-else-if="thumb === 'RIGHT' && row.thumbnailUrl" :src="row.thumbnailUrl" :variant="thumbVariant" :ratio="thumbRatio" class="shrink-0" :class="thumbSquare ? 'w-10' : 'w-16'" />
                </NuxtLink>
            </FoldedRow>
        </div>
    </li>
</template>

<script setup lang="ts">
import type { PostFeedRow } from '~/composables/board/api/usePostApi.types';
import type { PostListConfig } from '~/composables/gadget/api/useGadgetApi.types';
import UtilBoard from '~/utils/util-board';
import UtilGadget from '~/utils/util-gadget';
import UtilPost from '~/utils/util-post';

interface Props {
    row: PostFeedRow;
    /** 글 목록 설정(정규화한 것) */
    cfg: PostListConfig;
    /** 순위 번호(1부터) — null 이면 번호 칸이 없다 */
    rank?: number | null;
    /** 첫 글을 크게 */
    hero?: boolean;
    /** 촘촘 줄을 더 좁게(인기글 기간 탭 — 하이라이트 높이에 10개) */
    dense?: boolean;
    /** 첫 글 작은 사진 줄(`lead: THUMB` — 쪽 넘기기면 첫 쪽의 첫 글만) */
    leadThumb?: boolean;
}

const props = withDefaults(defineProps<Props>(), { rank: null, hero: false, dense: false, leadThumb: false });

const { t } = useI18n();

/** 추천 이름(게시판 기본 설정 「추천 이름」 — 떡상 등) */

const likeLabel = usePostLikeLabel();
const look = useGadgetLook();
const { now } = useGadgetShared();
const { display } = useBoardDisplay();
/**
 * 말머리 모양 — 가젯 글 줄은 섞인 목록과 같이 사이트 기본(`boardDisplay.listPrefixStyle`)을 따른다(mobile-nav-prefix-style-contract 1절, 2026-11-11 사용자 결정).
 * 게시판 화면 옆에 놓인 가젯도 그 게시판 값이 아니라 사이트 기본이 되게 아래 말머리에 건다. 글자 모양은 칩이 아니라 기준선 맞춤 없이 오른쪽 여백만
 */
const sitePrefixStyle = computed(() => UtilBoard.prefixStyle(display.value.listPrefixStyle));
providePrefixStyle(() => sitePrefixStyle.value);
/** 가젯 설정 「말머리 모양」 테두리 칩(`prefixShape: OUTLINE`, AI·로봇 연구소 뉴스 2026-12-12) — 줄 모양과 상관없이 모든 말머리 자리를 테두리 칩으로(뉴스형 한 줄의 색 글자 칸도) */
const prefixOutline = computed(() => props.cfg.prefixShape === 'OUTLINE');
/** 말머리에 직접 줄 모양 — 테두리 칩이면 `OUTLINE`, 아니면 null(위에서 건 사이트 기본) */
const prefixMode = computed(() => (prefixOutline.value ? ('OUTLINE' as const) : null));
/** 이 줄의 말머리 모양(글자인지 칩인지 — 여백·가운뎃점 판정) */
const prefixStyle = computed(() => (prefixOutline.value ? 'OUTLINE' : sitePrefixStyle.value));
const prefixClass = computed(() => (prefixStyle.value === 'TEXT' ? 'mr-1' : 'mr-1 align-[1px]'));
const { localizedName } = useLocalizedName();
const overrides = useBlockOverrides();

const rowStyle = computed(() => props.cfg.rowStyle);
/** 한 열(모바일)인가 */
const stacked = useGadgetStacked();
/**
 * 목록형(폭과 무관 — 데스크톱 최신글도 같게, 사용자 2026-11-19) — 두 줄 줄: 제목과 정보 줄 사이 4px → 6px · 추천은 정보 줄 오른쪽 끝 ·
 * 왼쪽 사진은 보통 칸(64 × 48) · 사진 없는 글은 게시판 이모지, 없으면 옅은 게시판 색 + 첫 글자
 */
const listLook = useGadgetListLook();
/** 모바일 목록형(한 열일 때만) — 촘촘 줄(인기글) 위아래 여백 */
const listRows = useGadgetListRows();
/**
 * 제목·순위 글자 크기 — 인기글 촘촘(`dense`)은 PC 에서 한 단계 작게(카드 테마 15px → 14px, 그 밖 14px → 13px — 하이라이트 높이에 10개).
 * 한 열(모바일)에서는 높이를 맞출 옆 가젯이 없어 다른 글 목록(최신글)과 같은 크기(사용자 2026-11-15)
 */
const smallDense = computed(() => rowStyle.value === 'COMPACT' && props.dense && !stacked.value);
const titleSize = computed(() => {
    // 정사각형 줄 사진(`thumbShape: SQUARE` — 핫딜 목록처럼)은 핫딜 목록 제목과 같은 글자(14px 기준 · 보통 굵기, 알뜰구매 회원장터 2026-12-04)
    if (props.cfg.thumbShape === 'SQUARE') return 'text-sm';
    if (smallDense.value) return look === 'card' ? 'text-sm leading-[1.3]!' : 'text-[0.8125rem] leading-[1.3]!';
    return look === 'card' ? 'text-[0.9375rem]' : 'text-sm';
});
const rankSize = computed(() => {
    if (smallDense.value) return look === 'card' ? 'text-[0.9375rem]' : 'text-[0.8125rem]';
    return look === 'card' ? 'text-[1.0625rem]' : 'text-sm';
});
const thumb = computed(() => UtilGadget.thumbPlacement(props.cfg));
const lines = computed(() => UtilGadget.titleLineCount(props.cfg));
const prefixShown = computed(() => props.cfg.meta.includes('PREFIX') && props.row.prefix !== null);
/** 말머리를 제목 아래 줄 정보 맨 앞에(`prefixPlace: META`) — 보통 두 줄 줄만(촘촘·뉴스형 한 줄은 줄 정보가 제목 옆이라 제목 앞 그대로) */
const prefixInMeta = computed(() => prefixShown.value && props.cfg.prefixPlace === 'META' && rowStyle.value !== 'COMPACT' && rowStyle.value !== 'LINE');
const prefixInTitle = computed(() => prefixShown.value && !prefixInMeta.value);
/** 줄 사진 모양(`thumbShape`) — 처음 16:10, `SQUARE` 면 정사각형(핫딜 목록처럼) */
const thumbSquare = computed(() => props.cfg.thumbShape === 'SQUARE');
/** 정사각형은 목록형(4:3 칸)이어도 정사각형 — 칸이 정해지지 않은 줄은 40px(글 두 줄 높이 — 줄이 사진 때문에 높아지지 않게, 알뜰구매 회원장터 6줄) */
const thumbRatio = computed(() => (thumbSquare.value ? '1 / 1' : '16 / 10'));
const thumbAspect = computed(() => (thumbSquare.value ? 'aspect-square' : 'aspect-[16/10]'));
const isNew = computed(() => props.cfg.newBadgeHours > 0 && UtilPost.isNew(props.row.createdAt, props.cfg.newBadgeHours, now.value));
const isHot = computed(() => UtilGadget.isHot(props.row.likeCount, props.cfg.hotBadgeLikes));

/** 댓글 수 — 표시 칸에 「댓글」이 있고 1개 이상일 때. 기사형은 메타 줄 끝 말풍선, 나머지는 제목 뒤 숫자 */
const commentShown = computed(() => props.cfg.meta.includes('COMMENTS') && props.row.commentCount > 0);
const bubble = computed(() => commentShown.value && rowStyle.value === 'ARTICLE');
const commentNumber = computed(() => commentShown.value && rowStyle.value !== 'ARTICLE');

/** 추천 수 — 글 줄 정보 옵션 `LIKES`(사용자 2026-11-14, 예전에는 순위 모양·추천 많은 순·인기 정렬이면 저절로 붙었다 — 기존 가젯은 shared V210 이 옵션으로 옮겼다) */
const showLikes = computed(() => props.cfg.meta.includes('LIKES'));
/** 추천 표시 모양 — 글자 · 아이콘 · 제목 앞 고정 칸(촘촘·뉴스형 한 줄만, 그 밖은 아이콘 — `UtilGadget.likesShape`) */
const likesShape = computed(() => UtilGadget.likesShape(props.cfg));
/** 추천을 엄지 아이콘 + 숫자로(`ICON`, 그리고 고정 칸이 없는 줄(큰 글·첫 글 사진 줄)의 `LEAD`) */
const likesIcon = computed(() => likesShape.value !== 'TEXT');
/** 추천을 제목 앞 고정 칸에 — 보통 줄·뉴스형 한 줄만(큰 글·첫 글 사진 줄은 메타 자리에 아이콘). 그러면 메타 줄·오른쪽 끝에는 두지 않는다 */
const likesLead = computed(() => showLikes.value && likesShape.value === 'LEAD' && !props.hero && !props.leadThumb);
/** 뉴스형 한 줄(`LINE`)의 날짜 — 표시 칸에 「시간」이 있을 때 오른쪽 끝 */
const timeShown = computed(() => props.cfg.meta.includes('TIME'));

/**
 * 줄 사진을 줄 높이에 맞추는가 — 두 줄 줄(제목 한 줄 + 메타)이면 사진을 글 높이에 꼭 맞춘다(사진이 있어도 줄이 높아지지 않는다, 2026-11-15 사용자 「row 높이만큼」).
 * 사진 칸은 줄 위·아래 여백 안쪽에 붙인 절대 위치(높이가 정해져 폭이 16:10 으로 따라온다 — flex 의 늘이기는 폭을 계산하지 않는다), 글 쪽은 그만큼 비운다(`thumbRoom`, rem — 글자 크기 설정을 따라간다).
 * 제목 두 줄이거나 촘촘(한 줄)이면 지금처럼 64×40.
 */
// 모바일 목록형은 함께 보는 글 줄처럼 사진을 보통 칸(64 × 48, 4:3)으로 두고 제목·정보 줄은 그 오른쪽에서 시작한다(겹쳐 놓는 절대 위치를 쓰지 않는다, 사용자 2026-11-19)
const thumbFit = computed(() => lines.value === 1 && rowStyle.value !== 'COMPACT' && !listLook);
/** 사진 칸 위·아래 — 줄 여백(`rowPad`)과 같게 */
const thumbInset = computed(() => (props.cfg.rowSpacing === 'TIGHT' ? 'top-[7px] bottom-[7px]' : 'top-2.5 bottom-2.5'));
/** 사진 자리 비우기 — 글 두 줄 높이(약 2.54rem)의 16:10 폭 + 간격 0.75rem */
const thumbRoom = computed(() => {
    if (!thumbFit.value) return '';
    if (thumb.value === 'LEFT') return thumbSquare.value ? 'relative pl-[3.3rem]' : 'relative pl-[4.8125rem]';
    if (thumb.value === 'RIGHT' && props.row.thumbnailUrl) return thumbSquare.value ? 'relative pr-[3.3rem]' : 'relative pr-[4.8125rem]';
    return '';
});
/** 보통 줄 위아래 여백 — 촘촘은 4px(인기글 기간 탭 5px), 두 줄 줄은 10px · 줄 간격 좁게(`rowSpacing: TIGHT`) 7px */
const rowPad = computed(() => {
    // PC 목록형 두 줄 줄(최신글)은 위아래 약 8px(8.2 — 카드 아래 안 여백 20px 와 맞춘 값) — 가젯 높이에 13줄이 빈 여백 없이 들어가게(사용자 2026-11-19 「여백 살짝 줄이고 하나 더」), 모바일은 보통 10px
    if (listLook && !listRows.value && rowStyle.value !== 'COMPACT' && rowStyle.value !== 'LINE') return 'py-[8.2px]';
    // 모바일 목록형의 촘촘 줄(인기글 — 줄마다 선)은 위아래 8px(사용자 2026-11-19 「행 높이 여백 살짝」)
    if (rowStyle.value === 'COMPACT' && listRows.value) return 'py-2';
    if (rowStyle.value === 'COMPACT') return props.dense ? 'py-[5px]' : 'py-1';
    return props.cfg.rowSpacing === 'TIGHT' ? 'py-[7px]' : 'py-2.5';
});
/** 순위 번호 위 여백 — 줄 첫 글자와 같은 높이(위 `rowPad` 와 같은 값) */
const rankPad = computed(() => {
    if (rowStyle.value === 'COMPACT') return props.dense ? (smallDense.value ? 'pt-[5px] leading-[1.3]!' : 'pt-[5px]') : 'pt-1';
    if (rowStyle.value === 'LINE') return 'pt-1';
    return props.cfg.rowSpacing === 'TIGHT' ? 'pt-[7px]' : 'pt-2.5';
});

/** 메타 줄 조각(순서대로) — 큰 글은 댓글 수를 메타 줄에 둔다 */
const metaParts = computed(() => {
    const out: ('board' | 'author' | 'likes' | 'comments' | 'time')[] = [];
    if (props.cfg.meta.includes('BOARD')) out.push('board');
    if (props.cfg.meta.includes('AUTHOR')) out.push('author');
    if (showLikes.value && !likesLead.value) out.push('likes'); // 제목 앞 고정 칸(`likes: LEAD`)이면 메타 줄에는 두지 않는다
    if (props.hero && commentShown.value) out.push('comments');
    if (props.cfg.meta.includes('TIME')) out.push('time');
    return out;
});
/** 모바일 목록형의 두 줄 줄 — 추천을 정보 줄 오른쪽 끝으로 옮긴다(나머지는 「·」로 잇는 왼쪽 묶음) */
/** 목록형 두 줄 줄 — 추천은 정보 줄 오른쪽 끝(함께 보는 글과 같은 크기, 사용자 2026-11-19) */
const likesEnd = computed(() => listLook && rowStyle.value !== 'COMPACT' && metaParts.value.includes('likes'));
const inlineParts = computed(() => (likesEnd.value ? metaParts.value.filter((part) => part !== 'likes') : metaParts.value));

const boardName = computed(() => localizedName(props.row.board.name, props.row.board.nameEn));
/** 목록형 빈 썸네일 글자 — 게시판 이름 첫 글자 하나(영문이면 대문자, 사용자 2026-11-19 「한 글자만」) */
const boardLetter = computed(() => (Array.from(boardName.value.trim())[0] ?? '?').toUpperCase());
/** 게시판 목록 이모지(관리자 게시판 기본 정보) — 없으면 첫 글자 칸 */
const boardEmoji = computed(() => props.row.board.emoji ?? null);
/** 사진이 없을 때 빈 썸네일 모양 — 뉴스 게시판 글은 뉴스 면(남색 · 신문 아이콘), 그 밖은 일반 글 */
const thumbVariant = computed<'news' | 'default'>(() => (UtilBoard.isNews(props.row.board?.slug) ? 'news' : 'default'));
/** 게시판 이름 색 — 자동은 운영자가 고른 표시색(없으면 본문 글자색), 고정은 고른 색(`--gx-bc`), 회색은 흐린 글자 */
const boardStyle = computed(() => {
    const mode = props.cfg.badge.mode;
    if (mode === 'FIXED') return { color: 'var(--gx-bc)' };
    if (mode === 'AUTO') return UtilBoard.textStyle(props.row.board.color);
    return undefined;
});
const boardClass = computed(() => {
    if (props.cfg.badge.mode === 'NEUTRAL') return 'text-muted-color';
    if (props.cfg.badge.mode === 'AUTO' && !UtilBoard.textStyle(props.row.board.color)) return 'text-color';
    return '';
});

/** 색 변수 — 게시판 이름 고정 색(`--gx-bc`)과 순위 색(`--gx-rk`) */
const rowVars = computed(() => ({ ...UtilGadget.colorVar('--gx-bc', props.cfg.badge.color), ...UtilGadget.colorVar('--gx-rk', props.cfg.rank.color) }));
/** 1~3위 강조색 — 고른 순위 색이 있으면 그것, 없으면 주 색상 */
/** 모바일 목록형의 1~3위 — 빨간 숫자(사용자 2026-11-19) */
const rankRed = computed(() => listRows.value && rowStyle.value === 'COMPACT' && props.rank !== null && props.rank <= 3);
/** 모바일 목록형의 촘촘 줄 — 순위 칸을 글 줄과 가운데 정렬 */
const rankCenter = computed(() => listRows.value && rowStyle.value === 'COMPACT');
const rankStyle = computed(() => {
    if (props.rank === null || props.rank > 3) return undefined;
    return { color: props.cfg.rank.color !== null ? 'var(--gx-rk)' : 'var(--p-primary-color)' };
});

/** 접는 까닭 — 서버의 `blocked` 에 이 기기에서 방금 바꾼 차단을 겹친다 */
const foldReason = computed(() => overrides.blockedOf(props.row.author.memberId, props.row.blocked));
</script>
