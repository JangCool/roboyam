<template>
    <!--
        실시간 채팅(stock-page-contract, 시안 오른쪽 아래 · 모바일은 LIVE CHAT 가젯에서 여는 전체 화면) — 방은 이것 하나.
        `closeTo` 를 주면(모바일 전체 화면) 머리 왼쪽에 「‹ 불장연구소」, 오른쪽 끝에 ✕ — 둘 다 그 주소로 돌아간다(md 이상에는 없다). 머리(아이콘 · 제목 · 연결 상태: 초록 점 + 접속 수 / 「다시 연결 중」) → 종목 거르기 칩(전체 + 채팅 종목) → 메시지 줄 → 입력 줄.
        메시지 한 줄: 이름(회원 닉네임 — 닉네임마다 같은 색 · Lv / 비회원 「손님-xxxx」) · 종목 칩(이름 · 「추정」 · 등락률) · 시각 / 내용(굵게 · 팔레트 글자색 · 로보티콘 그림) · 이미지(작은 미리 보기 — 누르면 전체 화면 보기).
        내용은 받은 HTML 을 같은 허용 목록으로 한 번 더 정리해(`UtilStockChat.runs`) Vue 로 그린다(v-html 없음). 운영자가 가린 줄은 「운영자가 가린 메시지」. 내가 보낸 줄은 옅은 주 색상 바탕, 보내는 중 · 실패(다시 보내기) 표시.
        타임라인: 위로 끝까지 올리면 이전 메시지를 더 불러오고 보던 위치를 지킨다. 맨 아래를 보고 있을 때만 새 메시지를 따라 내려가고, 과거를 보는 중이면 아래에 「새 메시지 N개」 단추. 메시지 줄은 `role="log"`.
        입력 줄: [붙인 이미지 미리 보기] → [비회원 자동입력 방지(처음 한 번)] → [B · 글자색 · 이모지/로보티콘 고르기] · 한 줄 서식 입력 칸(로보티콘은 그림으로) · 보내기 → 비회원만 로그인 권유 한 줄. 글자 수 표시는 없다. 종목 고르기는 없다(보낼 때 종목 태그 없음).
        비회원 쓰기가 꺼져 있으면(채팅 설정) 입력 대신 로그인 안내. 규칙 한 줄은 두지 않는다 — 안내(`notice` — 너무 빠름 · 링크 등)는 입력 영역 위에 잠깐 떠서 보인다.
        넓은 자리(md 이상)에서는 시각을 종목 칩 바로 뒤에 붙인다. 높이는 부르는 쪽이 준다(PC 약 560px · 모바일 화면 높이) — 메시지 줄이 남는 높이를 채우고 안에서 스크롤한다.
        이미지 보기 창은 `body` 로 옮겨 그려(`StockChatImageViewer`) 닫아도 이 카드의 스크롤 위치 · 입력 중인 내용이 그대로다.
    -->
    <section class="gadget-card flex min-h-0 flex-col p-0!" :aria-labelledby="headingId" data-testid="stock-chat" @keydown="onKey" @pointerdown.capture="unlockAudio">
        <div class="flex h-11 shrink-0 items-center gap-1.5 border-b border-hairline px-[var(--gadget-card-pad-x)] md:h-12" :class="closeTo ? 'max-md:box-content max-md:h-14 max-md:pt-[env(safe-area-inset-top)]' : ''">
            <!-- 모바일 전체 화면 — 돌아가기(잘 보이게 바탕 있는 단추, 사용자 2026-12-08) -->
            <NuxtLink
                v-if="closeTo"
                :to="closeTo"
                replace
                class="-ml-1 mr-1 inline-flex h-10 shrink-0 items-center gap-1 rounded-lg bg-surface-100 pl-2 pr-3 text-sm font-bold text-color hover:bg-surface-200 focus-visible:outline-2 focus-visible:outline-primary md:hidden dark:bg-surface-800 dark:hover:bg-surface-700"
                :aria-label="t('stock.chatBackLabel')"
                data-testid="stock-chat-back"
            >
                <i class="pi pi-chevron-left text-xs" aria-hidden="true" />{{ t('stock.chatBack') }}
            </NuxtLink>
            <i class="pi pi-comments text-sm text-primary" :class="closeTo ? 'max-md:hidden!' : ''" aria-hidden="true" />
            <h2 :id="headingId" class="m-0 truncate text-base font-bold">{{ t('stock.chatTitle') }}</h2>
            <span class="flex-1" />
            <span v-if="status === 'ready' && connection === 'connected'" class="inline-flex shrink-0 items-center gap-1.5 text-xs font-semibold tabular-nums text-green-700 dark:text-green-400" data-testid="stock-chat-online">
                <span class="size-[7px] rounded-full bg-green-500" aria-hidden="true" />
                <span aria-hidden="true">{{ t('stock.chatOnline', { n: online.toLocaleString('en-US') }) }}</span>
                <span class="sr-only">{{ t('stock.chatOnlineLabel', { n: online.toLocaleString('en-US') }) }}</span>
            </span>
            <span v-else-if="status === 'ready'" class="inline-flex shrink-0 items-center gap-1.5 text-xs font-semibold text-amber-700 dark:text-amber-400" role="status" data-testid="stock-chat-reconnecting">
                <span class="size-[7px] animate-pulse rounded-full bg-amber-500" aria-hidden="true" />
                <span>{{ t('stock.chatReconnecting') }}</span>
            </span>
            <!-- 채팅 설정(톱니 — 사용자 2026-12-09) -->
            <button
                type="button"
                class="ml-1 grid size-9 shrink-0 cursor-pointer place-items-center rounded-lg focus-visible:outline-2 focus-visible:outline-primary max-md:size-10"
                :class="settingsOpen ? 'bg-surface-100 text-color dark:bg-surface-800' : 'text-muted-color hover:bg-surface-100 hover:text-color dark:hover:bg-surface-800'"
                :aria-label="t('stock.chatSettingsOpen')"
                :title="t('stock.chatSettingsOpen')"
                :aria-expanded="settingsOpen"
                data-testid="stock-chat-settings-open"
                @click="settingsOpen ? closeSettings() : openSettings('settings')"
            >
                <i class="pi pi-cog text-sm" aria-hidden="true" />
            </button>
            <NuxtLink
                v-if="closeTo"
                :to="closeTo"
                replace
                class="-mr-1 ml-1 grid size-10 shrink-0 place-items-center rounded-lg text-color hover:bg-surface-100 focus-visible:outline-2 focus-visible:outline-primary md:hidden dark:hover:bg-surface-800"
                :aria-label="t('stock.chatClose')"
                :title="t('stock.chatClose')"
                data-testid="stock-chat-close"
            >
                <i class="pi pi-times text-lg" aria-hidden="true" />
            </NuxtLink>
        </div>

        <div
            v-if="status === 'ready' && stocks.length"
            class="flex shrink-0 gap-1.5 overflow-x-auto border-b border-hairline px-[var(--gadget-card-pad-x)] py-2 [scrollbar-width:none]"
            role="group"
            :aria-label="t('stock.chatFilterLabel')"
            data-testid="stock-chat-filter"
        >
            <button
                v-for="chip in chips"
                :key="chip.key"
                type="button"
                class="inline-flex min-h-7 shrink-0 cursor-pointer items-center whitespace-nowrap rounded-full px-2.5 text-xs font-semibold leading-none focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                :class="chip.key === filter ? 'bg-surface-800 text-surface-0 dark:bg-surface-100 dark:text-surface-900' : 'bg-surface-100 text-muted-color hover:text-color dark:bg-surface-800'"
                :aria-pressed="chip.key === filter"
                @click="filter = chip.key"
            >
                {{ chip.label }}
            </button>
        </div>

        <div v-if="status === 'loading'" role="status" :aria-label="t('stock.chatLoading')" class="min-h-0 flex-1 px-[var(--gadget-card-pad-x)]">
            <div v-for="n in 6" :key="n" class="border-b border-hairline py-2.5" aria-hidden="true">
                <div class="h-3 w-1/3 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                <div class="mt-2 h-3.5 animate-pulse rounded bg-surface-100 dark:bg-surface-800" :class="n % 2 ? 'w-10/12' : 'w-2/3'" />
            </div>
        </div>
        <div v-else-if="status === 'error'" class="grid min-h-0 flex-1 place-items-center px-[var(--gadget-card-pad-x)]">
            <ErrorState :title="t('stock.chatLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
        </div>
        <div v-else class="relative flex min-h-0 flex-1 flex-col">
            <div
                ref="logEl"
                class="flex min-h-0 flex-1 flex-col overflow-y-auto overflow-x-hidden px-[var(--gadget-card-pad-x)] [overflow-anchor:none]"
                role="log"
                aria-live="polite"
                :aria-label="t('stock.chatLog')"
                tabindex="0"
                :style="{ '--chat-fs': fontScale }"
                data-testid="stock-chat-log"
                @scroll="onScroll"
            >
                <!-- 메시지가 적으면 아래부터 쌓이게(사용자 2026-12-08 「위부터 말고 아래부터」) — 내용 묶음이 mt-auto 로 아래에 붙고, 넘치면 그대로 스크롤.
                     이 묶음의 높이가 늦게 늘면(로보티콘·사진·작은 차트) 맨 아래를 보던 중일 때 다시 맨 아래로 맞춘다(사용자 2026-12-10 「입장하면 최신글부터」) -->
                <div ref="contentEl" class="mt-auto">
                <div v-if="hasMore || loadingOlder" class="flex justify-center py-2" data-testid="stock-chat-older">
                    <span v-if="loadingOlder" role="status" class="inline-flex items-center gap-1.5 text-xs text-muted-color">
                        <i class="pi pi-spin pi-spinner text-xs" aria-hidden="true" />{{ t('stock.chatOlderLoading') }}
                    </span>
                    <button v-else type="button" class="cursor-pointer rounded-full px-2.5 py-1 text-xs font-semibold text-muted-color hover:bg-surface-100 hover:text-color focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800" @click="requestOlder">
                        {{ t('stock.chatOlder') }}
                    </button>
                </div>
                <p v-if="shown.length === 0" class="m-0 py-6 text-center text-[0.8125rem] text-muted-color">{{ filter ? t('stock.chatFilterEmpty') : t('stock.chatEmpty') }}</p>
                <div
                    v-for="m in shown"
                    :key="m.id"
                    class="group/msg relative -mx-1.5 border-b border-hairline px-1.5 py-2"
                    :class="[m.mine ? 'bg-primary/5' : mentionsMe(m) ? 'border-l-2 border-l-amber-500 bg-amber-500/10' : '', flashId === m.id ? 'chat-flash' : '']"
                    :data-msg-id="m.id"
                    data-testid="stock-chat-message"
                >
                    <div class="flex min-w-0 items-center gap-1.5 text-xs">
                        <span class="whitespace-nowrap font-bold" :class="m.guestCode ? 'text-muted-color' : UtilStock.nickClass(m.nickname)">{{ UtilStockMessages.chatName(t, m) }}</span>
                        <!-- 손님 IP 앞자리(사용자 2026-12-12 「손님은 아이피도 보여줘 이름 옆에」) — 게시판 비회원 글과 같은 모양 -->
                        <span v-if="m.guestCode && m.guestIp" class="shrink-0 whitespace-nowrap text-[0.6875rem] tabular-nums text-muted-color" :aria-label="t('stock.chatGuestIp', { ip: m.guestIp })" data-testid="stock-chat-guest-ip">({{ m.guestIp }})</span>
                        <span v-if="m.level !== null" class="shrink-0 rounded border border-hairline-strong px-1 text-[0.625rem] leading-4 text-muted-color">{{ t('stock.chatLevel', { n: m.level }) }}</span>
                        <!-- 종목 칩 — 시세 항목은 누르면 그 차트(사용자 2026-12-08 · 채팅 설정에서 끄면 글자만), 국내 상장사(시세 없음)는 이름과 「—」만 -->
                        <button
                            v-if="m.stock?.quoted && prefs.stockLink"
                            type="button"
                            class="min-w-0 cursor-pointer truncate rounded font-semibold tabular-nums hover:underline focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                            :class="UtilStock.toneClass(m.stock.changePct)"
                            :title="t('stock.chatStockOpen', { name: localizedName(m.stock.name, m.stock.nameEn) })"
                            data-testid="stock-chat-stock"
                            @click="emit('open-stock', m.stock.key)"
                        >
                            {{ UtilStockMessages.chatStock(t, m.stock, localizedName(m.stock.name, m.stock.nameEn)) }}
                        </button>
                        <span v-else-if="m.stock" class="min-w-0 truncate font-semibold tabular-nums" :class="m.stock.quoted ? UtilStock.toneClass(m.stock.changePct) : 'text-muted-color'" data-testid="stock-chat-stock">
                            {{ UtilStockMessages.chatStock(t, m.stock, localizedName(m.stock.name, m.stock.nameEn)) }}
                        </span>
                        <span v-if="m.mine" class="sr-only">({{ t('stock.chatMine') }})</span>
                        <span v-else-if="mentionsMe(m)" class="sr-only">({{ t('stock.chatMentionedMe') }})</span>
                        <time :datetime="m.createdAt" class="ml-auto shrink-0 whitespace-nowrap text-muted-color md:ml-1">{{ time.ago(m.createdAt, now) }}</time>
                        <!-- 메시지 메뉴(답글 · 북마크 · 복사 · 차단) — 넓은 자리는 줄에 올리거나 초점이 오면 보인다, 모바일은 늘 보인다 -->
                        <button
                            v-if="!m.hidden && !m.state"
                            type="button"
                            class="-my-1 grid size-7 shrink-0 cursor-pointer place-items-center rounded-md text-muted-color hover:bg-surface-100 hover:text-color focus-visible:outline-2 focus-visible:outline-primary md:opacity-0 md:group-hover/msg:opacity-100 md:focus-visible:opacity-100 dark:hover:bg-surface-800"
                            :class="actionFor === m.id ? 'md:opacity-100 bg-surface-100 dark:bg-surface-800' : ''"
                            aria-haspopup="menu"
                            :aria-expanded="actionFor === m.id"
                            :aria-label="t('stock.chatActions')"
                            data-testid="stock-chat-actions"
                            @pointerdown.stop
                            @click.stop="actionFor = actionFor === m.id ? null : m.id"
                        >
                            <i class="pi pi-ellipsis-h text-xs" aria-hidden="true" />
                        </button>
                    </div>
                    <div
                        v-if="actionFor === m.id"
                        class="absolute right-1 top-8 z-20 min-w-36 overflow-hidden rounded-lg border border-hairline bg-surface-0 py-1 shadow-lg dark:bg-surface-900"
                        role="menu"
                        :aria-label="t('stock.chatActions')"
                        data-testid="stock-chat-action-menu"
                        @pointerdown.stop
                        @click.stop
                        @keydown.esc.stop="actionFor = null"
                    >
                        <button v-if="!m.mine && !m.guestCode && canWrite" type="button" role="menuitem" :class="MENU_ITEM" @click="reply(m)"><i class="pi pi-reply text-xs" aria-hidden="true" />{{ t('stock.chatReply') }}</button>
                        <button type="button" role="menuitem" :class="MENU_ITEM" data-testid="stock-chat-bookmark-toggle" @click="bookmark(m)">
                            <i class="pi text-xs" :class="isBookmarked(m.id) ? 'pi-bookmark-fill text-primary' : 'pi-bookmark'" aria-hidden="true" />{{ isBookmarked(m.id) ? t('stock.chatBookmarkOff') : t('stock.chatBookmark') }}
                        </button>
                        <button v-if="plainOf(m)" type="button" role="menuitem" :class="MENU_ITEM" @click="copy(m)"><i class="pi pi-copy text-xs" aria-hidden="true" />{{ t('stock.chatCopy') }}</button>
                        <button v-if="!m.mine" type="button" role="menuitem" :class="[MENU_ITEM, 'text-red-600 dark:text-red-400']" data-testid="stock-chat-block" @click="blockOf(m)"><i class="pi pi-ban text-xs" aria-hidden="true" />{{ t('stock.chatBlock') }}</button>
                    </div>
                    <p v-if="m.hidden" class="m-0 mt-0.5 text-[calc(0.8125rem*var(--chat-fs,1))] italic text-muted-color max-md:text-[calc(0.875rem*var(--chat-fs,1))]" data-testid="stock-chat-hidden">{{ t('stock.chatHidden') }}</p>
                    <template v-else>
                        <p v-if="m.html" class="m-0 mt-0.5 text-[calc(0.8125rem*var(--chat-fs,1))] leading-[1.45] [overflow-wrap:anywhere] max-md:text-[calc(0.875rem*var(--chat-fs,1))]">
                            <template v-for="(run, i) in runsOf(m.html)" :key="i">
                                <component :is="run.bold ? 'strong' : 'span'" :style="run.color ? { color: run.color } : undefined">
                                    <!-- 「@닉네임」 부르기 — 굵은 대표색, 누르면 그 회원의 글로 옮겨 가 잠깐 빛난다(사용자 2026-12-09) -->
                                    <template v-for="(part, j) in mentionParts(clean(run.text))" :key="j">
                                        <button
                                            v-if="part.nick"
                                            type="button"
                                            class="cursor-pointer rounded font-bold text-primary hover:underline focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                                            :title="t('stock.chatMentionJump', { name: part.nick })"
                                            data-testid="stock-chat-mention"
                                            @click="jumpToNick(part.nick, m)"
                                        >
                                            {{ part.text }}
                                        </button>
                                        <EmoticonText v-else :text="part.text" />
                                    </template>
                                </component>
                            </template>
                        </p>
                        <!-- 인용 카드(「채팅에 인용」) — 글은 그 글로, 공시는 DART 원문(새 창) -->
                        <component
                            :is="m.quote.kind === 'DISCLOSURE' ? 'a' : NuxtLinkComp"
                            v-if="m.quote"
                            v-bind="m.quote.kind === 'DISCLOSURE' ? { href: m.quote.url, target: '_blank', rel: 'noopener noreferrer' } : { to: m.quote.url }"
                            :class="UtilStock.quoteTone(m.quote.tone).bar"
                            class="mt-1 flex max-w-full items-center gap-2 rounded-r-lg border border-hairline border-l-[3px] bg-surface-50 px-2.5 py-1.5 hover:bg-surface-100 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary dark:bg-surface-800 dark:hover:bg-surface-700"
                            data-testid="stock-chat-quote-card"
                        >
                            <span class="min-w-0 flex-1">
                                <span class="block truncate text-[0.6875rem] font-semibold" :class="UtilStock.quoteTone(m.quote.tone).text">{{ quoteSource(m.quote) }}</span>
                                <span class="line-clamp-2 block text-[0.8125rem] font-semibold leading-snug text-color">{{ clean(m.quote.title) }}</span>
                                <StockChatQuoteChart v-if="m.quote.chart" :chart="m.quote.chart" />
                            </span>
                            <i class="pi shrink-0 text-xs text-muted-color" :class="m.quote.kind === 'DISCLOSURE' ? 'pi-external-link' : 'pi-angle-right'" aria-hidden="true" />
                            <span v-if="m.quote.kind === 'DISCLOSURE'" class="sr-only">({{ t('stock.chatNewWindow') }})</span>
                        </component>
                        <button
                            v-if="m.image"
                            type="button"
                            class="mt-1 block max-w-full cursor-zoom-in overflow-hidden rounded-md border border-hairline focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                            :aria-label="t('stock.chatImageOpen')"
                            data-testid="stock-chat-image"
                            @click="viewing = m.image"
                        >
                            <img :src="m.image.url" :width="m.image.width || undefined" :height="m.image.height || undefined" alt="" loading="lazy" decoding="async" class="block h-auto max-h-60 w-auto max-w-[min(15rem,100%)] object-contain" @load="onImageLoad" />
                        </button>
                    </template>
                    <p v-if="m.state === 'sending'" class="m-0 mt-0.5 text-[0.6875rem] text-muted-color">{{ t('stock.chatSending') }}</p>
                    <p v-else-if="m.state === 'failed'" class="m-0 mt-0.5 flex items-center gap-1 text-[0.6875rem] font-semibold text-red-600 dark:text-red-400" data-testid="stock-chat-failed">
                        <i class="pi pi-exclamation-circle text-[0.6875rem]" aria-hidden="true" />
                        <span>{{ t('stock.chatFailed') }}</span>
                        <span aria-hidden="true">·</span>
                        <button type="button" class="cursor-pointer underline underline-offset-2 hover:no-underline focus-visible:outline-2 focus-visible:outline-primary disabled:cursor-default disabled:opacity-50" :disabled="sending" @click="resend(m.id)">
                            {{ t('stock.chatResend') }}
                        </button>
                    </p>
                </div>
                </div>
            </div>
            <button
                v-if="newCount > 0"
                type="button"
                class="absolute bottom-2 left-1/2 inline-flex -translate-x-1/2 cursor-pointer items-center gap-1 whitespace-nowrap rounded-full bg-primary px-3 py-1.5 text-xs font-semibold text-primary-contrast shadow-md hover:bg-primary-emphasis focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
                data-testid="stock-chat-new"
                @click="jumpToBottom"
            >
                {{ t('stock.chatNewMessages', { n: newCount }) }}
                <i class="pi pi-arrow-down text-[0.625rem]" aria-hidden="true" />
            </button>
            <StockChatSettings v-if="settingsOpen" v-model:tab="settingsTab" :now="now" @close="closeSettings" />
        </div>

        <div class="relative shrink-0 border-t border-hairline px-3 py-2.5">
            <template v-if="canWrite">
                <!-- 붙인 이미지 — 올리는 중 · 올라감(지우기) -->
                <div v-if="attachment" class="mb-1.5 flex items-center gap-2" data-testid="stock-chat-attachment">
                    <div class="relative size-12 shrink-0 overflow-hidden rounded-md border border-hairline">
                        <img :src="attachment.previewUrl" :alt="t('stock.chatImageAttached')" class="size-full object-cover" />
                        <span v-if="attachment.state === 'uploading'" class="absolute inset-0 grid place-items-center bg-black/40" aria-hidden="true">
                            <i class="pi pi-spin pi-spinner text-sm text-white" />
                        </span>
                    </div>
                    <span class="min-w-0 flex-1 truncate text-xs text-muted-color" role="status">{{ attachment.state === 'uploading' ? t('stock.chatImageUploading') : t('stock.chatImageAttached') }}</span>
                    <button
                        type="button"
                        class="grid size-8 shrink-0 cursor-pointer place-items-center rounded-md text-muted-color hover:bg-surface-100 hover:text-color focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800"
                        :aria-label="t('stock.chatImageRemove')"
                        :title="t('stock.chatImageRemove')"
                        data-testid="stock-chat-attachment-remove"
                        @click="emit('remove-image')"
                    >
                        <i class="pi pi-times text-xs" aria-hidden="true" />
                    </button>
                </div>

                <!-- 붙인 인용(「채팅에 인용」 — 글 · 공시) — 한마디를 더해 보내거나 그대로 보낸다, × 로 뺀다 -->
                <div v-if="quote" class="mb-1.5 flex items-center gap-2 rounded-r-lg border border-hairline border-l-[3px] bg-surface-50 py-1 pl-2.5 pr-1 dark:bg-surface-800" :class="UtilStock.quoteTone(quote.tone).bar" data-testid="stock-chat-quote">
                    <i class="pi pi-reply shrink-0 -scale-x-100 text-xs" :class="UtilStock.quoteTone(quote.tone).text" aria-hidden="true" />
                    <span class="min-w-0 flex-1">
                        <span class="block truncate text-[0.6875rem] font-semibold" :class="UtilStock.quoteTone(quote.tone).text">{{ t('stock.chatQuoteLabel') }} · {{ quoteSource(quote) }}</span>
                        <span class="block truncate text-xs font-semibold">{{ quote.title }}</span>
                    </span>
                    <button
                        type="button"
                        class="grid size-8 shrink-0 cursor-pointer place-items-center rounded-md text-muted-color hover:bg-surface-100 hover:text-color focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-700"
                        :aria-label="t('stock.chatQuoteRemove')"
                        :title="t('stock.chatQuoteRemove')"
                        data-testid="stock-chat-quote-remove"
                        @click="emit('remove-quote')"
                    >
                        <i class="pi pi-times text-xs" aria-hidden="true" />
                    </button>
                </div>

                <!-- 비회원 — 처음 보낼 때 한 번(입력 칸에 들어오면 미리 풀기 시작) -->
                <StockChatCaptcha
                    v-if="showCaptcha"
                    class="mb-1.5"
                    :submitting="sending"
                    @update:token="captchaToken = $event"
                    @update:problem="captchaProblem = $event"
                    @enter="submit"
                />

                <!--
                    입력 줄(사용자 2026-12-08 「종목 선택 빼고 그 자리에 굵게·색상」): [굵게 · 글자색(팔레트) · 이모지·로보티콘] [입력 칸] [보내기].
                    모바일은 두 줄(사용자 2026-12-08 「상단에 굵게·글자색·이모티콘, 아래에 입력 칸 가로로 넓게」) — 도구 줄이 한 줄을 다 차지하고, 입력 칸 · 보내기가 아랫줄.
                -->
                <!-- 「/」 로 고른 종목(메시지 하나에 하나) — 보내면 메시지에 칩으로 붙는다, × 로 뺀다 -->
                <div v-if="stockKey && picked" class="mb-1.5 flex" data-testid="stock-chat-picked">
                    <span class="inline-flex max-w-full items-center gap-1 rounded-full bg-primary/10 py-0.5 pl-2.5 pr-1 text-xs font-semibold text-primary">
                        <i class="pi text-[0.6875rem]" :class="picked.quoted ? 'pi-chart-line' : 'pi-building'" aria-hidden="true" />
                        <span class="truncate">{{ localizedName(picked.name, picked.nameEn) }}</span>
                        <button
                            type="button"
                            class="grid size-5 shrink-0 cursor-pointer place-items-center rounded-full hover:bg-primary/15 focus-visible:outline-2 focus-visible:outline-primary"
                            :aria-label="t('stock.chatStockRemove', { name: localizedName(picked.name, picked.nameEn) })"
                            data-testid="stock-chat-picked-remove"
                            @click="clearStock"
                        >
                            <i class="pi pi-times text-[0.625rem]" aria-hidden="true" />
                        </button>
                    </span>
                </div>
                <form class="flex gap-1.5 max-md:flex-wrap max-md:gap-y-1" data-testid="stock-chat-form" @submit.prevent="submit">
                    <div class="flex shrink-0 items-center gap-0.5 max-md:basis-full max-md:gap-1" role="toolbar" :aria-label="t('stock.chatTools')" :aria-controls="inputId">
                        <button
                            type="button"
                            class="grid size-9 shrink-0 cursor-pointer place-items-center rounded-lg text-sm font-black focus-visible:outline-2 focus-visible:outline-primary max-md:size-10"
                            :class="bold ? 'bg-surface-200 text-color dark:bg-surface-700' : 'text-muted-color hover:bg-surface-100 hover:text-color dark:hover:bg-surface-800'"
                            :aria-pressed="bold"
                            :aria-label="t('richEditor.bold')"
                            :title="t('richEditor.bold')"
                            data-testid="stock-chat-bold"
                            @mousedown.prevent
                            @click="inputRef?.toggleBold()"
                        >
                            B
                        </button>
                        <div ref="colorWrap" class="relative shrink-0">
                            <button
                                type="button"
                                class="grid size-9 cursor-pointer place-items-center rounded-lg text-muted-color hover:bg-surface-100 hover:text-color focus-visible:outline-2 focus-visible:outline-primary max-md:size-10 dark:hover:bg-surface-800"
                                aria-haspopup="true"
                                :aria-expanded="colorOpen"
                                :aria-label="t('richEditor.textColor')"
                                :title="t('richEditor.textColor')"
                                data-testid="stock-chat-color"
                                @mousedown.prevent
                                @click="colorOpen = !colorOpen"
                            >
                                <span class="text-sm font-bold underline decoration-[3px] underline-offset-2" :style="{ textDecorationColor: lastColor ?? 'currentColor' }" aria-hidden="true">A</span>
                            </button>
                            <div
                                v-if="colorOpen"
                                class="absolute bottom-full left-0 z-10 mb-1 flex gap-1 rounded-lg border border-hairline bg-surface-0 p-1.5 shadow-md dark:bg-surface-900"
                                role="group"
                                :aria-label="t('richEditor.textColor')"
                                data-testid="stock-chat-palette"
                                @keydown.esc.stop="colorOpen = false"
                            >
                                <button
                                    type="button"
                                    class="grid size-6 cursor-pointer place-items-center rounded-full border border-hairline-strong text-[0.6875rem] font-bold text-color focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                                    :aria-label="t('richEditor.colorDefault')"
                                    :title="t('richEditor.colorDefault')"
                                    @mousedown.prevent
                                    @click="pickColor(null)"
                                >
                                    A
                                </button>
                                <button
                                    v-for="c in colors"
                                    :key="c.value"
                                    type="button"
                                    class="size-6 cursor-pointer rounded-full focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                                    :style="{ backgroundColor: c.value }"
                                    :aria-label="t(`richEditor.color.${c.key}`)"
                                    :title="t(`richEditor.color.${c.key}`)"
                                    @mousedown.prevent
                                    @click="pickColor(c.value)"
                                />
                            </div>
                        </div>
                        <!-- 이모지·로보티콘 고르기 — 글자색 오른쪽(사용자 2026-12-08 「이모티콘 영역을 A 색 글 우측에」), B 와 같은 크기·모양 -->
                        <EmoticonPicker
                            ref="pickerRef"
                            icon
                            button-class="size-9! p-0! rounded-lg! max-md:size-10!"
                            :disabled="sending"
                            @emoji="inputRef?.insertText($event)"
                            @emoticon="inputRef?.insertEmoticon($event)"
                        />
                    </div>
                    <div
                        class="flex min-w-0 flex-1 items-center rounded-lg border bg-surface-50 focus-within:outline-2 focus-within:outline-primary dark:bg-surface-800"
                        :class="over ? 'border-red-500' : 'border-hairline-strong'"
                    >
                        <StockChatInput
                            ref="inputRef"
                            v-model="draft"
                            :input-id="inputId"
                            :label="t('stock.chatInput')"
                            :placeholder="t('stock.chatPlaceholder')"
                            :described-by="noteId"
                            :image-paste="member"
                            :menu-open="menuOpen"
                            :controls="menuId"
                            :active-descendant="activeOptionId"
                            @enter="submit"
                            @focus="captchaWanted = true"
                            @paste-image="emit('paste-image', $event)"
                            @paste-image-denied="emit('notice', t('stock.chatImageLogin'))"
                            @bold-change="bold = $event"
                            @trigger="onTrigger"
                            @menu-key="onMenuKey"
                        />
                    </div>
                    <button
                        type="submit"
                        class="grid size-9 shrink-0 cursor-pointer place-items-center rounded-lg bg-primary text-primary-contrast hover:bg-primary-emphasis focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:cursor-default disabled:opacity-50 max-md:size-11"
                        :aria-label="t('stock.chatSend')"
                        :disabled="sending || !sendable"
                        data-testid="stock-chat-send"
                    >
                        <i class="pi pi-send text-sm" aria-hidden="true" />
                    </button>
                </form>
                <!--
                    「/」 넣기 · 「@」 부르기 상자(사용자 2026-12-08 「한마디 남기기에 / 기능과 @ 기능」) — 입력 줄 위에 뜬다.
                    「/」 = 로보티콘·이모지(고르기 창) · 사진(회원 — 파일 고르기) · 굵게 · 글자색, 이어 친 글자로 거른다(한·영 낱말).
                    「@」 = 지금 대화에 보이는 회원 닉네임(최근 순 8명, 나·비회원 빼고) — 고르면 `@닉네임 ` 글자. 알림은 보내지 않고, 나를 부른 줄은 목록에서 노란 띠로 보인다.
                    ↑↓·Enter·Tab·Esc 는 입력 칸이 넘겨 준다(`menu-key`), 마우스로도 고른다(누를 때 칸 초점 유지).
                -->
                <div v-if="mentionEmpty" class="absolute inset-x-3 bottom-full z-20 mb-1 overflow-hidden rounded-lg border border-hairline bg-surface-0 shadow-lg dark:bg-surface-900" role="status" data-testid="stock-chat-menu-empty">
                    <p class="m-0 border-b border-hairline px-2.5 py-1.5 text-[0.6875rem] font-semibold text-muted-color">{{ menuTitle }}</p>
                    <p class="m-0 flex items-start gap-2 px-2.5 py-2.5 text-xs leading-relaxed text-muted-color">
                        <i class="pi pi-at mt-0.5 shrink-0 text-xs" aria-hidden="true" />
                        <span>{{ trigger?.query ? t('stock.chatMentionNoMatch', { q: trigger.query }) : t('stock.chatMentionNone') }}</span>
                    </p>
                </div>
                <div v-if="menuOpen" class="absolute inset-x-3 bottom-full z-20 mb-1 overflow-hidden rounded-lg border border-hairline bg-surface-0 shadow-lg dark:bg-surface-900" data-testid="stock-chat-menu">
                    <p class="m-0 border-b border-hairline px-2.5 py-1.5 text-[0.6875rem] font-semibold text-muted-color" aria-hidden="true">{{ menuTitle }}</p>
                    <ul :id="menuId" role="listbox" :aria-label="menuTitle" class="m-0 max-h-56 list-none overflow-y-auto p-1">
                        <li
                            v-for="(item, i) in menuItems"
                            :id="`${menuId}-${i}`"
                            :key="item.key"
                            role="option"
                            :aria-selected="i === menuIndex"
                            class="flex cursor-pointer items-center gap-2 rounded-md px-2.5 py-1.5 text-[0.8125rem] max-md:py-2.5 max-md:text-sm"
                            :class="i === menuIndex ? 'bg-surface-100 dark:bg-surface-800' : ''"
                            :data-testid="`stock-chat-menu-${item.key}`"
                            @mousedown.prevent
                            @mouseenter="menuIndex = i"
                            @click="choose(item)"
                        >
                            <span class="grid size-5 shrink-0 place-items-center text-xs text-muted-color" aria-hidden="true">
                                <i v-if="item.icon" class="pi" :class="item.icon" />
                                <b v-else-if="item.glyph" class="font-black">{{ item.glyph }}</b>
                                <i v-else class="pi pi-at" />
                            </span>
                            <span class="min-w-0 truncate font-semibold" :class="item.nickClass">{{ item.label }}</span>
                            <span v-if="item.hint" class="ml-auto shrink-0 text-[0.6875rem] text-muted-color">{{ item.hint }}</span>
                        </li>
                    </ul>
                </div>
                <input v-if="member" ref="fileRef" type="file" accept="image/png,image/jpeg,image/webp" class="hidden" tabindex="-1" aria-hidden="true" data-testid="stock-chat-file" @change="onFile" />
                <!-- 비회원만 — 로그인 권유 한 줄. 글자 수 표시는 뺐다(사용자 2026-12-08 「글자 수도 없애고」 — 넘치면 입력 칸 테두리가 빨개지고 보낼 때 안내) -->
                <p v-if="!member" class="m-0 mt-1.5 truncate text-[0.6875rem] text-muted-color" data-testid="stock-chat-guest-hint">
                    {{ t('stock.chatGuestHint') }}
                    <NuxtLink :to="loginTo" class="font-semibold text-primary hover:underline">{{ t('stock.chatLogin') }}</NuxtLink>
                </p>
            </template>
            <div v-else class="flex items-center gap-2" data-testid="stock-chat-login">
                <span class="min-w-0 flex-1 text-[0.8125rem] text-muted-color">{{ t('stock.chatLoginText') }}</span>
                <Button as="router-link" :to="loginTo" :label="t('stock.chatLogin')" size="small" />
            </div>
            <!--
                안내(너무 빠름 · 링크 · 실패 등)는 입력 영역 바로 위에 잠깐 떠서 보인다 — 자리를 차지하지 않는다(사용자 2026-12-08 규칙 한 줄 없앰 「영역만 차지」).
                안내가 없을 때는 비어 있는 화면 읽기용 알림 자리만 남는다(aria-live 는 미리 있어야 새 안내를 읽는다).
            -->
            <p
                :id="noteId"
                class="pointer-events-none absolute inset-x-3 bottom-full z-10 m-0 mb-1.5 rounded-lg bg-surface-800 px-2.5 py-1.5 text-xs font-semibold text-surface-0 shadow-md dark:bg-surface-100 dark:text-surface-900"
                :class="notice ? '' : 'sr-only'"
                aria-live="polite"
                data-testid="stock-chat-note"
            >
                {{ notice }}
            </p>
        </div>

        <StockChatImageViewer :image="viewing" @close="viewing = null" />
    </section>
