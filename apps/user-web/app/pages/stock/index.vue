<template>
    <!--
        주식 페이지 `/stock`(docs/features/stock-page-contract.md — 시안 Main·Mobile 전체를 목업으로) — 커뮤니티가 보는 참고 시세판. 로그인 없이 본다.
        넓은 본문(`wide` 메타 — 본문 폭 `--content-max` 를 넓힌다) · 사이트 사이드 메뉴(🔥불장연구소 묶음 — 게시판 화면과 같은 메뉴, 사용자 2026-12-08 「메뉴 구조 일치 · 우측 빈 영역에」)가 본문 옆에 선다(넓은 본문 폭이 그 칸만큼 더 넓다 — `main.css`).
        배치:
          · xl 이상 3단 — 왼쪽 시세 목록(약 300px, 창 위에 붙음) | 가운데(지금 이슈 → 차트(카드 약 330px 고정)
            → [오늘의 투표(10rem) · 어제 결과 · 적중왕(23.1rem) · 커뮤니티 화제 종목(17.1rem) 세로 묶음 약 16rem | 실시간 채팅(52.2rem — 묶음 합)] → 정보(21rem 고정) → 휴게소 → 고지)
            | 오른쪽(약 320px: 공포·탐욕(코인) → 주식 글(인기/최신) → 경제 일정). 오른쪽 열은 붙지 않는다.
            값은 무료이고 상업적으로 다시 보여 줘도 되는 실제 출처 것만(사용자 2026-12-07) — 변동성(VIX·VKOSPI) · 국장 공포·탐욕은 뺐다. 공시 소식(DART)은 무료 키·상업적 활용 허용이라 되살렸다.
            격자 열은 [시세 목록 | 16rem | 가운데 나머지 | 오른쪽] — 가운데 조각은 두 열에 걸치고, 투표 · 어제 결과 · 화제 종목은 16rem 열, 채팅은 나머지 열에서 그 세 줄에 걸친다.
            lg 이상 이 줄의 네 카드는 높이를 고정한다(사용자 2026-12-07 — 내용이 적다고 줄거나 넘친다고 늘지 않는다, 목록은 카드 안에서 스크롤). 채팅 = 세 카드 + 사이 간격 둘.
            xl 격자 줄 틀(`grid-rows-[…]`)은 맨 아래에 빈 `1fr` 줄을 하나 둔다 — 오른쪽 묶음이 가운데보다 길면 남는 높이를 그 줄이 받아, 빈틈이 가운데 줄 사이가 아니라 격자 맨 아래에 생긴다.
            오른쪽은 [공포·탐욕(1줄 위 14rem) · 나머지 묶음(1줄 ~ 맨 아래 빈 줄, 위를 14rem + 틈만큼 비운다)] 으로 둔다 — 한 칸에 겹쳐 두고 공포·탐욕을 위에 그린다(`z-10`).
            (오른쪽 열 하나를 묶음 하나로 만들지 않는 것은 모바일의 가로 줄 [공포·탐욕 · 투표] 를 한 상자로 그려야 해서다 — md 이상은 그 상자를 `contents` 로 푼다. 같은 까닭으로 투표 · 어제 결과 · 화제 종목도 묶음 상자 없이 격자 칸으로 쌓는다.)
            위치는 시작·끝을 함께 적는 `col-[a/b]` · `row-[a/b]` 만 쓴다(Tailwind 4 의 `col-span` · `row-span` 은 줄임 속성이라 다른 중단점의 시작 위치를 덮는다).
          · md ~ xl 2단 — 왼쪽 시세 목록 | 가운데. lg 이상: 야간 추정(또는 차트) → [투표 · 어제 결과 · 화제 종목 | 채팅] → 정보 → 휴게소 → 공포·탐욕 → 주식 글 → 경제 일정 → 고지.
            md: 같은 차례를 모두 위아래로(투표 → 어제 결과 → 화제 종목 → 채팅 → 정보).
          · md 미만 — 탭 없이 한 화면(사용자 2026-12-08): 위에 시세 띠(흐름) → 차트 → 시세 목록 → LIVE CHAT 가젯 → 가로 줄(공포·탐욕 · 투표) → 정보 → 인기글 → 경제 일정 → 공시 → 휴게소.
            채팅은 LIVE CHAT 가젯 「채팅 참여하기」 → 주소 `?tab=chat` 이면 채팅 카드가 화면 전체를 덮는다(위 「‹ 불장연구소」 · ✕ → `/stock`). 지금 이슈 띠 · 어제 결과 · 화제 종목은 모바일 시안에 없어 숨긴다.
        조각은 한 번씩만 그린다 — 모바일에서는 열 상자를 `contents` 로 풀고 `order` 로 차례를 바꾼다(모바일에 없는 조각은 `max-md:hidden`).
        서버와 말하는 곳은 `useStockApi` 한 겹(서버 1차로 붙은 것 + 아직 목업인 커뮤니티 기능), 채팅 상태는 `useStockChat`.
    -->
    <div data-testid="stock-page">
        <h1 class="sr-only">{{ t('stock.title') }}</h1>

        <!-- 모바일 시세 띠 — 시세 목록을 흘려 보이는 꾸밈(같은 값이 시세 목록에 있다 · 움직임 줄이기 설정이면 멈춘다) -->
        <div v-if="tape.length" class="-mx-4 -mt-4 flex h-8 items-center overflow-hidden bg-surface-900 text-xs text-surface-200 md:hidden dark:bg-surface-950" aria-hidden="true" data-testid="stock-ticker">
            <div class="stock-tape flex shrink-0 whitespace-nowrap tabular-nums">
                <span v-for="(item, i) in [...tape, ...tape]" :key="i" class="pl-5">
                    {{ item.name }} <b class="font-bold text-white">{{ item.value }}</b> <span :class="item.up ? 'text-red-300' : item.down ? 'text-blue-300' : ''">{{ item.pct }}</span>
                </span>
            </div>
        </div>


        <div class="flex flex-col gap-[var(--gadget-gap)] md:grid md:grid-cols-[17rem_minmax(0,1fr)] md:items-start md:gap-4 lg:grid-cols-[17rem_16rem_minmax(0,1fr)] xl:grid-cols-[18.5rem_16rem_minmax(0,1fr)_20rem] xl:grid-rows-[auto_auto_auto_auto_auto_auto_auto_1fr]" :style="stickyVars">
            <!-- 왼쪽 시세 목록 — md 이상 창 위에 붙고(셸의 붙는 머리 아래), 창보다 길면 안에서 스크롤 -->
            <aside
                class="gadget-card max-md:order-3 md:sticky md:col-[1/2] md:row-[1/11] md:top-[var(--stock-sticky-top)] md:max-h-[calc(100dvh-var(--stock-sticky-top)-1rem)] md:overflow-y-auto md:overscroll-contain md:px-2.5 md:[scrollbar-width:thin] lg:row-[1/10] xl:row-[1/9]"
                :aria-label="t('stock.quoteListLabel')"
                data-testid="stock-quote-list"
            >
                <!-- 코스피·코스닥 지수는 값을 가져오지 않고 트레이딩뷰 바깥 링크만(사용자 2026-12-08 — 네이버 대신), 목록 맨 위(사용자 2026-12-07 — 키 없는 무료 출처가 없다 · 「아래라 안 보인다」 · 한 줄로, 「국내 지수」 글자는 화면 읽기 이름에만) -->
                <nav class="mb-2 flex flex-wrap items-center gap-x-3 gap-y-1 border-b border-hairline pt-2.5 pb-2 text-xs leading-none md:pt-1.5" :aria-label="t('stock.krIndexLinks')" data-testid="stock-kr-index-links">
                    <span class="whitespace-nowrap text-[0.6875rem] text-muted-color">{{ t('stock.krIndexNote') }}</span>
                    <a
                        v-for="l in UtilStock.KR_INDEX_LINKS"
                        :key="l.key"
                        :href="l.url"
                        target="_blank"
                        rel="noopener noreferrer"
                        class="inline-flex items-center gap-1 rounded font-semibold text-primary hover:underline focus-visible:outline-2 focus-visible:outline-primary"
                    >
                        {{ t(`stock.krIndex.${l.key}`) }}
                        <i class="pi pi-external-link text-[0.625rem]" aria-hidden="true" />
                        <span class="sr-only">({{ t('stock.newWindow') }})</span>
                    </a>
                </nav>
                <div v-if="boardStatus === 'loading'" role="status" :aria-label="t('stock.boardLoading')">
                    <div v-for="n in 8" :key="n" class="flex items-center gap-3 py-2" aria-hidden="true">
                        <div class="h-3.5 flex-1 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                        <div class="h-3.5 w-16 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                    </div>
                </div>
                <ErrorState v-else-if="boardStatus === 'error'" :title="t('stock.boardLoadFailed')" :description="boardError" retry @retry="loadBoard" />
                <EmptyState v-else-if="!board || board.groups.length === 0" :title="t('stock.boardEmpty')" icon="pi pi-chart-line" />
                <template v-else>
                    <StockQuotePanel
                        :board="board"
                        :universe="universe"
                        :universe-status="universeStatus"
                        :universe-error="universeError"
                        :watch-keys="watchlist.keys.value"
                        :watch-status="watchlist.status.value"
                        :watch-error="watchlist.errorMessage.value"
                        :member="!!user"
                        :selected="activeKey"
                        @select="selectQuote"
                        @star="watchlist.toggle"
                        @login="watchlist.askLogin"
                        @need-universe="loadUniverse"
                        @retry-universe="loadUniverse"
                        @retry-watch="watchlist.load"
                    />
                    <p class="m-0 mt-2.5 border-t border-hairline pt-2.5 text-[0.6875rem] leading-relaxed text-muted-color" data-testid="stock-quote-footnote">{{ t('stock.quoteFootnote') }}</p>
                </template>
            </aside>

            <!-- 가운데 1줄 — 한 칸에 하나만(사용자 2026-12-07 「야선하고 코스피 지수가 왜 같이 있어, 하나만」): 코스피200(기본)을 고르면 야간 추정 카드(주인공 — 「지금 이슈」 띠를 대신한다),
                 다른 항목을 고르면 그 항목의 차트 카드(머리의 「야간 추정」 단추로 돌아온다). xl 은 상자를 풀어(`xl:contents`) 1줄 19.5rem 고정(사용자 2026-12-11 「코스피200 추정 2/3로」 — 29rem 에서),
                 xl 아래는 추정 차트 높이 113px(170 의 2/3). xl 은 카드 높이가 고정이라 차트가 남은 자리만큼 줄어든다(`--session-line-min: 0` — 시가·고가 줄과 겹치지 않게, 사용자 2026-12-12) -->
            <div class="flex min-w-0 flex-col gap-[var(--gadget-gap)] max-md:contents md:col-[2/3] md:row-[1/2] md:gap-4 lg:col-[2/4] xl:contents">
                <StockNightCard
                    v-if="showNight"
                    class="max-md:order-1 xl:col-[2/4] xl:row-[1/2] xl:h-[19.5rem] xl:[--session-line-min:0px]"
                    fill
                    :height="113"
                    :night="night"
                    :status="nightStatus"
                    :error-message="nightError"
                    :day="day"
                    :day-status="dayStatus"
                    :day-error="dayError"
                    @retry="loadNight"
                    @retry-day="loadDay"
                    @quote="quoteToChat"
                />

                <StockChartCard
                    v-else-if="active"
                    class="max-md:order-1 xl:col-[2/4] xl:row-[1/2] xl:h-[19.5rem] xl:[--session-line-min:0px]"
                    fill
                    :quote="active.quote"
                    :group="active.group"
                    :name="activeName"
                    :period="period"
                    :points="seriesPoints"
                    :status="seriesStatus"
                    :error-message="seriesError"
                    :height="chartHeight"
                    :next-open-at="issue?.nextOpenAt ?? null"
                    :back-label="night ? t('stock.nightBack') : ''"
                    @back="selectQuote(night?.key ?? UtilStock.DEFAULT_KEY)"
                    @period="period = $event"
                    @retry="loadSeries"
                    @quote="quoteToChat"
                />
                <div v-else-if="boardStatus === 'loading'" class="gadget-card max-md:order-1 xl:col-[2/4] xl:row-[1/2] xl:h-[19.5rem] xl:overflow-hidden" aria-hidden="true">
                    <div class="mt-3 h-7 w-1/2 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                    <div class="mt-3 animate-pulse rounded-lg bg-surface-100 dark:bg-surface-800" :style="{ height: `${chartHeight}px` }" />
                </div>
            </div>

            <!-- 가운데 2줄 왼쪽 가운데 — 어제 결과 · 적중왕. lg 이상은 16rem 열에서 투표 아래, 높이 23.1rem 고정(적중왕이 넘치면 안에서 스크롤).
                 투표(그 위 칸)는 모바일 가로 줄 상자 안에 있다(md 이상은 그 상자를 풀어 각자 자리에 둔다) -->
            <StockVoteResultCard
                class="max-md:hidden md:col-[2/3] md:row-[3/4] lg:h-[23.1rem] xl:row-[3/4]"
                :result="voteResult"
                :status="voteResultStatus"
                :error-message="voteResultError"
                :member="!!user"
                :login-to="voteLoginTo"
                @retry="loadVoteResult"
            />

            <!-- 가운데 2줄 왼쪽 아래 — 커뮤니티 화제 종목. lg 이상은 16rem 열(좁은 모양 `narrow-lg` — 막대를 빼고 이름 · 횟수 · 등락만), 높이 17.1rem 고정(줄이 넘치면 안에서 스크롤). 모바일은 시안에 없어 숨긴다 -->
            <StockBuzzCard
                class="max-md:hidden md:col-[2/3] md:row-[4/5] lg:h-[17.1rem] xl:row-[4/5]"
                narrow-lg
                :items="buzz"
                :status="buzzStatus"
                :error-message="buzzError"
                :selected="activeKey"
                @select="selectQuote"
                @retry="loadBuzz"
            />

            <!-- 가운데 2줄 오른쪽 — 실시간 채팅(붙지 않는다). lg 이상은 투표 · 어제 결과 · 화제 종목 세 줄에 걸치고 높이는 그 셋 + 사이 간격 둘(19.75 + 23.1 + 17.1 + 2 = 61.95rem) 고정, md 는 화제 종목 아래 560px, 모바일은 평소 숨기고 `?tab=chat` 이면 화면 전체 -->
            <StockChatCard
                id="stock-live-chat"
                v-model:filter="chatFilter"
                v-model:draft="chatDraft"
                v-model:stock-key="chatStockKey"
                v-model:picked="chatPicked"
                class="md:col-[2/3] md:row-[5/6] md:h-[35rem] lg:col-[3/4] lg:row-[2/5] lg:h-[calc(19.75rem+23.1rem+17.1rem+2rem)] xl:row-[2/5]"
                :class="chatOpen ? CHAT_OVERLAY : 'max-md:hidden'"
                :close-to="chatOpen ? chatCloseTo : null"
                :messages="chat.messages.value"
                :stocks="chat.stocks.value"
                :online="chat.online.value"
                :status="chat.status.value"
                :error-message="chat.errorMessage.value"
                :member="!!user"
                :my-nickname="user?.nickname ?? ''"
                :guest-write="chat.guestWrite.value"
                :need-captcha="chat.needCaptcha.value"
                :sending="chat.sending.value"
                :notice="chat.notice.value"
                :now="chatNow"
                :login-to="chatLoginTo"
                :connection="chat.connection.value"
                :has-more="chat.hasMore.value"
                :loading-older="chat.loadingOlder.value"
                :seen-id="chat.seenAtEntry.value"
                :attachment="chat.attachment.value"
                :quote="chat.quote.value"
                @send="sendChat"
                @retry="chat.load"
                @resend="chat.resend"
                @load-older="chat.loadOlder"
                @open-stock="openChatStock"
                @paste-image="chat.attachImage"
                @remove-image="chat.removeImage"
                @remove-quote="chat.removeQuote"
                @notice="chat.showNotice"
            />

            <!-- 가운데 3줄 — 속보(뉴스 게시판 「속보」 태그 글 — AI 기자 속보, 사용자 2026-12-09 「공시 자리에 속보」) | 정보 글(정보 게시판 — lg 이상 나란히 · 높이 26.5rem 고정 — 최신글 9줄). 속보는 뉴스 게시판이 없거나 꺼져 있으면, 정보 글은 정보 게시판이 없거나 꺼져 있으면 숨기고 남은 하나가 폭 전체를 쓴다.
                 모바일은 상자를 풀어 — LIVE CHAT 다음 정보(최신 글) → 인기글 → 경제 일정 → 공시(글 탭은 없앴다 — 사용자 2026-12-08) -->
            <div class="grid min-w-0 gap-4 max-md:contents md:col-[2/3] md:row-[6/7] lg:col-[2/4] lg:row-[5/6] xl:row-[5/6]" :class="showBreaking && showInfo ? 'lg:grid-cols-2' : ''" data-testid="stock-feed-row">
                <StockBreakingCard
                    v-if="showBreaking"
                    class="max-md:order-6 lg:h-[26.5rem]"
                    :all="news"
                    :breaking="breaking"
                    :world="world"
                    :status="breakingStatus"
                    :error-message="breakingError"
                    :all-to="newsLink"
                    @retry="loadBreaking"
                    @quote="quoteToChat"
                />
                <StockPostList
                    v-if="showInfo"
                    class="max-md:order-6 lg:h-[26.5rem] lg:overflow-hidden"
                    :title="t('stock.infoTitle')"
                    icon="pi pi-clock"
                    :posts="info"
                    :status="infoStatus"
                    :error-message="infoError"
                    :more-to="infoLink"
                    :more-label="t('stock.infoMore')"
                    :show-date="false"
                    :show-prefix="false"
                    show-board
                    :empty-title="t('stock.infoEmpty')"
                    testid="stock-info"
                    @retry="loadInfo"
                    @quote="quoteToChat"
                />
            </div>

            <StockRestArea class="max-md:order-7 md:col-[2/3] md:row-[7/8] lg:col-[2/4] lg:row-[6/7] xl:row-[6/7]" :list="rest" :status="restViewStatus" :error-message="restError" :lock="restLock" @retry="loadRest" @verify="verifyAdult" @quote="quoteToChat" />

            <!-- 공포·탐욕 · 투표 — 모바일은 LIVE CHAT 가젯 아래 가로로 미는 줄(이 상자), md 이상은 상자를 풀어 각자 자리에(`md:contents`).
                 공포·탐욕(코스피 자체 산출 · 코인 alternative.me — 탭으로 고름, 코스피 먼저): xl 은 오른쪽 열 맨 위(14rem 고정, 아래로 오른쪽 묶음이 이어진다), md ~ xl 은 휴게소 아래. 변동성(VIX·VKOSPI)은 키 없는 출처가 없어 뺐다.
                 투표: 가운데 2줄 왼쪽 위(lg 이상은 낮게 — `compact-lg`) -->
            <div
                class="flex min-w-0 max-md:order-5 max-md:-mx-4 max-md:snap-x max-md:snap-mandatory max-md:flex-row max-md:gap-2 max-md:overflow-x-auto max-md:px-4 max-md:py-1 max-md:[scrollbar-width:none] md:contents"
                data-testid="stock-sentiment-row"
            >
                <StockFearGreedCard
                    :class="STRIP_CARD"
                    class="max-md:w-60 md:col-[2/3] md:row-[8/9] lg:col-[2/4] lg:row-[7/8] xl:relative xl:z-10 xl:col-[4/5] xl:row-[1/2] xl:h-[14rem] xl:self-start xl:overflow-hidden"
                    :items="fearGreedItems"
                    :status="sentimentStatus"
                    :error-message="sentimentError"
                    @retry="loadSentiment"
                    @quote="quoteToChat"
                />
                <StockVoteCard
                    :class="STRIP_CARD"
                    class="max-md:w-72 md:col-[2/3] md:row-[2/3] lg:row-[2/3] lg:h-[19.75rem] lg:overflow-hidden xl:row-[2/3]"
                    compact-lg
                    :vote="vote"
                    :status="voteStatus"
                    :error-message="voteError"
                    :busy="voteBusy"
                    :history="voteHistoryPreview"
                    :history-status="voteHistoryStatus"
                    @choose="choose"
                    @retry="loadVote"
                    @retry-history="loadVoteHistory"
                    @history="voteHistoryOpen = true"
                    @quote="quoteToChat"
                />
            </div>

            <!-- 모바일 LIVE CHAT 가젯(md 이상에는 없다) — 맨 위(그 아래 코스피200 추정 — 사용자 2026-12-11), 「채팅 참여하기」 → 채팅 전체 화면 -->
            <StockLiveChatCard
                class="max-md:order-first md:hidden"
                :messages="chat.messages.value"
                :online="chat.online.value"
                :status="chat.status.value"
            />

            <!-- 오른쪽 묶음 — 주식 글(인기/최신) → 경제 일정 → 공시 소식(사용자 2026-12-09 「공시는 경제 일정 밑」 — 수집이 꺼져 있으면 숨김). xl 은 오른쪽 열 1줄부터 맨 아래 빈 줄(9줄)까지 걸치되 위를 공포·탐욕 칸(14rem + 틈)만큼 비운다(좁은 열 모양 `narrow-xl`), md ~ xl 은 가운데 아래 -->
            <div class="flex min-w-0 flex-col gap-[var(--gadget-gap)] max-md:contents md:col-[2/3] md:row-[9/10] md:gap-4 lg:col-[2/4] lg:row-[8/9] xl:col-[4/5] xl:row-[1/9] xl:pt-[calc(14rem+var(--gadget-gap))]">
                <StockPostList
                    class="max-md:order-6"
                    :title="t('stock.popularTitle')"
                    icon="pi pi-chart-line"
                    :posts="popular"
                    :status="popularStatus"
                    :error-message="popularError"
                    :more-to="boardLink"
                    :more-label="t('stock.toBoard')"
                    :columns="2"
                    :rows="UtilStock.POPULAR_SIZE"
                    :show-prefix="false"
                    show-board
                    narrow-xl
                    testid="stock-posts"
                    @retry="loadPopular"
                    @quote="quoteToChat"
                />

                <StockEventList class="max-md:order-6" narrow-xl :events="events" :status="eventsStatus" :error-message="eventsError" @retry="loadEvents" @quote="quoteToChat" />

                <StockDisclosureCard
                    v-if="showDisclosures"
                    class="max-md:order-7 lg:h-[21rem]"
                    narrow-xl
                    :items="disclosures"
                    :status="disclosuresStatus"
                    :error-message="disclosuresError"
                    @retry="loadDisclosures"
                    @quote="(rcpNo: string) => quoteToChat(`dart:${rcpNo}`)"
                />
            </div>

            <!-- 고지 — 가운데 열 맨 아래(md ~ xl 은 오른쪽 카드까지 다 쌓은 뒤) -->
            <p class="m-0 text-xs leading-relaxed text-muted-color max-md:order-last md:col-[2/3] md:row-[10/11] lg:col-[2/4] lg:row-[9/10] xl:row-[7/8]" data-testid="stock-disclaimer">{{ t('stock.disclaimer') }}</p>
        </div>

        <StockVoteHistoryDialog v-model:visible="voteHistoryOpen" :member="!!user" />
    </div>
</template>

<script setup lang="ts">
import UtilTime from '#layers/display-time/utils/util-time';
import type { PostFeedRow, PostRow } from '~/composables/board/api/usePostApi.types';
import type {
    StockBoard,
    StockBoardRef,
    StockBoards,
    StockBuzzItem,
    StockChatStock,
    StockChatStockOption,
    StockDisclosure,
    StockEvent,
    StockIssue,
    StockDay,
    StockNight,
    StockPeriod,
    StockRestList,
    StockSentiment,
    StockSeries,
    StockVote,
    StockVoteChoice,
    StockVoteHistoryDay,
    StockVoteResult,
} from '~/composables/stock/api/useStockApi.types';
import { ApiError } from '~/composables/common/useApiClient';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilMenuPosition from '~/utils/util-menu-position';
import UtilRedirect from '~/utils/util-redirect';
import UtilStock, { type StockTab } from '~/utils/util-stock';

/**
 * 주식 페이지(stock-page-contract) — 메뉴 BUILTIN(STOCK) 으로 들어온다.
 * - 시세 목록·차트·야간 추정·공포·탐욕(코인)·공시·경제 일정·투표(지난 결과 포함)·휴게소·주식 인기글은 서버(무료 · 상업적 재게시 허용 실값만), 정보 글은 정보 게시판의 실제 글.
 *   화제 종목·채팅·종목 이야기는 아직 목업(`useStockApi` 의 `// MOCK:`).
 * - 줄(시세 목록 · 화제 종목 · 지금 이슈)을 누르면 차트가 그 항목으로 바뀐다(고른 항목은 화면 상태 — 주소에 남기지 않는다). 차트는 받은 것을 기억한다.
 * - 처음 고른 항목은 코스피200 해외 추정가(시안). 종목 이야기 카드(`StockStoryCard`)는 3차(종목 태그) 후보로 페이지에서 뺐다.
 * - 투표: 비회원이 고르면 로그인 안내 시트(`useLoginPrompt('vote')`). 휴게소: 보기 조건에 막히면 흐리게 + 로그인/본인인증 안내(`UtilStock.restLock`).
 * - 채팅: 첫 조회 뒤 실시간 구독(`useStockChat` — SSE 흉내, 화면을 떠나면 멈춘다). 비회원도 쓸 수 있다(채팅 설정 `guestWriteEnabled` 가 꺼지면 로그인 안내).
 */