</template>

<script setup lang="ts">
import type { RouteLocationRaw } from 'vue-router';
import type { StockChatImage, StockChatQuote, StockChatStock, StockChatStockOption } from '~/composables/stock/api/useStockApi.types';
import type { StockChatAttachment, StockChatConnection, StockChatLine, StockChatSettingsTab } from '~/composables/stock/useStockChat.types';
import type { GuestCaptchaProblem } from '~/composables/board/useGuestCaptcha.types';
import type { StockChatMentionPart, StockChatRun } from '~/utils/util-stock-chat';
import UtilPostMessages from '~/utils/util-post-messages';
import UtilStock from '~/utils/util-stock';
import UtilStockChat from '~/utils/util-stock-chat';
import UtilStockMessages from '~/utils/util-stock-messages';
import UtilRichFormats from '#layers/rich-editor/utils/util-rich-formats';
import UtilStockChatPrefs from '~/utils/util-stock-chat-prefs';

interface Props {
    messages: StockChatLine[];
    /** 모바일 전체 화면으로 열렸으면 돌아갈 곳 — 머리에 「‹ 불장연구소」·✕ (md 이상에는 없다) */
    closeTo?: RouteLocationRaw | null;
    stocks: StockChatStock[];
    online: number;
    status: 'loading' | 'ready' | 'error';
    errorMessage?: string;
    /** 로그인했는가 */
    member?: boolean;
    /** 비회원도 쓸 수 있다(채팅 설정) — 아니면 비회원은 입력 대신 로그인 안내 */
    guestWrite?: boolean;
    /** 비회원 — 보내기 전에 자동입력 방지를 (다시) 거쳐야 한다 */
    needCaptcha?: boolean;
    sending?: boolean;
    /** 입력 줄 아래 안내 — 비면 규칙 한 줄 */
    notice?: string;
    /** 「n분 전」의 기준 시각(ms) — 부르는 쪽이 주기적으로 바꿔 글자를 새로 그린다 */
    now?: number;
    /** 로그인 주소(돌아오면 채팅) */
    loginTo: RouteLocationRaw;
    /** 실시간 연결 상태 */
    connection?: StockChatConnection;
    /** 더 이전 메시지가 있다 */
    hasMore?: boolean;
    loadingOlder?: boolean;
    /** 내 닉네임(회원) — 「@」 후보에서 빼고, 나를 부른 줄을 표시한다 */
    myNickname?: string;
    /** 입력 줄 위에 붙은 이미지 */
    attachment?: StockChatAttachment | null;
    /** 입력 줄 위에 붙은 인용(「채팅에 인용」 — 글 · 공시) */
    quote?: StockChatQuote | null;
}