definePageMeta({ wide: true });

type LoadStatus = 'loading' | 'ready' | 'error';

/** 모바일 가로 줄 안 카드 — 화면 끝까지 닿는 모바일 카드 여백을 쓰지 않고 둥글게, 스냅 */
const STRIP_CARD = 'max-md:mx-0 max-md:shrink-0 max-md:snap-start max-md:rounded-(--gadget-row-card-radius)';

const { t } = useI18n();
const route = useRoute();
const router = useRouter();
const api = useStockApi();
const chat = useStockChat();
const watchlist = useStockWatchlist();
const { user, loaded: authLoaded } = useAuth();
const { prompt } = useLoginPrompt();
const toast = useAppToast();
const identity = useIdentity();
const gate = useIdentityGate();
const { localizedName } = useLocalizedName();
const { ensureLoaded: ensureDisplay } = useBoardDisplay();
void ensureDisplay();

/** 모바일 탭 */
const tab = computed<StockTab>(() => UtilStock.parseTab(route.query));
/**
 * 모바일 채팅 전체 화면(사용자 2026-12-08 「시세·채팅 탭 빼고 홈가젯에서 채팅 들어가면 채팅 화면」) — 주소 `?tab=chat` 이면 채팅 카드가 화면 전체를 덮는다.
 * 위 막대의 「‹ 불장연구소」·✕ 가 `/stock` 으로 돌아간다(뒤로 가기 기록을 쌓지 않는다). md 이상은 채팅이 늘 제자리에 있어 이 주소를 무시한다.
 * 열린 동안 뒤 화면은 스크롤하지 않는다.
 */