const props = withDefaults(defineProps<Props>(), {
    closeTo: null,
    errorMessage: '',
    member: false,
    guestWrite: false,
    needCaptcha: false,
    sending: false,
    notice: '',
    now: () => Date.now(),
    connection: 'connected',
    hasMore: false,
    loadingOlder: false,
    attachment: null,
    quote: null,
    myNickname: '',
});

/** 거르는 종목 키(빈 글자 = 전체) */
const filter = defineModel<string>('filter', { default: '' });
/** 입력 중인 글 — 정리한 HTML(strong · span style="color:팔레트값") */
const draft = defineModel<string>('draft', { default: '' });
/** 종목 태그 키(빈 글자 = 종목 없음) — 입력 칸에서 「/이름」 으로 고른다(시세 항목 또는 국내 상장사 `kr:종목코드`). 부르는 쪽이 보낸 뒤 비운다 */
const stockKey = defineModel<string>('stockKey', { default: '' });
/** 고른 종목(칩 이름 · 보내는 중 줄의 칩) — 부르는 쪽이 키를 비우면 같이 비운다 */
const picked = defineModel<StockChatStockOption | null>('picked', { default: null });

const emit = defineEmits<{
    /** 보내기 — 비회원 자동입력 방지 토큰(필요 없으면 빈 글자) */
    send: [captchaToken: string];
    retry: [];
    /** 실패한 줄 다시 보내기 */
    resend: [id: string, captchaToken: string];
    'load-older': [];
    'paste-image': [file: File];
    'remove-image': [];
    /** 붙인 인용 빼기 */
    'remove-quote': [];
    /** 카드가 막은 까닭(자동입력 방지 · 비회원 이미지 · 글자 수) — 부르는 쪽이 입력 줄 아래 안내로 */
    notice: [text: string];
    /** 메시지의 종목 칩(시세 항목)을 눌렀다 — 그 차트로 */
    'open-stock': [key: string];
}>();