const chatOpen = computed(() => tab.value === 'CHAT');
const chatCloseTo = { path: UtilStock.PATH };
const CHAT_OVERLAY = 'max-md:fixed max-md:inset-0 max-md:z-[100] max-md:m-0! max-md:h-dvh max-md:rounded-none max-md:border-0';
let lockedScroll = false;
function lockScroll(lock: boolean): void {
    if (!import.meta.client || lock === lockedScroll) return;
    lockedScroll = lock;
    document.documentElement.style.overflow = lock ? 'hidden' : '';
}
watch(chatOpen, (open) => lockScroll(open && !!mobileQuery?.matches));
onBeforeUnmount(() => lockScroll(false));

/**
 * 붙는 열의 위치 — 셸의 붙는 머리(`--shell-header-h`: 기본 테마 상단 바 48px · 다음식 메뉴 카드가 붙으면 그 높이) 아래 16px.
 * 상단 메뉴 막대가 따로 붙는 배치(기본 테마 `AppTopMenu` · 네이버식 탭 바)면 그 높이(`--shell-bar-h`)를 더한다(사이드 메뉴 `.side-menu[data-with-bar]` 와 같은 셈)
 */
const { position: menuPosition } = useMenuPosition();
const stickyVars = computed(() => ({
    '--stock-sticky-top': UtilMenuPosition.hasBar(menuPosition.value) ? 'calc(var(--shell-header-h) + var(--shell-bar-h) + 1rem)' : 'calc(var(--shell-header-h) + 1rem)',
}));