const { t } = useI18n();
const time = useDisplayTime();
const { localizedName } = useLocalizedName();
const headingId = useId();
const inputId = useId();
const noteId = useId();

const NuxtLinkComp = resolveComponent('NuxtLink');
// ── 채팅 설정(이 브라우저에만) ──
const { prefs, isBlocked, block, isBookmarked, toggleBookmark } = useStockChatPrefs();
const fontScale = computed(() => UtilStockChatPrefs.fontScale(prefs.value.fontStep));
/** 비속어 가림(설정 켬일 때) */
function clean(text: string): string {
    return prefs.value.profanity ? UtilStockChatPrefs.mask(text) : text;
}
const chips = computed(() => [{ key: '', label: t('stock.chatAll') }, ...props.stocks.map((s) => ({ key: s.key, label: localizedName(s.name, s.nameEn) }))]);
/** 보이는 줄 — 종목 거르기 + 채팅 설정(차단한 사람 · 회원 채팅만 — 내 것은 늘 보인다) */
const shown = computed(() =>
    props.messages.filter((m) => {
        if (filter.value && m.stock?.key !== filter.value) return false;
        if (m.mine) return true;
        if (prefs.value.membersOnly && m.guestCode) return false;
        return !isBlocked(m);
    }),
);

/** 받은 HTML → 서식 조각(같은 HTML 은 한 번만 정리한다) */
const runCache = new Map<string, StockChatRun[]>();
function runsOf(html: string): StockChatRun[] {
    let runs = runCache.get(html);
    if (!runs) {
        if (runCache.size > 500) runCache.clear();
        runs = UtilStockChat.runs(html);
        runCache.set(html, runs);
    }
    return runs;
}

// ── 입력 ──
const inputRef = ref<{
    toggleBold: () => void;
    applyColor: (hex: string | null) => void;
    insertText: (text: string) => void;
    insertEmoticon: (id: string) => void;
    replaceTrigger: (text: string) => void;
    element: () => HTMLElement | null;
    focus: () => void;
} | null>(null);
const pickerRef = ref<{ show: (tab: 'emoticon' | 'jjal', anchor?: HTMLElement | null) => void } | null>(null);
const canWrite = computed(() => props.member || props.guestWrite);
const plainText = computed(() => UtilStockChat.plain(UtilStockChat.runs(draft.value)));
const length = computed(() => UtilStockChat.length(plainText.value));
const over = computed(() => length.value > UtilStock.CHAT_MAX);
const sendable = computed(() => (plainText.value.length > 0 || props.attachment?.state === 'ready' || !!props.quote) && props.attachment?.state !== 'uploading');
/** 커서 자리가 굵게인가(B 눌림 표시) */
const bold = ref(false);

/** 글자색 팔레트 — 서버 RichText colorSpan 팔레트와 같은 값 */
const colors = UtilRichFormats.TEXT_COLORS;
const colorOpen = ref(false);
const colorWrap = ref<HTMLElement | null>(null);
/** 마지막으로 고른 색(A 밑줄) — 기본 색이면 null */
const lastColor = ref<string | null>(null);
function pickColor(hex: string | null): void {
    lastColor.value = hex;
    colorOpen.value = false;
    inputRef.value?.applyColor(hex);
}
function onOutside(e: PointerEvent): void {
    if (colorWrap.value && !colorWrap.value.contains(e.target as Node)) colorOpen.value = false;
}
watch(colorOpen, (open) => {
    if (open) document.addEventListener('pointerdown', onOutside);
    else document.removeEventListener('pointerdown', onOutside);
});