/**
 * 채팅 참여(사용자 2026-12-12 「가젯에서 새로고침했다고 참여 수가 올라가면 안 된다 — 채팅방 참여할 때만 세야지」) — 채팅 카드가 화면 배치에 있는 동안만 접속 수에 든다.
 * 넓은 화면은 채팅이 늘 제자리에 있어 참여, 모바일은 평소 숨겨(LIVE CHAT 가젯 미리 보기만 — 받기만) `?tab=chat` 으로 열었을 때만 참여.
 * 숨김(display: none)↔보임은 크기가 0↔있음으로 바뀌어 ResizeObserver 가 알려 준다. 붙기 전에 한 번 정해 첫 연결부터 맞는 상태로 붙는다.
 */
let chatShownObserver: ResizeObserver | null = null;
function watchChatShown(): void {
    const el = document.getElementById('stock-live-chat');
    if (!el) return;
    const apply = (): void => chat.setActive(el.getClientRects().length > 0);
    apply();
    chatShownObserver = new ResizeObserver(apply);
    chatShownObserver.observe(el);
}
onBeforeUnmount(() => chatShownObserver?.disconnect());

/** 차트 높이 — 모바일은 낮게 */
const chartHeight = ref(280);
let mobileQuery: MediaQueryList | null = null;
let wideQuery: MediaQueryList | null = null;
function applyChartHeight(): void {
    chartHeight.value = mobileQuery?.matches ? 220 : wideQuery?.matches ? 130 : 280;
}

/** 채팅 「n분 전」의 기준 시각 — 30초마다 바꾼다(개장까지 남은 시간은 그 글자를 그리는 부품이 매초 센다 — 페이지 전체가 매초 다시 그려지지 않게) */
const chatNow = ref(Date.now());
let clock: ReturnType<typeof setInterval> | null = null;

onMounted(() => {
    mobileQuery = window.matchMedia('(max-width: 47.99rem)');
    lockScroll(chatOpen.value && mobileQuery.matches);
    wideQuery = window.matchMedia('(min-width: 80rem)');
    applyChartHeight();
    mobileQuery.addEventListener('change', applyChartHeight);
    wideQuery.addEventListener('change', applyChartHeight);
    clock = setInterval(() => (chatNow.value = Date.now()), 30_000);
});
onBeforeUnmount(() => {
    mobileQuery?.removeEventListener('change', applyChartHeight);
    wideQuery?.removeEventListener('change', applyChartHeight);
    if (clock) clearInterval(clock);
    seriesAbort?.abort();
});

function messageOf(e: unknown): string {
    return UtilBoardMessages.of(t, e);
}
function aborted(e: unknown): boolean {
    return e instanceof ApiError && e.code === 'ABORTED';
}

// ── 시세 목록 ──
const board = ref<StockBoard | null>(null);
const boardStatus = ref<LoadStatus>('loading');
const boardError = ref('');
async function loadBoard(): Promise<void> {
    boardStatus.value = 'loading';
    try {
        board.value = await api.board();
        boardStatus.value = 'ready';
    } catch (e) {
        boardError.value = messageOf(e);
        boardStatus.value = 'error';
    }
}

/** 모바일 시세 띠 — 목록 전체를 한 줄로 */
const tape = computed(() =>
    (board.value?.groups ?? []).flatMap((g) =>
        g.items.map((q) => ({
            name: `${q.estimate ? `${t('stock.estimateShort')} ` : ''}${localizedName(q.name, q.nameEn)}`,
            value: UtilStock.value(q.value, q.decimals),
            pct: UtilStock.pct(q.changePct),
            up: (q.changePct ?? 0) > 0,
            down: (q.changePct ?? 0) < 0,
        })),
    ),
);

// ── 전체 목록(「관심」·「전체」 탭을 처음 열 때) ──
const universe = ref<StockBoard | null>(null);
const universeStatus = ref<'idle' | LoadStatus>('idle');
const universeError = ref('');
async function loadUniverse(): Promise<void> {
    if (universeStatus.value === 'loading') return;
    universeStatus.value = 'loading';
    try {
        universe.value = await api.universe();
        universeStatus.value = 'ready';
    } catch (e) {
        universeError.value = messageOf(e);
        universeStatus.value = 'error';
    }
}
/** 항목을 찾을 곳 — 전체 목록을 받았으면 그것(기본 묶음을 담고 있다) */
const catalog = computed(() => universe.value ?? board.value);

/** 고른 항목 — 목록에 없으면 기본(코스피200 해외 추정가 → 코스피 → 첫 항목) */
const selectedKey = ref(UtilStock.DEFAULT_KEY);
const activeKey = computed(() => UtilStock.resolveKey(catalog.value, selectedKey.value));
const active = computed(() => UtilStock.find(catalog.value, activeKey.value));
const activeName = computed(() => (active.value ? localizedName(active.value.quote.name, active.value.quote.nameEn) : ''));
/** 가운데 1줄에 코스피200 추정 카드(주간·야간 탭)를 보이나 — 코스피200(기본 항목)을 골랐을 때(둘 다 값이 없으면 — 출처 꺼짐 — 차트 카드) */
const showNight = computed(() => selectedKey.value === (night.value?.key ?? UtilStock.DEFAULT_KEY) && (night.value !== null || day.value !== null || nightStatus.value !== 'ready'));
function selectQuote(key: string): void {
    selectedKey.value = key;
    // 모바일에서는 차트가 목록 위에 있다 — 고르면 차트로 올려 보여 준다
    if (mobileQuery?.matches) window.scrollTo({ top: 0, behavior: 'smooth' });
}

// ── 지금 이슈(+ 다음 개장 시각) ──
const issue = ref<StockIssue | null>(null);
async function loadIssue(): Promise<void> {
    try {
        issue.value = await api.issue();
    } catch {
        // 띠는 꾸밈 — 못 받으면 그리지 않는다
        issue.value = null;
    }
}

// ── 코스피200 야간 추정(가운데 맨 위 주인공) ──
const night = ref<StockNight | null>(null);
const nightStatus = ref<LoadStatus>('loading');
const nightError = ref('');
async function loadNight(): Promise<void> {
    nightStatus.value = 'loading';
    try {
        night.value = await api.night();
        nightStatus.value = 'ready';
    } catch (e) {
        nightError.value = messageOf(e);
        nightStatus.value = 'error';
    }
}

// ── 코스피200 주간 추정(같은 카드의 「주간」 탭 — 사용자 2026-12-08 「시간대에 따라 주간·야간 탭」) ──
const day = ref<StockDay | null>(null);
const dayStatus = ref<LoadStatus>('loading');
const dayError = ref('');
async function loadDay(): Promise<void> {
    dayStatus.value = 'loading';
    try {
        day.value = await api.day();
        dayStatus.value = 'ready';
    } catch (e) {
        dayError.value = messageOf(e);
        dayStatus.value = 'error';
    }
}

// ── 차트 ──
const period = ref<StockPeriod>('DAY');
const seriesCache = new Map<string, StockSeries>();
const series = ref<StockSeries | null>(null);
const seriesStatus = ref<LoadStatus>('loading');
const seriesError = ref('');
/** 받은 줄이 지금 고른 항목·기간의 것일 때만 */
const seriesPoints = computed(() => (series.value && series.value.key === activeKey.value && series.value.period === period.value ? series.value.points : []));
let seriesSeq = 0;
let seriesAbort: AbortController | null = null;
async function loadSeries(): Promise<void> {
    const key = activeKey.value;
    if (!key) return;
    const p = period.value;
    const cacheKey = `${key}:${p}`;
    const cached = seriesCache.get(cacheKey);
    seriesAbort?.abort();
    const mine = ++seriesSeq;
    if (cached) {
        series.value = cached;
        seriesStatus.value = 'ready';
        return;
    }
    const controller = new AbortController();
    seriesAbort = controller;
    seriesStatus.value = 'loading';
    try {
        const res = await api.series(key, p, controller.signal);
        if (mine !== seriesSeq) return;
        seriesCache.set(cacheKey, res);
        series.value = res;
        seriesStatus.value = 'ready';
    } catch (e) {
        if (mine !== seriesSeq || aborted(e)) return;
        seriesError.value = messageOf(e);
        seriesStatus.value = 'error';
    }
}
// 고른 항목·기간이 바뀌면 그 줄을 받는다(목록을 받기 전에는 키가 비어 기다린다)
watch([activeKey, period], () => void loadSeries());

// ── 화제 종목 ──
const buzz = ref<StockBuzzItem[]>([]);
const buzzStatus = ref<LoadStatus>('loading');
const buzzError = ref('');
async function loadBuzz(): Promise<void> {
    buzzStatus.value = 'loading';
    try {
        buzz.value = (await api.buzz()).items;
        buzzStatus.value = 'ready';
    } catch (e) {
        buzzError.value = messageOf(e);
        buzzStatus.value = 'error';
    }
}

// ── 공포·탐욕(코인) ──
const sentiment = ref<StockSentiment | null>(null);
const sentimentStatus = ref<LoadStatus>('loading');
/** 공포·탐욕 카드 칸 — 코스피(자체 산출) 먼저, 코인 다음 */
const fearGreedItems = computed(() => UtilStock.fearGreedItems(sentiment.value));
const sentimentError = ref('');
async function loadSentiment(): Promise<void> {
    sentimentStatus.value = 'loading';
    try {
        sentiment.value = await api.sentiment();
        sentimentStatus.value = 'ready';
    } catch (e) {
        sentimentError.value = messageOf(e);
        sentimentStatus.value = 'error';
    }
}

// ── 공시 소식(DART — admin 배치가 모은 주요 공시) ──
const disclosures = ref<StockDisclosure[]>([]);
const disclosuresConfigured = ref(false);
const disclosuresStatus = ref<LoadStatus>('loading');
const disclosuresError = ref('');
/** 수집이 꺼져 있으면(DART 인증키 없음) 카드를 숨긴다 — 틀린 「공시 없음」을 보이지 않으려고. 불러오는 동안도 숨겨 나타났다 사라지는 것을 막는다 */
const showDisclosures = computed(() => disclosuresStatus.value === 'error' || (disclosuresStatus.value === 'ready' && disclosuresConfigured.value));
async function loadDisclosures(): Promise<void> {
    disclosuresStatus.value = 'loading';
    try {
        const res = await api.disclosures(UtilStock.FEED_SIZE);
        disclosures.value = res.items;
        disclosuresConfigured.value = res.configured;
        disclosuresStatus.value = 'ready';
    } catch (e) {
        disclosuresError.value = messageOf(e);
        disclosuresStatus.value = 'error';
    }
}