// ── 「/」 넣기 · 「@」 부르기 ──
interface MenuItem {
    key: string;
    label: string;
    icon?: string;
    glyph?: string;
    hint?: string;
    nickClass?: string;
    run: () => void;
}
/** 「/」 항목 — 찾기 낱말(한·영)로 거른다. 사진은 회원만 */
const SLASH = [
    { key: 'emoticon', icon: 'pi-face-smile', words: ['로보티콘', '이모지', '이모티콘', 'robotikon', 'emoji', 'emoticon'] },
    { key: 'image', icon: 'pi-image', words: ['사진', '이미지', 'image', 'photo'], memberOnly: true },
    { key: 'bold', glyph: 'B', words: ['굵게', '강조', 'bold'] },
    { key: 'color', icon: 'pi-palette', words: ['글자색', '색', 'color'] },
] as const;
/** 「/」 종목 후보 — 서버가 시세 항목 먼저, 그다음 국내 상장사(최대 12개). 친 글자가 바뀌면 잠깐 기다렸다 다시 찾는다 */
const api = useStockApi();
const stockOptions = ref<StockChatStockOption[]>([]);
let stockAbort: AbortController | null = null;
let stockTimer: ReturnType<typeof setTimeout> | undefined;
function pickStock(o: StockChatStockOption): void {
    inputRef.value?.replaceTrigger('');
    stockKey.value = o.key;
    picked.value = o;
}
function clearStock(): void {
    stockKey.value = '';
    picked.value = null;
    inputRef.value?.focus();
}
/** 「@」 후보 수 */
const MENTION_MAX = 8;
const menuId = useId();
const trigger = ref<{ kind: '/' | '@'; query: string } | null>(null);
const menuIndex = ref(0);
const fileRef = ref<HTMLInputElement | null>(null);

function slashRun(key: (typeof SLASH)[number]['key']): void {
    inputRef.value?.replaceTrigger('');
    if (key === 'emoticon') pickerRef.value?.show('emoticon', inputRef.value?.element() ?? null);
    else if (key === 'image') fileRef.value?.click();
    else if (key === 'bold') inputRef.value?.toggleBold();
    else colorOpen.value = true;
}

const menuItems = computed<MenuItem[]>(() => {
    const tr = trigger.value;
    if (!tr) return [];
    const q = tr.query.toLowerCase();
    if (tr.kind === '/') {
        const stocks: MenuItem[] = stockOptions.value.map((o) => ({
            key: `stock-${o.key}`,
            label: localizedName(o.name, o.nameEn),
            icon: o.quoted ? 'pi-chart-line' : 'pi-building',
            hint: o.code ?? '',
            run: () => pickStock(o),
        }));
        // 글자를 치면 종목이 먼저(「/삼」 — 사용자 2026-12-08), 빈 「/」 는 넣기 항목 다음에 시세 항목
        const commands: MenuItem[] = SLASH.filter((s) => (!('memberOnly' in s) || props.member) && (!q || s.words.some((w) => w.toLowerCase().includes(q)) || t(`stock.chatSlash.${s.key}`).toLowerCase().includes(q))).map((s) => ({
            key: s.key,
            label: t(`stock.chatSlash.${s.key}`),
            icon: 'icon' in s ? s.icon : undefined,
            glyph: 'glyph' in s ? s.glyph : undefined,
            run: () => slashRun(s.key),
        }));
        return q ? [...stocks, ...commands] : [...commands, ...stocks];
    }
    // 지금 대화에 보이는 회원 닉네임 — 최근 순, 나 · 비회원 빼고
    const seen = new Set<string>();
    const out: MenuItem[] = [];
    for (let i = props.messages.length - 1; i >= 0 && out.length < MENTION_MAX; i--) {
        const m = props.messages[i]!;
        if (m.guestCode || !m.nickname || m.mine || m.nickname === props.myNickname || seen.has(m.nickname)) continue;
        seen.add(m.nickname);
        if (q && !m.nickname.toLowerCase().includes(q)) continue;
        const nickname = m.nickname;
        out.push({
            key: `at-${nickname}`,
            label: nickname,
            hint: m.level !== null ? t('stock.chatLevel', { n: m.level }) : '',
            nickClass: UtilStock.nickClass(nickname),
            run: () => inputRef.value?.replaceTrigger(`@${nickname} `),
        });
    }
    return out;
});
const menuOpen = computed(() => menuItems.value.length > 0);
/** 「@」 를 쳤는데 부를 회원이 없다 — 상자는 안내만 띄운다(키는 입력 칸이 그대로 받는다 — Enter 로 보내기). 사용자 2026-12-09 「@ 부르기 안 되는 것 같은데」: 빈 목록이면 아무것도 안 떠서 고장처럼 보였다 */
const mentionEmpty = computed(() => trigger.value?.kind === '@' && menuItems.value.length === 0);
const activeOptionId = computed(() => (menuOpen.value ? `${menuId}-${menuIndex.value}` : ''));
const menuTitle = computed(() => t(trigger.value?.kind === '@' ? 'stock.chatMenuMention' : stockOptions.value.length ? 'stock.chatMenuSlashStock' : 'stock.chatMenuSlash'));
watch(
    () => (trigger.value?.kind === '/' ? trigger.value.query.trim() : null),
    (q) => {
        clearTimeout(stockTimer);
    clearTimeout(flashTimer);
        stockAbort?.abort();
        stockAbort = null;
        if (q === null) {
            stockOptions.value = [];
            return;
        }
        stockTimer = setTimeout(
            async () => {
                const ctl = new AbortController();
                stockAbort = ctl;
                try {
                    const res = await api.chatStocks(q, ctl.signal);
                    if (!ctl.signal.aborted) stockOptions.value = res.items;
                } catch {
                    // 못 찾으면 넣기 항목만 — 안내는 띄우지 않는다
                    if (!ctl.signal.aborted) stockOptions.value = [];
                }
            },
            q ? 150 : 0,
        );
    },
);
watch(stockKey, (key) => {
    if (!key) picked.value = null;
});
watch(menuItems, (items) => {
    if (menuIndex.value >= items.length) menuIndex.value = 0;
});