// ── 속보(뉴스 게시판의 「속보」 태그 글 — AI 기자 속보 · ai-news-reporter-contract 「속보」) ──
const news = ref<PostRow[]>([]);
const breaking = ref<PostRow[]>([]);
/** 외신 속보(「외신」 태그 글) */
const world = ref<PostRow[]>([]);
const breakingStatus = ref<LoadStatus>('loading');
const breakingError = ref('');
const breakingMissing = ref(false);
/** 「전체 뉴스 ›」 — 뉴스 게시판 */
const newsLink = computed(() => `/boards/${UtilStock.NEWS_SLUG}`);
/** 뉴스 게시판이 없거나 꺼져 있으면 숨긴다(받는 중 · 다른 오류는 보인다) */
const showBreaking = computed(() => !breakingMissing.value);
/** `quiet` = 1분마다 다시 받기 — 받는 동안 뼈대로 바꾸지 않고, 실패해도 지금 줄을 둔다 */
async function loadBreaking(quiet = false): Promise<void> {
    if (!quiet) breakingStatus.value = 'loading';
    try {
        const res = await api.breaking(UtilStock.BREAKING_SIZE);
        news.value = res.all;
        breaking.value = res.breaking;
        world.value = res.world;
        breakingStatus.value = 'ready';
    } catch (e) {
        if (quiet) return;
        if (e instanceof ApiError && (e.status === 404 || e.status === 403 || e.code === 'BOARD_INACTIVE')) breakingMissing.value = true;
        breakingError.value = messageOf(e);
        breakingStatus.value = 'error';
    }
}
// 속보는 1분마다 다시 받는다(탭이 보일 때만 — 숨은 탭은 돌아오면 바로 한 번)
let breakingTimer: ReturnType<typeof setInterval> | null = null;
function onBreakingVisible(): void {
    if (document.visibilityState === 'visible' && !breakingMissing.value) void loadBreaking(true);
}
onMounted(() => {
    breakingTimer = setInterval(() => {
        if (document.visibilityState === 'visible' && !breakingMissing.value) void loadBreaking(true);
    }, UtilStock.BREAKING_POLL_MS);
    document.addEventListener('visibilitychange', onBreakingVisible);
});
onBeforeUnmount(() => {
    if (breakingTimer) clearInterval(breakingTimer);
    document.removeEventListener('visibilitychange', onBreakingVisible);
});

// ── 경제 일정 ──
const events = ref<StockEvent[]>([]);
const eventsStatus = ref<LoadStatus>('loading');
const eventsError = ref('');
async function loadEvents(): Promise<void> {
    eventsStatus.value = 'loading';
    try {
        const today = UtilTime.serviceDayOf(Date.now());
        events.value = (await api.events(today ? UtilStock.eventWeeks(today) : undefined)).items;
        eventsStatus.value = 'ready';
    } catch (e) {
        eventsError.value = messageOf(e);
        eventsStatus.value = 'error';
    }
}

// ── 오늘의 투표 ──
const vote = ref<StockVote | null>(null);
const voteStatus = ref<LoadStatus>('loading');
const voteError = ref('');
const voteBusy = ref(false);
async function loadVote(): Promise<void> {
    voteStatus.value = 'loading';
    try {
        vote.value = await api.vote();
        voteStatus.value = 'ready';
    } catch (e) {
        voteError.value = messageOf(e);
        voteStatus.value = 'error';
    }
}
async function choose(choice: StockVoteChoice): Promise<void> {
    if (!vote.value || voteBusy.value) return;
    if (!user.value) {
        prompt('vote');
        return;
    }
    voteBusy.value = true;
    try {
        vote.value = await api.castVote({ voteId: vote.value.id, choice });
    } catch (e) {
        toast.error(messageOf(e));
    } finally {
        voteBusy.value = false;
    }
}

// ── 어제 결과 · 적중왕(내 기록은 사람마다 — 보는 사람이 바뀌면 다시 받는다) ──
const voteResult = ref<StockVoteResult | null>(null);
const voteResultStatus = ref<LoadStatus>('loading');
const voteResultError = ref('');
/** 로그인 뒤 이 화면으로 돌아온다 */
const voteLoginTo = UtilRedirect.toLogin(UtilStock.PATH);
async function loadVoteResult(): Promise<void> {
    voteResultStatus.value = 'loading';
    try {
        voteResult.value = await api.voteResult();
        voteResultStatus.value = 'ready';
    } catch (e) {
        voteResultError.value = messageOf(e);
        voteResultStatus.value = 'error';
    }
}

// ── 지난 투표 결과(투표 카드 안 최근 줄 · 전체 창 — 내 선택은 사람마다라 보는 사람이 바뀌면 다시 받는다) ──
const voteHistory = ref<StockVoteHistoryDay[]>([]);
const voteHistoryStatus = ref<LoadStatus>('loading');
const voteHistoryOpen = ref(false);
/** 오늘 투표(위 단추로 하는 것)는 빼고 최근 몇 줄 */
const voteHistoryPreview = computed(() => voteHistory.value.filter((d) => d.date !== vote.value?.date).slice(0, UtilStock.VOTE_HISTORY_PREVIEW));
async function loadVoteHistory(): Promise<void> {
    voteHistoryStatus.value = 'loading';
    try {
        voteHistory.value = (await api.voteHistoryDays(null, UtilStock.VOTE_HISTORY_PREVIEW + 1)).items;
        voteHistoryStatus.value = 'ready';
    } catch {
        voteHistoryStatus.value = 'error';
    }
}

// ── 실시간 채팅 ──
const chatFilter = ref('');
const chatDraft = ref('');
const chatStockKey = ref('');
/** 「/」 로 고른 종목(칩 이름 · 보내는 중 줄) */
const chatPicked = ref<StockChatStockOption | null>(null);
/** 로그인 뒤 채팅 전체 화면으로 돌아온다 */
const chatLoginTo = UtilRedirect.toLogin(`${UtilStock.PATH}?tab=chat`);
async function sendChat(captchaToken: string): Promise<void> {
    const picked = chatPicked.value;
    const stock: StockChatStock | null = picked && picked.key === chatStockKey.value ? { key: picked.key, name: picked.name, nameEn: picked.nameEn, changePct: null, estimate: false, quoted: picked.quoted } : null;
    if (await chat.send(chatDraft.value, chatStockKey.value, captchaToken, stock)) {
        chatDraft.value = '';
        chatStockKey.value = '';
    }
}
/** 채팅 종목 칩(시세 항목) → 그 차트(모바일은 채팅 전체 화면을 닫고 차트를 보인다) */
function openChatStock(key: string): void {
    if (tab.value === 'CHAT') void router.replace({ path: UtilStock.PATH, query: UtilStock.tabQuery('QUOTES') });
    selectQuote(key);
}

// ── 휴게소 ──
const rest = ref<StockRestList | null>(null);
const restStatus = ref<LoadStatus>('loading');
const restError = ref('');
async function loadRest(): Promise<void> {
    restStatus.value = 'loading';
    try {
        rest.value = await api.rest();
        restStatus.value = 'ready';
        if (rest.value.access === 'ADULT' && user.value) void identity.ensureLoaded();
    } catch (e) {
        restError.value = messageOf(e);
        restStatus.value = 'error';
    }
}
/** 로그인 상태를 알기 전에는 불러오는 중으로 둔다(잠금이 잠깐 비치지 않게) */
const restViewStatus = computed<LoadStatus>(() => (authLoaded.value ? restStatus.value : 'loading'));
const adultVerified = computed(() => identity.status.value?.verified === true && identity.status.value.adult === true);
const restLock = computed(() => (rest.value ? UtilStock.restLock(rest.value.access, !!user.value, adultVerified.value) : 'NONE'));
/** [본인인증] — 결제 직전 확인과 같은 대화상자(19금 글 보기 문구) */
async function verifyAdult(): Promise<void> {
    await gate.ensure({ purpose: 'ADULT_CONTENT', requireAdult: true });
}