function onTrigger(value: { kind: '/' | '@'; query: string } | null): void {
    trigger.value = value;
    menuIndex.value = 0;
}
function onMenuKey(key: 'up' | 'down' | 'pick' | 'close'): void {
    const n = menuItems.value.length;
    if (key === 'close' || n === 0) {
        trigger.value = null;
        return;
    }
    if (key === 'up') menuIndex.value = (menuIndex.value - 1 + n) % n;
    else if (key === 'down') menuIndex.value = (menuIndex.value + 1) % n;
    else choose(menuItems.value[menuIndex.value]!);
}
function choose(item: MenuItem): void {
    trigger.value = null;
    item.run();
}
/** 「/사진」 — 고른 파일은 붙여 넣기와 같은 길(`paste-image` — 검사·올리기는 부르는 쪽) */
function onFile(e: Event): void {
    const input = e.target as HTMLInputElement;
    const file = input.files?.[0] ?? null;
    input.value = '';
    if (file) emit('paste-image', file);
}

/** 나를 부른 줄(`@내닉네임`) — 목록에서 노란 띠 */
function mentionsMe(m: StockChatLine): boolean {
    const me = props.myNickname;
    if (!me || m.mine || m.hidden) return false;
    const text = m.text || UtilStockChat.plain(runsOf(m.html));
    // 「@닉네임」 뒤가 끝 · 띄어쓰기 · 문장부호일 때만(「@철수」 가 「@철수네」 에 걸리지 않게), 앞은 처음이나 띄어쓰기
    const tag = `@${me}`;
    for (let at = text.indexOf(tag); at >= 0; at = text.indexOf(tag, at + 1)) {
        const before = at === 0 ? ' ' : text[at - 1]!;
        const after = text[at + tag.length] ?? ' ';
        if (/\s/.test(before) && /[\s.,!?~]/.test(after)) return true;
    }
    return false;
}
onBeforeUnmount(() => {
    document.removeEventListener('pointerdown', onOutside);
    document.removeEventListener('pointerdown', closeActions);
    clearTimeout(stockTimer);
    stockAbort?.abort();
    void audio?.close();
});

// ── 채팅 설정 판 ──
const settingsOpen = ref(false);
const settingsTab = ref<StockChatSettingsTab>('settings');
function openSettings(tab: StockChatSettingsTab): void {
    actionFor.value = null;
    settingsTab.value = tab;
    settingsOpen.value = true;
}
function closeSettings(): void {
    settingsOpen.value = false;
}

/** 인용 출처 글자 — 글은 게시판 이름, 그 밖은 「종류 · 출처」(공시 · 회사 · 경제 일정 · 날짜 …) */
function quoteSource(q: StockChatQuote): string {
    if (q.kind === 'POST') return q.source ?? '';
    const kind = t(`stock.chatQuoteKind.${q.kind}`);
    return q.source ? `${kind} · ${q.source}` : kind;
}

// ── 메시지 메뉴(답글 · 북마크 · 복사 · 차단) ──
const MENU_ITEM =
    'flex w-full cursor-pointer items-center gap-2 whitespace-nowrap px-3 py-2 text-left text-[0.8125rem] font-semibold hover:bg-surface-100 focus-visible:bg-surface-100 focus-visible:outline-none max-md:py-2.5 max-md:text-sm dark:hover:bg-surface-800 dark:focus-visible:bg-surface-800';
/** 메뉴를 연 메시지 ID */
const actionFor = ref<string | null>(null);
function closeActions(): void {
    actionFor.value = null;
}
watch(actionFor, (id) => {
    if (id) document.addEventListener('pointerdown', closeActions);
    else document.removeEventListener('pointerdown', closeActions);
});
/** 태그 · 서식 뗀 글자(복사 · 북마크) */
function plainOf(m: StockChatLine): string {
    return m.text || UtilStockChat.plain(runsOf(m.html));
}
function nameOf(m: StockChatLine): string {
    return UtilStockMessages.chatName(t, m);
}
// ── 「@닉네임」 부르기 — 굵은 대표색 · 누르면 그 회원의 글로 ──
/** 대화에 보이는 회원 닉네임(나 포함) — 부르기 맞추기에 쓴다 */
const knownNicks = computed(() => [...new Set([...props.messages.flatMap((m) => (m.guestCode || !m.nickname ? [] : [m.nickname])), ...(props.myNickname ? [props.myNickname] : [])])]);
function mentionParts(text: string): StockChatMentionPart[] {
    return UtilStockChat.mentions(text, knownNicks.value);
}
/** 잠깐 빛나는 줄 */
const flashId = ref<StockChatLine['id'] | null>(null);
let flashTimer: ReturnType<typeof setTimeout> | undefined;
/**
 * 부른 회원의 글로 옮겨 간다 — 이 줄보다 앞선 그 회원의 마지막 글(없으면 보이는 줄 가운데 그 회원의 마지막 글). 채팅 목록 안에서만 굴리고(페이지는 그대로) 그 줄이 잠깐 빛난다.
 * 불러온 대화에 그 회원 글이 없으면 알림만.
 */
function jumpToNick(nick: string, from: StockChatLine): void {
    const list = shown.value;
    const at = list.findIndex((m) => m.id === from.id);
    const mine = (m: StockChatLine): boolean => !m.guestCode && m.nickname === nick && !m.hidden;
    const target = list.slice(0, Math.max(0, at)).findLast(mine) ?? list.findLast(mine) ?? null;
    const log = logEl.value;
    const el = target && log ? log.querySelector<HTMLElement>(`[data-msg-id="${CSS.escape(String(target.id))}"]`) : null;
    if (!target || !log || !el) {
        emit('notice', t('stock.chatMentionNotLoaded', { name: nick }));
        return;
    }
    const top = log.scrollTop + (el.getBoundingClientRect().top - log.getBoundingClientRect().top) - (log.clientHeight - el.offsetHeight) / 2;
    log.scrollTo({ top: Math.max(0, top), behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' });
    clearTimeout(flashTimer);
    flashId.value = null;
    void nextTick(() => {
        flashId.value = target.id;
        flashTimer = setTimeout(() => (flashId.value = null), 1600);
    });
}

function reply(m: StockChatLine): void {
    actionFor.value = null;
    inputRef.value?.insertText(`@${m.nickname} `);
    inputRef.value?.focus();
}
function bookmark(m: StockChatLine): void {
    actionFor.value = null;
    const on = toggleBookmark(m, nameOf(m), plainOf(m));
    emit('notice', on ? t('stock.chatBookmarked') : t('stock.chatUnbookmarked'));
}
async function copy(m: StockChatLine): Promise<void> {
    actionFor.value = null;
    try {
        await navigator.clipboard.writeText(plainOf(m));
        emit('notice', t('stock.chatCopied'));
    } catch {
        emit('notice', t('stock.chatCopyFailed'));
    }
}
function blockOf(m: StockChatLine): void {
    actionFor.value = null;
    const name = nameOf(m);
    block(m, name);
    emit('notice', t('stock.chatBlockedDone', { name }));
}

// ── @멘션 알림 소리(설정 켬) — 실시간으로 새로 온, 나를 부른 줄에만 짧은 벨 두 번 ──
let audio: AudioContext | null = null;
/** 소리 준비 — 브라우저는 사람이 누른 뒤에만 소리를 허락하므로, 카드를 누를 때 미리 열어 둔다(알림이 켜져 있을 때만) */
function unlockAudio(): void {
    if (!prefs.value.mentionSound) return;
    try {
        audio ??= new AudioContext();
        if (audio.state === 'suspended') void audio.resume();
    } catch {
        // 소리를 낼 수 없는 브라우저
    }
}
function ding(): void {
    try {
        audio ??= new AudioContext();
        if (audio.state === 'suspended') void audio.resume();
        const ctx = audio;
        for (const [at, freq] of [
            [0, 880],
            [0.14, 1320],
        ] as const) {
            const osc = ctx.createOscillator();
            const gain = ctx.createGain();
            osc.type = 'sine';
            osc.frequency.value = freq;
            gain.gain.setValueAtTime(0.0001, ctx.currentTime + at);
            gain.gain.exponentialRampToValueAtTime(0.18, ctx.currentTime + at + 0.01);
            gain.gain.exponentialRampToValueAtTime(0.0001, ctx.currentTime + at + 0.22);
            osc.connect(gain).connect(ctx.destination);
            osc.start(ctx.currentTime + at);
            osc.stop(ctx.currentTime + at + 0.25);
        }
    } catch {
        // 소리를 낼 수 없는 브라우저(자동 재생 막힘 등)면 조용히 넘어간다
    }
}
// 설정에서 멘션 알림을 켜면 한 번 들려준다(켜는 클릭이 소리 허락도 겸한다)
watch(
    () => prefs.value.mentionSound,
    (on, was) => {
        if (on && was === false) ding();
    },
);
watch(
    () => props.messages.at(-1)?.id,
    (last, prev) => {
        if (!prefs.value.mentionSound || !prev || !last || props.status !== 'ready') return;
        const at = props.messages.findIndex((m) => m.id === prev);
        if (at < 0) return;
        if (props.messages.slice(at + 1).some((m) => !m.state && !isBlocked(m) && mentionsMe(m))) ding();
    },
);

// ── 단축키(카드 안에 초점이 있을 때 — 입력 칸 · 설정 판 밖): / 입력 칸 · Esc 닫기 · G G 맨 아래 · ? 도움말 ──
let lastG = 0;
function onKey(e: KeyboardEvent): void {
    if (e.key === 'Escape') {
        if (actionFor.value) {
            actionFor.value = null;
            e.preventDefault();
        } else if (settingsOpen.value) {
            closeSettings();
            e.preventDefault();
        }
        return;
    }
    const target = e.target as HTMLElement | null;
    if (e.ctrlKey || e.metaKey || e.altKey || settingsOpen.value || !target || target.isContentEditable || /^(INPUT|TEXTAREA|SELECT)$/.test(target.tagName)) return;
    if (e.key === '/') {
        e.preventDefault();
        inputRef.value?.focus();
    } else if (e.key === '?') {
        e.preventDefault();
        openSettings('keys');
    } else if (e.key === 'g' || e.key === 'G') {
        const nowMs = Date.now();
        if (nowMs - lastG < 600) {
            jumpToBottom();
            lastG = 0;
        } else lastG = nowMs;
    }
}


// ── 비회원 자동입력 방지 ──
/** 입력 칸에 들어온 적이 있다 — 그때부터 미리 풀기 시작 */
const captchaWanted = ref(false);
const captchaToken = ref('');
const captchaProblem = ref<GuestCaptchaProblem | null>('PENDING');
const askCaptcha = computed(() => !props.member && props.guestWrite && props.needCaptcha);
const showCaptcha = computed(() => askCaptcha.value && (captchaWanted.value || plainText.value.length > 0));

function captchaReady(): boolean {
    if (!askCaptcha.value) return true;
    captchaWanted.value = true;
    if (captchaProblem.value || !captchaToken.value) {
        emit('notice', UtilPostMessages.guestCaptcha(t, captchaProblem.value ?? 'PENDING'));
        return false;
    }
    return true;
}

function submit(): void {
    if (props.sending || !sendable.value) return;
    if (over.value) {
        emit('notice', t('stock.chatTooLong', { max: UtilStock.CHAT_MAX }));
        return;
    }
    if (!captchaReady()) return;
    emit('send', askCaptcha.value ? captchaToken.value : '');
}

function resend(id: string): void {
    if (props.sending || !captchaReady()) return;
    emit('resend', id, askCaptcha.value ? captchaToken.value : '');
}

// ── 이미지 보기 ──
const viewing = ref<StockChatImage | null>(null);

// ── 타임라인: 맨 아래 따라가기 · 새 메시지 수 · 이전 메시지 ──
const logEl = ref<HTMLElement | null>(null);
let atBottom = true;
/** 과거를 보는 중 새로 온 메시지 수 */
const newCount = ref(0);
/** 이전 메시지를 부르기 전의 높이·위치 — 불러온 뒤 보던 자리를 지킨다 */
let olderAnchor: { height: number; top: number } | null = null;

function toBottom(): void {
    const el = logEl.value;
    if (el) el.scrollTop = el.scrollHeight;
}
function jumpToBottom(): void {
    toBottom();
    atBottom = true;
    newCount.value = 0;
}
function onScroll(): void {
    const el = logEl.value;
    if (!el) return;
    atBottom = el.scrollHeight - el.scrollTop - el.clientHeight < 48;
    if (atBottom) newCount.value = 0;
    if (el.scrollTop < 40 && el.scrollHeight > el.clientHeight) requestOlder();
}
function requestOlder(): void {
    const el = logEl.value;
    if (!el || !props.hasMore || props.loadingOlder || props.status !== 'ready' || olderAnchor) return;
    olderAnchor = { height: el.scrollHeight, top: el.scrollTop };
    emit('load-older');
    // 부르는 쪽이 받지 않았으면(이미 부르는 중 등) 표시를 걷는다
    void nextTick(() => {
        if (!props.loadingOlder) olderAnchor = null;
    });
}
watch(
    () => props.loadingOlder,
    async (now, was) => {
        if (!was || now || !olderAnchor) return;
        const anchor = olderAnchor;
        olderAnchor = null;
        await nextTick();
        const el = logEl.value;
        if (el) el.scrollTop = el.scrollHeight - anchor.height + anchor.top;
    },
);
/** 그림이 늦게 그려져 높이가 늘면 — 맨 아래를 보던 중이면 다시 맨 아래로 */
function onImageLoad(): void {
    if (atBottom) toBottom();
}
/**
 * 목록 내용·목록 칸의 높이가 바뀌면(로보티콘·작은 차트·글꼴이 늦게 그려짐, 가젯 높이가 자리 잡음) 맨 아래를 보던 중일 때 다시 맨 아래로.
 * 높이만 늘고 스크롤 위치는 그대로라 스크롤 이벤트가 없어, 들어오자마자 중간 글이 보이던 것을 막는다(사용자 2026-12-10).
 */
const contentEl = ref<HTMLElement | null>(null);
let sizeWatch: ResizeObserver | null = null;
watch([logEl, contentEl], ([log, content]) => {
    sizeWatch?.disconnect();
    sizeWatch = null;
    if (!log || !content || typeof ResizeObserver === 'undefined') return;
    sizeWatch = new ResizeObserver(() => {
        if (atBottom && !olderAnchor) toBottom();
    });
    sizeWatch.observe(log);
    sizeWatch.observe(content);
});
onBeforeUnmount(() => sizeWatch?.disconnect());
watch(
    () => [shown.value.at(-1)?.id, props.status] as const,
    async ([lastId, status], prev) => {
        if (status !== 'ready' || !lastId) return;
        const last = shown.value.at(-1);
        if (prev?.[1] !== 'ready' || atBottom || last?.mine) {
            await nextTick();
            jumpToBottom();
            return;
        }
        // 과거를 보는 중 — 강제로 내리지 않고 새로 붙은 수만 센다
        const before = prev?.[0];
        const at = before ? shown.value.findIndex((m) => m.id === before) : -1;
        newCount.value += at >= 0 ? shown.value.length - 1 - at : 1;
    },
);
watch(filter, async () => {
    await nextTick();
    jumpToBottom();
});
onMounted(() => toBottom());
</script>

<style scoped>
/* 「@닉네임」 을 눌러 옮겨 간 줄 — 대표색 바탕이 잠깐 떴다 사라진다 */
.chat-flash {
    animation: chat-flash 1.6s ease-out;
}
@keyframes chat-flash {
    0%,
    30% {
        background-color: color-mix(in srgb, var(--p-primary-color) 18%, transparent);
    }
    100% {
        background-color: transparent;
    }
}
@media (prefers-reduced-motion: reduce) {
    .chat-flash {
        animation: none;
        outline: 2px solid var(--p-primary-color);
        outline-offset: -2px;
    }
}
</style>