// ── 주식 게시판(이야기 · 정보 · 휴게소 — 관리자 설정, 사용자 2026-12-07 「정보 게시판 · 휴게소 게시판 따로」) ──
const stockBoards = ref<StockBoards | null>(null);
let stockBoardsPromise: Promise<StockBoards> | null = null;
/** 한 번만 받는다(정보 글을 다시 받을 때도 같은 값) */
function loadStockBoards(): Promise<StockBoards> {
    if (!stockBoardsPromise) {
        stockBoardsPromise = api.boards().then((b) => (stockBoards.value = b));
        // 실패하면 다음에 다시 묻는다
        stockBoardsPromise.catch(() => (stockBoardsPromise = null));
    }
    return stockBoardsPromise;
}

// ── 주식 인기글(정보 · 산업·주식 게시판 글 — 줄 앞에 게시판 이름. 사용자 2026-12-07 「인기글만, 말머리 빼」 — 최신 탭 없음) ──
/** 「게시판 ›」 — 산업·주식(이야기) 게시판 */
const boardLink = computed(() => `/boards/${stockBoards.value?.talk?.slug ?? UtilStock.BOARD_SLUG}`);
const popular = ref<PostFeedRow[]>([]);
const popularStatus = ref<LoadStatus>('loading');
const popularError = ref('');
async function loadPopular(): Promise<void> {
    popularStatus.value = 'loading';
    try {
        popular.value = await api.popular(UtilStock.POPULAR_SIZE);
        popularStatus.value = 'ready';
    } catch (e) {
        popularError.value = messageOf(e);
        popularStatus.value = 'error';
    }
}

// ── 정보 글(정보 게시판 최신 글 — 말머리 칩 · 제목 + [댓글 수], 날짜 없이) ──
const info = ref<PostFeedRow[]>([]);
const infoStatus = ref<LoadStatus>('loading');
const infoError = ref('');
/** 「더보기」 — 정보 게시판 */
const infoLink = computed(() => (stockBoards.value?.info ? `/boards/${stockBoards.value.info.slug}` : boardLink.value));
/** 최신글을 모을 게시판 — 정보 게시판(기본 산업·주식, 없으면 이야기 게시판) + 주식 강좌(사용자 2026-12-08 「최신글로 이름 바꾸고 주식 강좌도 목록에」), 같은 게시판은 한 번 */
function latestBoards(b: StockBoards | null): StockBoardRef[] {
    const out: StockBoardRef[] = [];
    for (const ref of [b?.info ?? b?.talk ?? null, b?.lecture ?? null]) if (ref && !out.some((x) => x.slug === ref.slug)) out.push(ref);
    return out;
}
/** 모을 게시판이 하나도 없으면 카드를 숨긴다(받는 중 · 오류는 보인다) */
const showInfo = computed(() => infoStatus.value !== 'ready' || latestBoards(stockBoards.value).length > 0);
async function loadInfo(): Promise<void> {
    infoStatus.value = 'loading';
    try {
        info.value = await api.latestOf(latestBoards(await loadStockBoards()), UtilStock.INFO_SIZE);
        infoStatus.value = 'ready';
    } catch (e) {
        infoError.value = messageOf(e);
        infoStatus.value = 'error';
    }
}

onMounted(() => {
    void loadBoard();
    void loadIssue();
    void loadNight();
    void loadDay();
    void loadBuzz();
    void loadSentiment();
    void loadDisclosures();
    void loadEvents();
    watchChatShown();
    void chat.load().then(() => chat.start());
    void takeQuote();
});

/**
 * 「채팅에 인용」으로 들어옴(사용자 2026-12-09) — 주소 `?quote=post:글ID` · `?quote=dart:접수번호`(모바일은 `&tab=chat` 으로 채팅 전체 화면).
 * 서버에서 대상을 확인해 입력 줄 위에 붙이고 주소에서 `quote` 를 걷는다(새로 고침에 다시 붙지 않게). 넓은 화면은 채팅 카드로 내려 입력 칸에 초점.
 */
/** 가젯의 「채팅에 인용」 — 주소에 참조를 실어 아래 `takeQuote` 가 붙인다(모바일은 채팅 전체 화면으로) */
function quoteToChat(ref: string): void {
    void router.replace({ query: { ...route.query, tab: 'chat', quote: ref } });
}

async function takeQuote(): Promise<void> {
    const ref = typeof route.query.quote === 'string' ? route.query.quote : '';
    if (!ref) return;
    const rest = { ...route.query };
    delete rest.quote;
    // 넓은 화면은 채팅이 제자리에 있어 `tab=chat` 도 걷는다(좁혀도 전체 화면이 저절로 열리지 않게)
    if (!mobileQuery?.matches) delete rest.tab;
    void router.replace({ query: rest });
    if (!(await chat.attachQuote(ref))) return;
    await nextTick();
    if (mobileQuery?.matches) return;
    const card = document.getElementById('stock-live-chat');
    card?.scrollIntoView({ block: 'center', behavior: 'smooth' });
    card?.querySelector<HTMLElement>('[contenteditable="true"]')?.focus({ preventScroll: true });
}
watch(
    () => route.query.quote,
    (q) => {
        if (typeof q === 'string' && q) void takeQuote();
    },
);
// 보는 사람이 바뀌면(로그인·로그아웃) 사람마다 다른 것을 다시 받는다 — 내 투표 · 내 적중 기록 · 지난 결과의 내 선택 · 휴게소 보기 조건 · 글 줄(인기글 · 정보)의 차단 접기
watch(
    () => user.value?.id ?? null,
    () => {
        void loadVote();
        void loadVoteResult();
        void loadVoteHistory();
        void loadRest();
        void loadPopular();
        void loadInfo();
        void loadBreaking(breakingStatus.value === 'ready');
    },
    { immediate: true },
);

useSeoMeta({
    title: () => t('stock.title'),
    description: () => t('stock.seoDescription'),
});
</script>

<style scoped>
/* 모바일 시세 띠 — 같은 줄을 두 번 이어 붙여 절반만큼 흘린다(끊김 없이 돈다) */
.stock-tape {
    animation: stock-tape 40s linear infinite;
}
@keyframes stock-tape {
    from {
        transform: translateX(0);
    }
    to {
        transform: translateX(-50%);
    }
}
@media (prefers-reduced-motion: reduce) {
    .stock-tape {
        animation: none;
    }
}
</style>
