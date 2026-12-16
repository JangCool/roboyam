<template>
    <!--
        실시간 채팅(stock-page-contract, 시안 오른쪽 아래 · 모바일은 LIVE CHAT 가젯에서 여는 전체 화면) — 방은 이것 하나.
        사용자 시안 확정 2026-12-12(화면만 — 반응 이모지 · 답글 스레드는 서버 작업이라 넣지 않았다) · 메시지 모양은 2026-12-15 말풍선으로 확정. 데스크톱 카드와 모바일 전체 화면이 같은 모양.
        `closeTo` 를 주면(모바일 전체 화면) 머리 왼쪽에 「‹ 불장연구소」, 오른쪽 끝에 ✕ — 둘 다 그 주소로 돌아간다(md 이상에는 없다).
        채널 머리: 「# 불장연구소」(# 는 옅게 · 모바일 전체 화면에서는 화면 읽기용으로만) · 연결 상태(초록 점 + 접속 수 / 「다시 연결 중」) · 설정 톱니 → 종목 거르기 칩(전체 + 채팅 종목) → 메시지 목록 → 입력 상자.
        메시지(사용자 2026-12-15 확정 — 말풍선 · 같은 분 묶음 · 등급 이름 뱃지): 옅은 회색 바탕 위 흰 말풍선(PC 는 흰 바탕 위 페이지 바탕색 `--page-bg` 말풍선 — 사용자 2026-12-16 「바탕이 아니라 말풍선 색을 페이지 바탕색처럼」). 남의 글은 왼쪽 아바타 칸(20px) 옆 이름 줄(굵은 이름 · 손님 IP · 등급 이름 뱃지) 아래로 들여 쓰고 글 길이만큼(v6 전폭은 버림),
        내 글은 오른쪽 호박색 말풍선(아바타 · 이름 줄 없음). 말풍선 안 = 종목 칩 + 내용(굵게 · 팔레트 글자색 · 로보티콘) · 인용 카드(왼쪽 세로선) · 이미지, 마지막 줄 끝 오른쪽 아래에 작은 시:분.
        같은 사람 + 같은 분(시:분)의 메시지는 한 말풍선(날짜 구분선 · 새 메시지 선을 넘거나 분이 바뀌면 새 말풍선 + 이름 줄). 메시지마다 줄(DOM)은 따로라 위 · 가운데 · 아래 조각을 이어 붙여 한 말풍선처럼 보인다.
        인용 카드 · 사진만 있는 메시지는 카드 자체가 말풍선(말풍선을 끊는다), 나를 부른 글은 따로 떼어 호박색 테두리. 말풍선 끝이 아닌 줄의 시:분은 올렸을 때 뜨는 도구 막대 왼쪽 끝에 옅게.
        날짜가 바뀌는 곳에 「오늘」·「어제」·「12월 11일 (목)」 구분선. 들어올 때 읽은 「마지막으로 본 메시지」(`seenId`) 뒤 첫 남의 메시지 위에 빨간 「새 메시지」 선 — 내가 보내면 없앤다.
        메시지 동작: PC 는 올리면 위에 떠 있는 막대(남의 글은 오른쪽 · 내 글은 왼쪽 — 답글 @부르기 · ⋯ 메뉴), 모바일(터치)은 길게 누르면 ⋯ 메뉴. 메뉴 = 답글 · 북마크 · 복사 · 차단
        (+ 남의 메시지에 운영진 · 주식 게시판 스텝이면 「강퇴」(10분 · 1시간 · 24시간), 운영진이면 「영구 차단」 — 확인 뒤 서버, 결과는 토스트. 문맥 `useStockChatModeration`)
        (+ 「삭제」(빨간 글자) — 운영진은 누구 것이든, 아니면 내 메시지를 보낸 지 1시간 안. 확인 뒤 서버, 성공하면 그 줄을 바로 가린다 · 오류는 토스트).
        내 쓰기가 강퇴 · 차단으로 막혀 있으면 입력 상자 자리에 「채팅이 제한되었어요 · 15:40까지」(영구면 「채팅이 영구 제한되었어요」) 한 줄 — 읽기 · 메시지 메뉴는 그대로.
        내용은 받은 HTML 을 같은 허용 목록으로 한 번 더 정리해(`UtilStockChat.runs`) Vue 로 그린다(v-html 없음). 가린 줄은 쓴 사람이 지웠으면(`hiddenBy` AUTHOR) 「삭제된 메시지」, 그 밖은 「운영자가 가린 메시지」. 보내는 중 · 실패(다시 보내기) 표시.
        타임라인: 위로 끝까지 올리면 이전 메시지를 더 불러오고 보던 위치를 지킨다. 맨 아래를 보고 있을 때만 새 메시지를 따라 내려가고, 과거를 보는 중이면 아래에 「새 메시지 N개」 단추. 메시지 목록은 `role="log"`.
        입력 상자(둥근 네모 하나): [붙인 이미지 · 인용 · 고른 종목 · 비회원 자동입력 방지는 상자 위] → 위 칸 한 줄 서식 입력(「# 불장연구소에 메시지 보내기」) → 아래 도구 줄(B · 글자색 · 이모지/로보티콘 · 「/」 종목 · 「@」 부르기 · 사진(회원)) + 오른쪽 보내기 → 비회원만 로그인 권유 한 줄.
        비회원 쓰기가 꺼져 있으면(채팅 설정) 입력 대신 로그인 안내. 안내(`notice` — 너무 빠름 · 링크 등)는 입력 영역 위에 잠깐 떠서 보인다.
        높이는 부르는 쪽이 준다(PC 약 560px · 모바일 화면 높이) — 메시지 목록이 남는 높이를 채우고 안에서 스크롤한다.
        이미지 보기 창은 `body` 로 옮겨 그려(`StockChatImageViewer`) 닫아도 이 카드의 스크롤 위치 · 입력 중인 내용이 그대로다.
        채팅 스티커(stock-chat-sticker-contract — 부품은 `components/stock/sticker/`, 상태는 문맥 `useStockChatStickers`): 머리 아래 위 띠(`StockChatStickerStrip` — 칩을 누르면 그 메시지로 옮겨 가 빛난다 · 🏆 순위 창),
        스티커 메시지는 목록에 큰 카드 한 장(`StockChatStickerCard` — 같은 분 말풍선 묶음과 따로), 도구 줄 🎁(회원 · 상품이 있을 때) → 입력 상자 위 고르기 창(`StockChatStickerPicker`),
        실시간으로 막 온 스티커는 목록 칸 위 팡(`StockChatStickerBurst` — 차례로, 채팅 설정 「스티커 효과」로 끈다).
    -->
    <section class="gadget-card flex min-h-0 flex-col p-0!" :aria-labelledby="headingId" data-testid="stock-chat" @keydown="onKey" @pointerdown.capture="unlockAudio">
        <div class="flex h-11 shrink-0 items-center gap-1.5 border-b border-hairline px-[var(--gadget-card-pad-x)] md:h-12" :class="closeTo ? 'max-md:box-content max-md:h-14 max-md:pt-[env(safe-area-inset-top)]' : ''">
            <!-- 모바일 전체 화면 — 돌아가기(글자 단추: ‹ + 「불장연구소」, 테두리 · 바탕 없음 · 누르는 칸 40px 유지 · 눌림은 잠깐 옅은 바탕, 사용자 2026-12-12) -->
            <NuxtLink
                v-if="closeTo"
                :to="closeTo"
                replace
                class="-ml-2 mr-1 inline-flex h-10 shrink-0 items-center gap-1 rounded-lg px-2 text-sm font-bold text-color active:bg-surface-100 focus-visible:outline-2 focus-visible:outline-primary md:hidden dark:active:bg-surface-800"
                :aria-label="t('stock.chatBackLabel')"
                data-testid="stock-chat-back"
            >
                <i class="pi pi-chevron-left text-xs" aria-hidden="true" />{{ t('stock.chatBack') }}
            </NuxtLink>
            <!-- 채널 이름(Slack 느낌 — 「#」 는 옅게). 모바일 전체 화면(뒤로 단추가 이름을 보인다)에서는 눈에서만 뺀다 — 화면 읽기용 제목은 남는다(사용자 2026-12-12) -->
            <h2 :id="headingId" class="m-0 flex min-w-0 items-baseline gap-1 text-base font-bold" :class="closeTo ? 'max-md:sr-only' : ''">
                <span class="font-semibold text-muted-color" aria-hidden="true">#</span>
                <span class="truncate">{{ t('stock.chatChannel') }}</span>
                <span class="sr-only">· {{ t('stock.chatTitle') }}</span>
            </h2>
            <span class="flex-1" />
            <!-- 접속 수 「● n명」 — 누르면 지금 참여 중 목록(PC 떠 있는 목록 · 모바일 아래 시트, 사용자 2026-12-16). 이름을 누르면 답글처럼 입력 칸에 `@닉네임` -->
            <StockChatOnlineList v-if="status === 'ready' && connection === 'connected'" :online="online" :can-mention="canWrite" @mention="mentionFromList" />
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

        <!-- 위 띠(지금 머무는 스티커 — 없으면 그리지 않는다) -->
        <StockChatStickerStrip v-if="status === 'ready'" :chips="stripChips" :pin-sec="stickerPinSec" @jump="onChipJump" @rank="openRank" />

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
            <div v-for="n in 6" :key="n" class="py-2" aria-hidden="true">
                <div class="flex items-center gap-1.5">
                    <div class="size-5 shrink-0 animate-pulse rounded-full bg-surface-100 dark:bg-surface-800" />
                    <div class="h-3 w-1/3 animate-pulse rounded bg-surface-100 dark:bg-surface-800" />
                </div>
                <div class="mt-2 h-3.5 animate-pulse rounded bg-surface-100 dark:bg-surface-800" :class="n % 2 ? 'w-10/12' : 'w-2/3'" />
            </div>
        </div>
        <div v-else-if="status === 'error'" class="grid min-h-0 flex-1 place-items-center px-[var(--gadget-card-pad-x)]">
            <ErrorState :title="t('stock.chatLoadFailed')" :description="errorMessage" retry @retry="emit('retry')" />
        </div>
        <div v-else class="relative flex min-h-0 flex-1 flex-col">
            <div
                ref="logEl"
                class="flex min-h-0 flex-1 flex-col overflow-y-auto overflow-x-hidden bg-[#f4f5f7] px-[var(--gadget-card-pad-x)] [overflow-anchor:none] md:bg-surface-0 dark:bg-surface-950 md:dark:bg-surface-900"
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
                <!-- 말풍선 하나 = 묶음 하나(`blocks`). 줄(메시지)은 그 안에 하나씩 — 줄은 묶음의 칸을 나눠 쓰는 subgrid 라 같은 말풍선 조각들이 같은 폭(가장 긴 글)으로 이어진다 -->
                <template v-for="block in blocks" :key="block.key">
                    <!-- 날짜 구분선(오늘 · 어제 · 12월 11일 (목)) — 가운데 알약 + 양옆 가는 선 -->
                    <div v-if="block.rows[0]!.day" class="flex items-center gap-2 pb-1 pt-2.5" role="separator" :aria-label="block.rows[0]!.day" data-testid="stock-chat-day">
                        <span class="h-px flex-1 bg-hairline" aria-hidden="true" />
                        <span class="shrink-0 rounded-full border border-hairline bg-card px-2.5 py-0.5 text-[0.6875rem] font-semibold text-muted-color" aria-hidden="true">{{ block.rows[0]!.day }}</span>
                        <span class="h-px flex-1 bg-hairline" aria-hidden="true" />
                    </div>
                    <!-- 「새 메시지」 선 — 들어올 때 마지막으로 본 메시지 뒤 첫 남의 메시지 위 -->
                    <div v-if="block.rows[0]!.fresh" class="flex items-center gap-2 py-1" role="separator" :aria-label="t('stock.chatNewLine')" data-testid="stock-chat-new-line">
                        <span class="h-px flex-1 bg-red-500" aria-hidden="true" />
                        <span class="shrink-0 text-[0.6875rem] font-bold text-red-600 dark:text-red-400" aria-hidden="true">{{ t('stock.chatNewLine') }}</span>
                    </div>
                    <div class="grid" :class="block.rows[0]!.first ? 'pb-px pt-[5px]' : 'py-px'" :style="{ gridTemplateColumns: blockColumns(block) }">
                        <div
                            v-for="row in block.rows"
                            :key="row.m.id"
                            class="group/msg relative col-span-full grid grid-cols-subgrid pointer-coarse:select-none pointer-coarse:[-webkit-touch-callout:none]"
                            :class="[actionFor === row.m.id ? 'rounded-md bg-black/[0.03] dark:bg-white/[0.04]' : '', flashId === row.m.id ? 'chat-flash' : '']"
                            :data-msg-id="row.m.id"
                            data-testid="stock-chat-message"
                            @pointerdown="pressStart($event, row.m)"
                            @pointermove="pressMove"
                            @pointerup="pressEnd"
                            @pointercancel="pressEnd"
                            @contextmenu="onContextMenu"
                            @click.capture="onRowClick"
                        >
                            <!-- 이름 줄(남의 글 · 묶음 첫 줄) — 20px 아바타(왼쪽 칸) · 굵은 이름 · 손님 IP · 등급 이름 뱃지(시:분은 말풍선 끝에). 말풍선은 이름 아래 들여 쓰고 글 길이만큼(사용자 2026-12-15 — v6 전폭은 버림). 이름 줄은 말풍선 폭을 넓히지 않게 오른쪽 빈칸까지 걸친다 -->
                            <template v-if="row.named">
                                <!-- 아바타 — 손님 · 가린 줄은 회색 동그라미 -->
                                <img
                                    v-if="avatarOf(row.m)"
                                    :src="avatarOf(row.m)!"
                                    alt=""
                                    class="col-start-1 size-5 self-center rounded-full bg-surface-0 object-cover dark:bg-surface-800"
                                    loading="lazy"
                                    decoding="async"
                                    data-testid="stock-chat-avatar"
                                />
                                <span v-else class="col-start-1 size-5 self-center rounded-full bg-surface-300 dark:bg-surface-600" aria-hidden="true" data-testid="stock-chat-avatar" />
                                <div class="col-[2/-1] mb-px flex min-w-0 items-center gap-1.5">
                                    <span class="min-w-0 truncate text-[calc(0.75rem*var(--chat-fs,1))] font-bold" :class="row.m.guestCode ? 'text-color' : UtilStock.nickClass(row.m.nickname)">{{ nameOf(row.m) }}</span>
                                    <!-- 손님 IP 앞자리(사용자 2026-12-12 「손님은 아이피도 보여줘 이름 옆에」) — 게시판 비회원 글과 같은 모양 -->
                                    <span v-if="row.m.guestCode && row.m.guestIp" class="shrink-0 whitespace-nowrap text-[0.6875rem] tabular-nums text-muted-color" :aria-label="t('stock.chatGuestIp', { ip: row.m.guestIp })" data-testid="stock-chat-guest-ip">({{ row.m.guestIp }})</span>
                                    <!-- 등급 이름 뱃지(사용자 2026-12-15 — 도트 대신 이름 글자, 등급 색의 옅은 바탕) -->
                                    <span v-if="row.grade" class="inline-flex h-[15px] shrink-0 items-center rounded-[3px] px-1 text-[10px] font-bold leading-none" :class="gradeTone(row.grade)" data-testid="stock-chat-grade">{{ row.grade.label }}</span>
                                    <span v-if="row.mention" class="sr-only">({{ t('stock.chatMentionedMe') }})</span>
                                </div>
                            </template>
                            <!-- 이름 줄이 없는 줄(내 글 · 묶인 줄) — 화면 읽기용 이름만 -->
                            <span v-else class="sr-only">{{ nameOf(row.m) }}{{ row.m.mine ? ` (${t('stock.chatMine')})` : row.mention ? ` (${t('stock.chatMentionedMe')})` : '' }}:</span>
                            <!--
                                말풍선 조각 — 같은 말풍선의 줄들은 간격 없이 이어 붙는다(위 조각은 위 모서리만 · 가운데는 모서리 없음 · 마지막은 아래 모서리만 둥글게).
                                인용 카드 · 사진만 있는 줄(`bare`)은 바탕 없이 카드 자체가 말풍선.
                            -->
                            <div
                                class="col-start-2 min-w-0 text-[calc(0.8125rem*var(--chat-fs,1))] leading-[1.45] [overflow-wrap:anywhere]"
                                :class="row.bare ? 'flow-root' : pieceClass(row)"
                                :style="row.bare ? undefined : { borderRadius: pieceRadius(row) }"
                                data-testid="stock-chat-bubble"
                            >
                                <p v-if="row.m.hidden" class="m-0 inline italic text-muted-color" data-testid="stock-chat-hidden">{{ UtilStockMessages.chatHidden(t, row.m) }}</p>
                                <!-- 스티커 메시지 — 큰 카드 한 장(머리 띠 · 스티커 44px · 한 마디 · 시:분). 가리면 위의 보통 가린 줄 -->
                                <StockChatStickerCard
                                    v-else-if="row.sticker && row.m.sticker"
                                    :name="nameOf(row.m)"
                                    :avatar="avatarOf(row.m)"
                                    :sticker="row.m.sticker"
                                    :note="clean(UtilStockChatSticker.note(row.m.sticker))"
                                    :created-at="row.m.createdAt"
                                    @replay="stickerReplay({ id: row.m.id, nickname: nameOf(row.m), sticker: row.m.sticker })"
                                />
                                <template v-else>
                                    <p v-if="row.m.html || row.m.stock" class="m-0 inline" :class="row.m.state === 'sending' ? 'opacity-60' : ''">
                                        <!-- 종목 칩 — 시세 항목은 누르면 그 차트(사용자 2026-12-08 · 채팅 설정에서 끄면 글자만), 국내 상장사(시세 없음)는 이름과 「—」만 -->
                                        <button
                                            v-if="row.m.stock?.quoted && prefs.stockLink"
                                            type="button"
                                            :class="[STOCK_CHIP, row.m.mine ? STOCK_CHIP_MINE : STOCK_CHIP_OTHER, UtilStock.toneClass(row.m.stock.changePct)]"
                                            class="cursor-pointer hover:underline focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                                            :title="t('stock.chatStockOpen', { name: localizedName(row.m.stock.name, row.m.stock.nameEn) })"
                                            data-testid="stock-chat-stock"
                                            @click="emit('open-stock', row.m.stock.key)"
                                        >
                                            {{ UtilStockMessages.chatStock(t, row.m.stock, localizedName(row.m.stock.name, row.m.stock.nameEn)) }}
                                        </button>
                                        <span
                                            v-else-if="row.m.stock"
                                            :class="[STOCK_CHIP, row.m.mine ? STOCK_CHIP_MINE : STOCK_CHIP_OTHER, row.m.stock.quoted ? UtilStock.toneClass(row.m.stock.changePct) : 'text-muted-color']"
                                            data-testid="stock-chat-stock"
                                        >
                                            {{ UtilStockMessages.chatStock(t, row.m.stock, localizedName(row.m.stock.name, row.m.stock.nameEn)) }}
                                        </span>
                                        <template v-for="(run, i) in runsOf(row.m.html)" :key="i">
                                            <component :is="run.bold ? 'strong' : 'span'" :style="run.color ? { color: run.color } : undefined">
                                                <!-- 「@닉네임」 부르기 — 굵은 대표색, 누르면 그 회원의 글로 옮겨 가 잠깐 빛난다(사용자 2026-12-09) -->
                                                <template v-for="(part, j) in mentionParts(clean(run.text))" :key="j">
                                                    <button
                                                        v-if="part.nick"
                                                        type="button"
                                                        class="cursor-pointer rounded text-[calc(0.6875rem*var(--chat-fs,1))] font-bold text-primary hover:underline focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                                                        :title="t('stock.chatMentionJump', { name: part.nick })"
                                                        data-testid="stock-chat-mention"
                                                        @click="jumpToNick(part.nick, row.m)"
                                                    >
                                                        {{ part.text }}
                                                    </button>
                                                    <EmoticonText v-else :text="part.text" />
                                                </template>
                                            </component>
                                        </template>
                                    </p>
                                    <!--
                                        인용 카드(「채팅에 인용」) — 왼쪽 세로선 상자. 글은 그 글로, 공시(DART)·지수(연합뉴스 기사, 아이로빗기자가 올림)는 외부 원문(새 창).
                                        카드만 있는 줄은 카드가 말풍선(늘 같은 폭)
                                    -->
                                    <component
                                        :is="quoteExternal(row.m.quote) ? 'a' : NuxtLinkComp"
                                        v-if="row.m.quote"
                                        v-bind="quoteExternal(row.m.quote) ? { href: row.m.quote.url, target: '_blank', rel: 'noopener noreferrer' } : { to: row.m.quote.url }"
                                        :class="[UtilStock.quoteTone(row.m.quote.tone).bar, quoteClass(row)]"
                                        class="flex max-w-full items-center gap-2 border-l-[3px] py-1.5 pl-2.5 pr-2 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                                        data-testid="stock-chat-quote-card"
                                    >
                                        <span class="min-w-0 flex-1">
                                            <span class="block truncate text-[0.6875rem] font-semibold" :class="UtilStock.quoteTone(row.m.quote.tone).text"
                                                >{{ quoteSource(row.m.quote)
                                                }}<span v-if="quoteIndexKind(row.m.quote)" class="ml-1.5 text-[0.625rem] font-normal text-muted-color" data-testid="stock-chat-quote-index-kind">{{ quoteIndexKind(row.m.quote) }}</span></span
                                            >
                                            <span class="line-clamp-2 block text-[0.8125rem] font-semibold leading-snug text-color">{{ clean(row.m.quote.title) }}</span>
                                            <StockChatQuoteChart v-if="row.m.quote.chart" :chart="row.m.quote.chart" />
                                        </span>
                                        <i class="pi shrink-0 text-xs text-muted-color" :class="quoteExternal(row.m.quote) ? 'pi-external-link' : 'pi-angle-right'" aria-hidden="true" />
                                        <span v-if="quoteExternal(row.m.quote)" class="sr-only">({{ t('stock.chatNewWindow') }})</span>
                                    </component>
                                    <button
                                        v-if="row.m.image"
                                        type="button"
                                        class="block max-w-full cursor-zoom-in overflow-hidden rounded-md border border-hairline focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                                        :class="[!row.bare || row.m.quote ? 'mt-1' : '', row.bare && row.m.mine ? 'ml-auto' : '', row.bare && !row.m.quote ? mentionRing(row) : '']"
                                        :aria-label="t('stock.chatImageOpen')"
                                        data-testid="stock-chat-image"
                                        @click="viewing = row.m.image"
                                    >
                                        <img :src="row.m.image.url" :width="row.m.image.width || undefined" :height="row.m.image.height || undefined" alt="" loading="lazy" decoding="async" class="block h-auto max-h-60 w-auto max-w-[min(15rem,100%)] object-contain" @load="onImageLoad" />
                                    </button>
                                </template>
                                <!-- 시:분 — 말풍선마다 한 번, 마지막 줄 끝 오른쪽 아래(카드만 있는 줄은 카드 아래 오른쪽) -->
                                <time
                                    v-if="row.bottom && !row.sticker"
                                    :datetime="row.m.createdAt"
                                    :title="time.full(row.m.createdAt)"
                                    class="whitespace-nowrap text-[10px] leading-none tabular-nums"
                                    :class="[row.bare ? 'mx-0.5 mt-0.5 block text-right' : 'float-right ml-1.5 mt-[calc((0.8125rem*var(--chat-fs,1)*1.45_-_10px)/2)]', row.m.mine ? 'text-[#b0906a] dark:text-amber-200/60' : 'text-[#94a3b8] dark:text-surface-400']"
                                    data-testid="stock-chat-time"
                                    >{{ time.clock(row.m.createdAt) }}</time
                                >
                            </div>
                            <!-- 보내는 중 · 실패 — 말풍선 아래, 말풍선과 같은 쪽 -->
                            <p v-if="row.m.state === 'sending'" class="m-0 mt-0.5 px-0.5 text-[0.6875rem] text-muted-color" :class="statusPlace(row)">{{ t('stock.chatSending') }}</p>
                            <p
                                v-else-if="row.m.state === 'failed'"
                                class="m-0 mt-0.5 flex items-center gap-1 px-0.5 text-[0.6875rem] font-semibold text-red-600 dark:text-red-400"
                                :class="statusPlace(row)"
                                data-testid="stock-chat-failed"
                            >
                                <i class="pi pi-exclamation-circle text-[0.6875rem]" aria-hidden="true" />
                                <span>{{ t('stock.chatFailed') }}</span>
                                <span aria-hidden="true">·</span>
                                <button type="button" class="cursor-pointer underline underline-offset-2 hover:no-underline focus-visible:outline-2 focus-visible:outline-primary disabled:cursor-default disabled:opacity-50" :disabled="sending" @click="resend(row.m.id)">
                                    {{ t('stock.chatResend') }}
                                </button>
                            </p>
                            <!--
                                메시지 도구 막대(위에 떠 있다 — 남의 글은 오른쪽, 내 글은 말풍선을 가리지 않게 왼쪽) — PC 는 줄에 올리거나 키보드 초점이 오면 보인다. 터치는 길게 눌러 ⋯ 메뉴를 열면 같이 보인다.
                                지금 있는 동작만: 답글(@부르기 — 남의 회원 글 · 쓸 수 있을 때) · ⋯ 메뉴(답글 · 북마크 · 복사 · 차단 · 삭제)
                            -->
                            <div
                                v-if="!row.m.hidden && !row.m.state"
                                class="absolute z-10 flex items-center gap-0.5 rounded-lg border border-hairline bg-card p-0.5 shadow-sm transition-opacity focus-within:pointer-events-auto focus-within:opacity-100 group-hover/msg:pointer-events-auto group-hover/msg:opacity-100"
                                :class="[row.m.mine ? 'left-2' : 'right-2', row.index === 0 ? 'top-0.5' : '-top-3.5', actionFor === row.m.id ? 'pointer-events-auto opacity-100' : 'pointer-events-none opacity-0']"
                                role="group"
                                :aria-label="t('stock.chatMessageTools')"
                                data-testid="stock-chat-tools"
                            >
                                <!-- 말풍선 끝이 아닌 줄의 시:분 — 도구 막대 왼쪽 끝에 옅게(올렸을 때만 · 막대와 겹치지 않는다) -->
                                <time
                                    v-if="!row.bottom"
                                    :datetime="row.m.createdAt"
                                    :title="time.full(row.m.createdAt)"
                                    class="whitespace-nowrap px-1.5 text-[0.625rem] tabular-nums text-muted-color"
                                    data-testid="stock-chat-grouped-time"
                                    >{{ time.clock(row.m.createdAt) }}</time
                                >
                                <button
                                    v-if="canReply(row.m)"
                                    type="button"
                                    :class="[TOOL_BUTTON, TOOL_IDLE]"
                                    :aria-label="t('stock.chatReply')"
                                    :title="t('stock.chatReply')"
                                    data-testid="stock-chat-reply"
                                    @pointerdown.stop
                                    @click.stop="reply(row.m)"
                                >
                                    <i class="pi pi-reply text-xs" aria-hidden="true" />
                                </button>
                                <button
                                    type="button"
                                    :class="[TOOL_BUTTON, actionFor === row.m.id ? 'bg-surface-100 text-color dark:bg-surface-800' : TOOL_IDLE]"
                                    aria-haspopup="menu"
                                    :aria-expanded="actionFor === row.m.id"
                                    :aria-label="t('stock.chatActions')"
                                    :title="t('stock.chatActions')"
                                    data-testid="stock-chat-actions"
                                    @pointerdown.stop
                                    @click.stop="actionFor = actionFor === row.m.id ? null : row.m.id"
                                >
                                    <i class="pi pi-ellipsis-h text-xs" aria-hidden="true" />
                                </button>
                            </div>
                            <div
                                v-if="actionFor === row.m.id"
                                class="absolute z-20 min-w-36 overflow-hidden rounded-lg border border-hairline bg-surface-0 py-1 shadow-lg dark:bg-surface-900"
                                :class="[row.m.mine ? 'left-2' : 'right-2', row.index === 0 ? 'top-9' : 'top-5']"
                                role="menu"
                                :aria-label="t('stock.chatActions')"
                                data-testid="stock-chat-action-menu"
                                @pointerdown.stop
                                @click.stop
                                @keydown.esc.stop="actionFor = null"
                            >
                                <button v-if="canReply(row.m)" type="button" role="menuitem" :class="MENU_ITEM" @click="reply(row.m)"><i class="pi pi-reply text-xs" aria-hidden="true" />{{ t('stock.chatReply') }}</button>
                                <button type="button" role="menuitem" :class="MENU_ITEM" data-testid="stock-chat-bookmark-toggle" @click="bookmark(row.m)">
                                    <i class="pi text-xs" :class="isBookmarked(row.m.id) ? 'pi-bookmark-fill text-primary' : 'pi-bookmark'" aria-hidden="true" />{{ isBookmarked(row.m.id) ? t('stock.chatBookmarkOff') : t('stock.chatBookmark') }}
                                </button>
                                <button v-if="plainOf(row.m)" type="button" role="menuitem" :class="MENU_ITEM" @click="copy(row.m)"><i class="pi pi-copy text-xs" aria-hidden="true" />{{ t('stock.chatCopy') }}</button>
                                <button v-if="!row.m.mine" type="button" role="menuitem" :class="[MENU_ITEM, 'text-red-600 dark:text-red-400']" data-testid="stock-chat-block" @click="blockOf(row.m)"><i class="pi pi-ban text-xs" aria-hidden="true" />{{ t('stock.chatBlock') }}</button>
                                <!-- 삭제(stock-page-contract 「채팅 메시지 삭제」) — 운영진은 누구 것이든 · 아니면 내 메시지를 보낸 지 1시간 안 -->
                                <button v-if="canDelete(row.m)" type="button" role="menuitem" :class="[MENU_ITEM, 'text-red-600 dark:text-red-400']" data-testid="stock-chat-delete" @click="deleteOf(row.m)"><i class="pi pi-trash text-xs" aria-hidden="true" />{{ t('stock.chatDelete') }}</button>
                                <!-- 강퇴 · 영구 차단(운영진 · 주식 게시판 스텝) — 남의 메시지에만. 강퇴는 눌러 기간을 펼친다 -->
                                <template v-if="canModerate(row.m)">
                                    <div class="my-1 h-px bg-hairline" role="separator" />
                                    <template v-if="canKick">
                                        <button type="button" role="menuitem" :aria-expanded="kickOpen" :class="MENU_ITEM" data-testid="stock-chat-kick" @click="kickOpen = !kickOpen">
                                            <i class="pi pi-sign-out text-xs" aria-hidden="true" />{{ t('stock.chatKick') }}
                                            <i class="pi ml-auto text-[0.625rem] text-muted-color" :class="kickOpen ? 'pi-chevron-up' : 'pi-chevron-down'" aria-hidden="true" />
                                        </button>
                                        <template v-if="kickOpen">
                                            <button
                                                v-for="k in KICK_CHOICES"
                                                :key="k.minutes"
                                                type="button"
                                                role="menuitem"
                                                :class="[MENU_ITEM, 'pl-8!']"
                                                :data-testid="`stock-chat-kick-${k.minutes}`"
                                                @click="restrictOf(row.m, 'KICK', k.minutes)"
                                            >
                                                {{ t(k.label) }}
                                            </button>
                                        </template>
                                    </template>
                                    <button v-if="canBan" type="button" role="menuitem" :class="[MENU_ITEM, 'text-red-600 dark:text-red-400']" data-testid="stock-chat-ban" @click="restrictOf(row.m, 'BAN', null)">
                                        <i class="pi pi-lock text-xs" aria-hidden="true" />{{ t('stock.chatBan') }}
                                    </button>
                                </template>
                            </div>
                        </div>
                    </div>
                </template>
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
            <!-- 새 속보 알림(최대 3개 · 30초 · 누르면 인용 — 사용자 2026-12-14) — 메시지 위에 뜬다(설정 판보다 아래) -->
            <StockChatBreakingToasts :posts="breaking" :world="breakingWorld" :now="now" @quote="emit('quote', $event)" />
            <!-- 스티커 팡 — 실시간으로 막 온 것만, 하나씩 차례로(목록 칸 안에만 덮는다) -->
            <StockChatStickerBurst v-if="burst" :key="burst.id" :item="burst" @done="nextBurst" />
            <StockChatSettings v-if="settingsOpen" v-model:tab="settingsTab" :now="now" @close="closeSettings" />
            <StockChatStickerRank v-if="rankOpen" @close="rankOpen = false" />
        </div>

        <div class="relative shrink-0 px-3 pb-3 pt-1.5">
            <!-- 강퇴 · 차단으로 쓰기가 막혔다 — 입력 상자 자리에 안내 한 줄(읽기 · 메시지 메뉴는 그대로). 강퇴는 끝 시각이 지나면 저절로 입력 상자가 돌아온다 -->
            <div v-if="restricted" class="flex min-h-11 items-center gap-2 rounded-xl border border-hairline bg-surface-50 px-3 py-2 dark:bg-surface-800/60" role="status" data-testid="stock-chat-restricted">
                <i class="pi pi-lock shrink-0 text-xs text-muted-color" aria-hidden="true" />
                <span class="min-w-0 flex-1 text-[0.8125rem] font-semibold text-muted-color">{{ restrictedText }}</span>
            </div>
            <template v-else-if="canWrite">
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
                <!--
                    입력 상자(사용자 시안 확정 2026-12-12 Slack 느낌) — 둥근 네모 하나: 위 칸 한 줄 서식 입력, 아래 칸 도구 줄 + 오른쪽 보내기. PC · 모바일 같은 모양.
                    도구 줄(지금 있는 것만): B 굵게 · A 글자색(팔레트) · 이모지·로보티콘 | 「/」 종목·넣기 · 「@」 부르기 · 사진(회원 — 파일 고르기, 붙여 넣기와 같은 길).
                -->
                <form
                    class="relative rounded-xl border bg-surface-0 focus-within:border-surface-400 dark:bg-surface-900 dark:focus-within:border-surface-500"
                    :class="over ? 'border-red-500! focus-within:border-red-500!' : 'border-hairline-strong'"
                    data-testid="stock-chat-form"
                    @submit.prevent="submit"
                >
                    <div class="flex min-w-0 px-1 pt-0.5">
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
                    <div class="flex items-center gap-0.5 px-1.5 pb-1.5">
                        <div class="flex min-w-0 flex-1 items-center gap-0.5" role="toolbar" :aria-label="t('stock.chatTools')" :aria-controls="inputId">
                            <button
                                type="button"
                                :class="[COMPOSER_TOOL, 'text-sm font-black', bold ? 'bg-surface-200 text-color dark:bg-surface-700' : COMPOSER_IDLE]"
                                :aria-pressed="bold"
                                :aria-label="t('richEditor.bold')"
                                :title="t('richEditor.bold')"
                                data-testid="stock-chat-bold"
                                @mousedown.prevent
                                @click="inputRef?.toggleBold()"
                            >
                                B
                            </button>
                            <!-- 팔레트는 입력 상자(form) 기준으로 상자 위에 뜬다 — 이 감싸개는 바깥 누르기 판정용 -->
                            <div ref="colorWrap" class="shrink-0">
                                <button
                                    type="button"
                                    :class="[COMPOSER_TOOL, COMPOSER_IDLE]"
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
                                    class="absolute bottom-full left-0 z-20 mb-1.5 flex gap-1 rounded-lg border border-hairline bg-surface-0 p-1.5 shadow-md dark:bg-surface-900"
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
                            <!-- 이모지·로보티콘 고르기 — B · A 와 같은 크기·모양, 불장콘은 「이모지」 바로 옆 -->
                            <EmoticonPicker
                                ref="pickerRef"
                                icon
                                button-class="size-8! p-0! rounded-lg! text-muted-color! max-md:size-9!"
                                :disabled="sending"
                                :lead-pack="UtilEmoticon.STOCK_PACK_PATH"
                                @emoji="inputRef?.insertText($event)"
                                @emoticon="inputRef?.insertEmoticon($event)"
                            />
                            <span class="mx-1 h-4 w-px shrink-0 bg-hairline-strong" aria-hidden="true" />
                            <button
                                type="button"
                                :class="[COMPOSER_TOOL, COMPOSER_IDLE, 'text-[0.9375rem] font-bold']"
                                :aria-label="t('stock.chatToolStock')"
                                :title="t('stock.chatToolStock')"
                                data-testid="stock-chat-tool-slash"
                                @mousedown.prevent
                                @click="inputRef?.openTrigger('/')"
                            >
                                /
                            </button>
                            <button
                                type="button"
                                :class="[COMPOSER_TOOL, COMPOSER_IDLE]"
                                :aria-label="t('stock.chatToolMention')"
                                :title="t('stock.chatToolMention')"
                                data-testid="stock-chat-tool-mention"
                                @mousedown.prevent
                                @click="inputRef?.openTrigger('@')"
                            >
                                <i class="pi pi-at text-sm" aria-hidden="true" />
                            </button>
                            <button
                                v-if="member"
                                type="button"
                                :class="[COMPOSER_TOOL, COMPOSER_IDLE]"
                                :aria-label="t('stock.chatToolImage')"
                                :title="t('stock.chatToolImage')"
                                :disabled="sending || attachment?.state === 'uploading'"
                                data-testid="stock-chat-tool-image"
                                @mousedown.prevent
                                @click="fileRef?.click()"
                            >
                                <i class="pi pi-image text-sm" aria-hidden="true" />
                            </button>
                            <!-- 🎁 스티커(회원만 · 상품을 받았을 때) — 입력 상자 위 고르기 창 -->
                            <button
                                v-if="member && stickerReady"
                                type="button"
                                :class="[COMPOSER_TOOL, stickerOpen ? 'bg-amber-100 text-amber-700 dark:bg-amber-900/50 dark:text-amber-300' : 'text-amber-600 hover:bg-amber-50 dark:text-amber-400 dark:hover:bg-surface-800']"
                                aria-haspopup="dialog"
                                :aria-expanded="stickerOpen"
                                :aria-label="t('stock.chatSticker.open')"
                                :title="t('stock.chatSticker.open')"
                                data-sticker-toggle
                                data-testid="stock-chat-tool-sticker"
                                @mousedown.prevent
                                @click="toggleSticker"
                            >
                                <i class="pi pi-gift text-sm" aria-hidden="true" />
                            </button>
                        </div>
                        <button
                            type="submit"
                            class="grid size-8 shrink-0 cursor-pointer place-items-center rounded-lg focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:cursor-default max-md:size-9"
                            :class="sending || !sendable ? 'text-muted-color opacity-60' : 'bg-primary text-primary-contrast hover:bg-primary-emphasis'"
                            :aria-label="t('stock.chatSend')"
                            :title="t('stock.chatSend')"
                            :disabled="sending || !sendable"
                            data-testid="stock-chat-send"
                        >
                            <i class="pi pi-send text-sm" aria-hidden="true" />
                        </button>
                    </div>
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
                <!-- 스티커 고르기 창 — 입력 상자 위에 뜬다 -->
                <StockChatStickerPicker
                    v-if="stickerOpen && member && stickerReady"
                    class="absolute inset-x-3 bottom-full z-20 mb-1.5"
                    :items="stickerItems"
                    :all-free="stickerAllFree"
                    :interval-sec="stickerInterval"
                    :sending="stickerSending"
                    :error="stickerError"
                    @send="sendSticker"
                    @close="closeSticker"
                />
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
import type { StockChatImage, StockChatKickMinutes, StockChatQuote, StockChatRestrictionKind, StockChatStock, StockChatStockOption } from '~/composables/stock/api/useStockApi.types';
import type { PostRow } from '~/composables/board/api/usePostApi.types';
import type { StockChatAttachment, StockChatConnection, StockChatLine, StockChatSettingsTab } from '~/composables/stock/useStockChat.types';
import type { GuestCaptchaProblem } from '~/composables/board/useGuestCaptcha.types';
import type { StockChatMentionPart, StockChatRun } from '~/utils/util-stock-chat';
import type { TimeParts } from '#layers/display-time/utils/util-time';
import type { GradeSpriteKey } from '~/composables/grade/api/useGradeApi.types';
import type { GradeLook } from '~/composables/grade/useGrades';
import { ApiError } from '~/composables/common/useApiClient';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilPostMessages from '~/utils/util-post-messages';
import UtilEmoticon from '~/utils/util-emoticon';
import UtilAvatar from '~/utils/util-avatar';
import UtilStock from '~/utils/util-stock';
import UtilStockChat from '~/utils/util-stock-chat';
import UtilStockMessages from '~/utils/util-stock-messages';
import UtilRichFormats from '#layers/rich-editor/utils/util-rich-formats';
import UtilStockChatPrefs from '~/utils/util-stock-chat-prefs';
import UtilStockChatSticker from '~/utils/util-stock-chat-sticker';
import type { StockChatStickerQty } from '~/composables/stock/api/useStockChatStickerApi.types';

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
    /** 날짜 구분선 「오늘」·「어제」의 기준 시각(ms) — 부르는 쪽이 주기적으로 바꿔 글자를 새로 그린다 */
    now?: number;
    /** 로그인 주소(돌아오면 채팅) */
    loginTo: RouteLocationRaw;
    /** 실시간 연결 상태 */
    connection?: StockChatConnection;
    /** 더 이전 메시지가 있다 */
    hasMore?: boolean;
    loadingOlder?: boolean;
    /** 채팅에 들어올 때 읽은 「마지막으로 본 메시지 ID」 — 그 뒤 첫 남의 메시지 위에 「새 메시지」 선. 없으면(처음 방문) 선 없음 */
    seenId?: string | null;
    /** 내 닉네임(회원) — 「@」 후보에서 빼고, 나를 부른 줄을 표시한다 */
    myNickname?: string;
    /** 입력 줄 위에 붙은 이미지 */
    attachment?: StockChatAttachment | null;
    /** 입력 줄 위에 붙은 인용(「채팅에 인용」 — 글 · 공시) */
    quote?: StockChatQuote | null;
    /** 「속보」 태그 글(최신 순) — 받기 전 null. 새로 올라온 것을 채팅방 위에 알림으로 */
    breaking?: PostRow[] | null;
    /** 그중 외신 */
    breakingWorld?: PostRow[];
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
    seenId: null,
    attachment: null,
    quote: null,
    myNickname: '',
    breaking: null,
    breakingWorld: () => [],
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
    /** 속보 알림을 눌렀다 — 그 글을 채팅에 인용(`post:글ID`) */
    quote: [ref: string];
}>();

const { t } = useI18n();
const time = useDisplayTime();
const { localizedName } = useLocalizedName();
const { gradeOf } = useGrades();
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

// ── 목록 줄(사용자 2026-12-15 말풍선 확정): 날짜 구분선 · 「새 메시지」 선 · 같은 사람 + 같은 분 묶음 · 말풍선 조각 ──
interface ChatRow {
    m: StockChatLine;
    /** 보이는 줄 차례(0 부터) — 맨 위 줄은 도구 막대를 줄 안에 내린다 */
    index: number;
    /** 묶음 첫 줄 — 앞 줄과 사람 · 분(시:분)이 다르거나 구분선 바로 뒤. 말풍선 말꼬리 모서리 */
    first: boolean;
    /** 아바타 · 이름 줄을 붙인다(남의 글의 묶음 첫 줄) */
    named: boolean;
    /** 이름 줄의 등급(뱃지) — `named` 일 때만 */
    grade: GradeLook | null;
    /** 나를 부른 글 — 말풍선을 따로 떼어 호박색 테두리 */
    mention: boolean;
    /** 인용 카드 · 사진만 있는 줄 — 말풍선 바탕 없이 카드 자체가 말풍선(스티커 메시지도) */
    bare: boolean;
    /** 스티커 메시지(가리지 않은) — 큰 카드 한 장, 앞뒤 묶음을 끊고 이름 줄 없이 */
    sticker: boolean;
    /** 이 줄에서 말풍선이 시작한다(위 모서리 · 위 안 여백) */
    top: boolean;
    /** 이 줄에서 말풍선이 끝난다(아래 모서리 · 시:분 · 그림자) */
    bottom: boolean;
    /** 이 줄 위 날짜 구분선 글자(날짜가 바뀌는 곳만) */
    day: string | null;
    /** 이 줄 위에 「새 메시지」 선 */
    fresh: boolean;
}
/** 말풍선 하나 — 이어 붙는 줄들(같은 사람 · 같은 분, 카드 · 나를 부른 글 · 보내는 중이 끊는다) */
interface ChatBlock {
    key: StockChatLine['id'];
    rows: ChatRow[];
}
/** 「새 메시지」 선을 걷었다(내가 보냄) — 다시 들어오면(기준이 바뀌면) 되살린다 */
const lineOff = ref(false);
watch(
    () => props.seenId,
    () => {
        lineOff.value = false;
    },
);
/** 「새 메시지」 선이 붙는 줄 — 들어올 때 본 메시지 뒤 첫 남의 메시지(보내는 중 · 내 것 빼고) */
const freshId = computed(() => {
    const seen = props.seenId;
    if (!seen || lineOff.value) return null;
    return shown.value.find((m) => !m.state && !m.mine && UtilStockChat.idAfter(m.id, seen))?.id ?? null;
});
const weekdays = computed(() => t('stock.chatWeekdays').split(','));
function dayKey(p: TimeParts | null): string {
    return p ? `${p.y}-${p.mo}-${p.d}` : '';
}
/** 날짜 구분선 글자 — 오늘 · 어제 · 「12월 11일 (목)」(다른 해면 연 포함) */
function dayLabel(p: TimeParts, today: TimeParts | null, yesterday: TimeParts | null): string {
    const key = dayKey(p);
    if (key === dayKey(today)) return t('stock.chatDayToday');
    if (key === dayKey(yesterday)) return t('stock.chatDayYesterday');
    const w = weekdays.value[p.weekday] ?? '';
    return !today || p.y === today.y ? t('stock.chatDay', { m: p.mo, d: p.d, w }) : t('stock.chatDayYear', { y: p.y, m: p.mo, d: p.d, w });
}
const rows = computed<ChatRow[]>(() => {
    const tm = time.value;
    const today = tm.parts(new Date(props.now).toISOString());
    const yesterday = tm.parts(new Date(props.now - 86_400_000).toISOString());
    const out: ChatRow[] = [];
    let prev: ChatRow | null = null;
    let prevDay = '';
    let prevMinute = '';
    for (const m of shown.value) {
        const p = tm.parts(m.createdAt);
        const key = dayKey(p) || prevDay;
        const day = p && key !== prevDay ? dayLabel(p, today, yesterday) : null;
        const fresh = m.id === freshId.value;
        // 같은 분 = 표시 시간대의 연 · 월 · 일 · 시 · 분이 같다(시각을 못 읽으면 묶지 않는다)
        const minute = p ? `${key}-${p.h}-${p.mi}` : `?${m.id}`;
        // 스티커 메시지는 큰 카드 한 장 — 앞뒤 말풍선 묶음을 끊는다(다음 줄은 이름 줄부터 새로)
        const sticker = !m.hidden && !!m.sticker;
        const first = !prev || !!day || fresh || sticker || prev.sticker || UtilStockChat.authorKey(prev.m) !== UtilStockChat.authorKey(m) || minute !== prevMinute;
        const mention = mentionsMe(m);
        const bare = sticker || (!m.hidden && !m.html && !m.stock && (!!m.quote || !!m.image));
        // 앞 줄이 카드 · 나를 부른 글 · 보내는 중/실패면 거기서 말풍선이 끝났다. 이 줄이 카드 · 나를 부른 글이면 새 조각
        const top = first || bare || mention || !prev || prev.bare || prev.mention || !!prev.m.state;
        if (prev) prev.bottom = top;
        // 스티커 카드는 머리 띠에 아바타 · 닉네임이 있어 이름 줄을 붙이지 않는다
        const named = first && !m.mine && !sticker;
        const row: ChatRow = { m, index: out.length, first, named, grade: named ? gradeOf(m.grade) : null, mention, bare, sticker, top, bottom: true, day, fresh };
        out.push(row);
        prev = row;
        prevDay = key;
        prevMinute = minute;
    }
    return out;
});
/** 줄을 말풍선(이어 붙는 조각)마다 묶는다 */
const blocks = computed<ChatBlock[]>(() => {
    const out: ChatBlock[] = [];
    for (const row of rows.value) {
        const last = out.at(-1);
        if (row.top || !last) out.push({ key: row.m.id, rows: [row] });
        else last.rows.push(row);
    }
    return out;
});

// ── 말풍선 모양(사용자 2026-12-15 시안 v5) ──
/** 등급 이름 뱃지 색 — 등급 도트별 옅은 바탕 + 진한 글자(DB 시드 V196 의 badge_color 와 같은 짝) */
const GRADE_TONE: Record<GradeSpriteKey, string> = {
    SPROUT: 'bg-surface-100 text-surface-500 dark:bg-surface-700 dark:text-surface-300',
    BOLT: 'bg-teal-100 text-teal-700 dark:bg-teal-950 dark:text-teal-300',
    ANTENNA: 'bg-blue-100 text-blue-700 dark:bg-blue-950 dark:text-blue-300',
    BATTERY: 'bg-cyan-100 text-cyan-700 dark:bg-cyan-950 dark:text-cyan-300',
    GEAR: 'bg-indigo-100 text-indigo-700 dark:bg-indigo-950 dark:text-indigo-300',
    HEART: 'bg-green-100 text-green-700 dark:bg-green-950 dark:text-green-300',
    LIGHTNING: 'bg-orange-100 text-orange-700 dark:bg-orange-950 dark:text-orange-300',
    STAR: 'bg-violet-100 text-violet-700 dark:bg-violet-950 dark:text-violet-300',
    CROWN: 'bg-amber-100 text-amber-700 dark:bg-amber-950 dark:text-amber-300',
    LEGEND: 'bg-red-100 text-red-700 dark:bg-red-950 dark:text-red-300',
    MYTH: 'bg-pink-100 text-pink-700 dark:bg-pink-950 dark:text-pink-300',
};
function gradeTone(grade: GradeLook): string {
    return GRADE_TONE[grade.sprite] ?? GRADE_TONE.SPROUT;
}
/** 작성자 아바타(움직이는 아바타는 정지 그림 — 홈 「지금 채팅 중」과 같은 규칙). 손님 · 가린 줄은 null(회색 동그라미) */
function avatarOf(m: StockChatLine): string | null {
    if (m.hidden || m.guestCode) return null;
    return m.avatarStillUrl ?? m.avatarUrl ?? UtilAvatar.FALLBACK_URL;
}
/**
 * 말풍선 칸 — 남의 글 = 아바타 칸(26px) · 말풍선(가장 긴 조각만큼, 이름 아래 들여 씀) · 빈칸,
 * 내 글 = 빈칸 · 말풍선(오른쪽, 왼쪽 30px 는 비운다). 카드만 있는 줄은 남의 글 = 아바타 칸 다음부터, 내 글 = 왼쪽 30px 를 뺀 끝까지
 */
function blockColumns(block: ChatBlock): string {
    const head = block.rows[0]!;
    // 스티커 카드는 내 것도 남의 것도 왼쪽 끝부터 전체 폭
    if (head.sticker) return '0px minmax(0, 1fr)';
    if (head.bare) return head.m.mine ? '30px minmax(0, 1fr)' : '26px minmax(0, 1fr)';
    return head.m.mine ? 'minmax(0, 1fr) fit-content(calc(100% - 30px))' : '26px fit-content(calc(100% - 26px)) minmax(0, 1fr)';
}
/** 나를 부른 글 — 말풍선(카드)의 옅은 호박색 테두리 */
function mentionRing(row: ChatRow): string {
    return row.mention ? 'ring-1 ring-amber-400/70 dark:ring-amber-500/60' : '';
}
/** 말풍선 조각 — 바탕 · 위아래 안 여백(끝 3px · 이음 1px) · 끝 조각의 옅은 그림자 */
function pieceClass(row: ChatRow): string[] {
    return [
        'flow-root px-2',
        row.m.mine ? 'bg-[#fff1dc] dark:bg-[#3a2c18]' : 'bg-surface-0 md:bg-[var(--page-bg)] dark:bg-surface-800 md:dark:bg-surface-800',
        row.top ? 'pt-[3px]' : 'pt-px',
        row.bottom ? 'pb-[3px] shadow-[0_1px_0_rgba(0,0,0,0.05)]' : 'pb-px',
        mentionRing(row),
    ];
}
/** 말풍선 조각 모서리 — 위 조각은 위만 · 가운데는 없음 · 마지막은 아래만 6px. 묶음 첫 조각의 말꼬리 쪽(남 왼쪽 위 · 나 오른쪽 위)은 2px */
function pieceRadius(row: ChatRow): string {
    const tail = row.first ? '2px' : '6px';
    const left = row.top ? (row.m.mine ? '6px' : tail) : '0';
    const right = row.top ? (row.m.mine ? tail : '6px') : '0';
    const bottom = row.bottom ? '6px' : '0';
    return `${left} ${right} ${bottom} ${bottom}`;
}
/** 인용 카드 — 글과 같이 있으면 말풍선 안 옅은 상자, 카드만 있으면 카드가 말풍선(흰 바탕 · 늘 같은 폭) */
function quoteClass(row: ChatRow): string[] {
    if (row.bare) {
        return [
            'w-full rounded-[2px_6px_6px_2px] shadow-[0_1px_0_rgba(0,0,0,0.06)]',
            row.m.mine ? 'bg-[#fff7ea] hover:bg-[#fff1dc] dark:bg-[#3a2c18] dark:hover:bg-[#46351c]' : 'bg-surface-0 hover:bg-surface-50 md:bg-[var(--page-bg)] md:hover:bg-surface-100 dark:bg-surface-800 dark:hover:bg-surface-700 md:dark:bg-surface-800 md:dark:hover:bg-surface-700',
            mentionRing(row),
        ];
    }
    return ['mt-1 rounded-r-md', row.m.mine ? 'bg-white/70 hover:bg-white dark:bg-black/20 dark:hover:bg-black/30' : 'bg-[#f4f5f7] hover:bg-surface-100 md:bg-surface-0 md:hover:bg-surface-50 dark:bg-surface-900/60 dark:hover:bg-surface-900 md:dark:bg-surface-900/60 md:dark:hover:bg-surface-900'];
}
/** 보내는 중 · 실패 줄 자리 — 말풍선 아래, 말풍선과 같은 쪽(말풍선 폭을 넓히지 않게 빈칸까지 걸친다) */
function statusPlace(row: ChatRow): string {
    return row.m.mine ? 'col-[1/-1] justify-self-end' : 'col-[2/-1]';
}

// ── 모바일(터치) 길게 누르기 — ⋯ 메뉴를 연다(떠 있는 도구 막대도 같이 보인다) ──
const LONG_PRESS_MS = 450;
/** 손가락이 이만큼(px) 움직이면 누르기가 아니라 굴리기 */
const LONG_PRESS_SLOP = 8;
let press: { x: number; y: number; timer: ReturnType<typeof setTimeout> } | null = null;
/** 길게 누르기로 메뉴를 열었다 — 손을 뗄 때 따라오는 누르기(click · contextmenu)를 삼킨다 */
let pressFired = false;
function pressStart(e: PointerEvent, m: StockChatLine): void {
    pressEnd();
    pressFired = false;
    if (e.pointerType !== 'touch' || m.hidden || m.state) return;
    press = {
        x: e.clientX,
        y: e.clientY,
        timer: setTimeout(() => {
            press = null;
            pressFired = true;
            actionFor.value = m.id;
        }, LONG_PRESS_MS),
    };
}
function pressMove(e: PointerEvent): void {
    if (press && Math.hypot(e.clientX - press.x, e.clientY - press.y) > LONG_PRESS_SLOP) pressEnd();
}
function pressEnd(): void {
    if (press) clearTimeout(press.timer);
    press = null;
}
function onContextMenu(e: Event): void {
    if (press || pressFired) e.preventDefault();
}
function onRowClick(e: MouseEvent): void {
    if (!pressFired) return;
    pressFired = false;
    e.preventDefault();
    e.stopPropagation();
}
onBeforeUnmount(pressEnd);

// ── 입력 ──
const inputRef = ref<{
    toggleBold: () => void;
    applyColor: (hex: string | null) => void;
    insertText: (text: string) => void;
    insertEmoticon: (id: string) => void;
    replaceTrigger: (text: string) => void;
    openTrigger: (kind: '/' | '@') => void;
    element: () => HTMLElement | null;
    focus: () => void;
} | null>(null);
const pickerRef = ref<{ show: (tab: 'emoticon' | 'jjal', anchor?: HTMLElement | null) => void } | null>(null);
// ── 강퇴 · 차단(문맥 — 채팅 상태가 놓는다) ──
const { restriction, canKick, canBan, canDeleteAny, restrict, remove } = useStockChatModeration();
const toast = useAppToast();
const { confirm } = useConfirmDialog();
/** 내 쓰기가 막혀 있다 — 입력 상자 대신 안내 한 줄 */
const restricted = computed(() => !!restriction.value);
/** 「채팅이 제한되었어요 · 15:40까지」(오늘이 아니면 날짜도) · 영구면 「채팅이 영구 제한되었어요」 */
const restrictedText = computed(() => {
    const r = restriction.value;
    if (!r) return '';
    if (r.kind === 'BAN' || !r.until) return t('stock.chatRestrictedBan');
    const tm = time.value;
    const end = tm.parts(r.until);
    const today = tm.parts(new Date(props.now).toISOString());
    const sameDay = !!end && !!today && end.y === today.y && end.mo === today.mo && end.d === today.d;
    return t('stock.chatRestrictedUntil', { at: sameDay ? tm.clock(r.until) : tm.shortDateTime(r.until) });
});
const canWrite = computed(() => (props.member || props.guestWrite) && !restricted.value);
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
    rankOpen.value = false;
    settingsTab.value = tab;
    settingsOpen.value = true;
}
function closeSettings(): void {
    settingsOpen.value = false;
}

// ── 채팅 스티커(stock-chat-sticker-contract — 상태 · 서버는 문맥 `useStockChatStickers`) ──
const {
    ready: stickerReady,
    items: stickerItems,
    allFree: stickerAllFree,
    sendIntervalSec: stickerInterval,
    pinSec: stickerPinSec,
    chips: stickerChips,
    bursts: stickerBursts,
    sending: stickerSending,
    send: stickerSend,
    nextBurst,
    replay: stickerReplay,
} = useStockChatStickers();
/** 위 띠 칩 — 기록 속 그 메시지로 옮겨 가 빛내고 팡을 다시 보여 준다 */
function onChipJump(id: string): void {
    jumpToMessage(id);
    const chip = stripChips.value.find((c) => c.messageId === id);
    if (chip) stickerReplay({ id, nickname: chip.nickname, sticker: chip.sticker });
}
/** 위 띠 칩 — 차단한 사람 것은 뺀다(채팅 설정) */
const stripChips = computed(() => {
    const blocked = new Set(prefs.value.blocked.map((b) => b.key));
    return blocked.size ? stickerChips.value.filter((c) => !blocked.has(UtilStockChatPrefs.who({ nickname: c.nickname, guestCode: null }))) : stickerChips.value;
});
/** 지금 터뜨릴 팡(대기열 맨 앞) — 스티커 효과를 끄면 없다 */
/** 지금 터지는 팡 — 「스티커 효과」를 껐어도 직접 누른 다시 보기는 보인다 */
const burst = computed(() => {
    const first = stickerBursts.value[0] ?? null;
    return first && (prefs.value.stickerFx || first.id.startsWith('replay-')) ? first : null;
});
/** 순위 창(🏆) — 채팅 설정 판과 같은 자리라 하나만 연다 */
const rankOpen = ref(false);
function openRank(): void {
    actionFor.value = null;
    settingsOpen.value = false;
    rankOpen.value = true;
}
/** 🎁 고르기 창 · 막힌 까닭 */
const stickerOpen = ref(false);
const stickerError = ref('');
function toggleSticker(): void {
    if (stickerOpen.value) closeSticker();
    else {
        stickerError.value = '';
        colorOpen.value = false;
        stickerOpen.value = true;
    }
}
function closeSticker(): void {
    stickerOpen.value = false;
    stickerError.value = '';
}
/** 스티커 보내기 — 보내면 창을 닫고(목록 맨 아래로 내려가 팡), 막히면 창 안에 까닭 */
async function sendSticker(stickerId: string, qty: StockChatStickerQty, message: string): Promise<void> {
    stickerError.value = '';
    const problem = await stickerSend(stickerId, qty, message);
    if (problem) {
        stickerError.value = problem;
        return;
    }
    closeSticker();
    // 내가 보내면 「새 메시지」 선은 없앤다(보통 메시지와 같다)
    lineOff.value = true;
}

/** 인용 출처 글자 — 글은 게시판 이름, 그 밖은 「종류 · 출처」(공시 · 회사 · 경제 일정 · 날짜 …) */
function quoteSource(q: StockChatQuote): string {
    if (q.kind === 'POST') return q.source ?? '';
    const kind = t(`stock.chatQuoteKind.${q.kind}`);
    return q.source ? `${kind} · ${q.source}` : kind;
}
/** 바깥 원문으로 가는 인용(새 창) — 공시(DART) · 지수(연합뉴스 기사). 그 밖은 앱 안 주소 */
function quoteExternal(q: StockChatQuote): boolean {
    return q.kind === 'DISCLOSURE' || q.kind === 'INDEX';
}
/** 지수 카드 꼬리표 옆 종류 이름(코스피 마감 등) — 지수가 아니거나 모르는 ref 면 null */
function quoteIndexKind(q: StockChatQuote): string | null {
    return q.kind === 'INDEX' ? UtilStockMessages.chatQuoteIndexKind(t, q.ref) : null;
}

// ── 메시지 메뉴(답글 · 북마크 · 복사 · 차단) ──
const MENU_ITEM =
    'flex w-full cursor-pointer items-center gap-2 whitespace-nowrap px-3 py-2 text-left text-[0.8125rem] font-semibold hover:bg-surface-100 focus-visible:bg-surface-100 focus-visible:outline-none max-md:py-2.5 max-md:text-sm dark:hover:bg-surface-800 dark:focus-visible:bg-surface-800';
/** 메시지 도구 막대 단추(답글 · ⋯) — 모양 · 쉴 때 색 */
const TOOL_BUTTON = 'grid size-7 cursor-pointer place-items-center rounded-md focus-visible:outline-2 focus-visible:outline-primary';
const TOOL_IDLE = 'text-muted-color hover:bg-surface-100 hover:text-color dark:hover:bg-surface-800';
/** 입력 상자 도구 줄 단추 — 모양 · 쉴 때 색 */
const COMPOSER_TOOL = 'grid size-8 shrink-0 cursor-pointer place-items-center rounded-lg focus-visible:outline-2 focus-visible:outline-primary disabled:cursor-default disabled:opacity-50 max-md:size-9';
const COMPOSER_IDLE = 'text-muted-color hover:bg-surface-100 hover:text-color dark:hover:bg-surface-800';
/** 메시지 글 앞 종목 칩 — 글보다 두 단계 작은 글자(사용자 2026-12-15), 말풍선 안에서 글과 세로 가운데(align-middle 은 2px 낮아 올린다) · 바탕은 남의 글 / 내 글(흰색 80%) */
const STOCK_CHIP = 'relative -top-[2px] mr-1 inline-block max-w-full truncate rounded-md px-1.5 align-middle text-[0.625rem] font-semibold leading-4 tabular-nums';
const STOCK_CHIP_OTHER = 'bg-surface-100 md:bg-surface-0 dark:bg-surface-700 md:dark:bg-surface-700';
const STOCK_CHIP_MINE = 'bg-white/80 dark:bg-black/25';
/** 답글(@부르기)을 할 수 있는 줄 — 남의 회원 글 · 내가 쓸 수 있을 때 */
function canReply(m: StockChatLine): boolean {
    return !m.mine && !m.guestCode && canWrite.value;
}
/** 메뉴를 연 메시지 ID */
const actionFor = ref<string | null>(null);
function closeActions(): void {
    actionFor.value = null;
}
watch(actionFor, (id) => {
    kickOpen.value = false;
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
    flashRow(log, el, target.id);
}
/** 위 띠의 스티커 칩 → 기록 속 그 메시지로 옮겨 가 잠깐 빛난다(부르기 이동과 같은 동작). 기록에 없으면(오래돼 안 불러옴 · 거름) 아무것도 안 한다 */
function jumpToMessage(id: string): void {
    const log = logEl.value;
    const el = log?.querySelector<HTMLElement>(`[data-msg-id="${CSS.escape(id)}"]`) ?? null;
    if (log && el) flashRow(log, el, id);
}
/** 그 줄을 목록 가운데로 굴리고(페이지는 그대로) 잠깐 빛낸다 */
function flashRow(log: HTMLElement, el: HTMLElement, id: StockChatLine['id']): void {
    const top = log.scrollTop + (el.getBoundingClientRect().top - log.getBoundingClientRect().top) - (log.clientHeight - el.offsetHeight) / 2;
    log.scrollTo({ top: Math.max(0, top), behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' });
    clearTimeout(flashTimer);
    flashId.value = null;
    void nextTick(() => {
        flashId.value = id;
        flashTimer = setTimeout(() => (flashId.value = null), 1600);
    });
}

function reply(m: StockChatLine): void {
    actionFor.value = null;
    inputRef.value?.insertText(`@${m.nickname} `);
    inputRef.value?.focus();
}
/** 머리 「지금 참여 중」 목록에서 이름을 눌렀다 — 답글과 같이 입력 칸에 `@닉네임 ` (채팅 작성자 이름에는 누르기 동작이 없어 답글을 따른다) */
function mentionFromList(nickname: string): void {
    actionFor.value = null;
    inputRef.value?.insertText(`@${nickname} `);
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

// ── 강퇴 · 영구 차단(stock-page-contract 「채팅 강퇴·차단」 — 강퇴 = 운영진 · 주식 게시판 스텝, 영구 차단 = 운영진만. 막는 것은 서버다) ──
/** 강퇴 기간 — 메뉴에서 고른다 */
const KICK_CHOICES: readonly { minutes: StockChatKickMinutes; label: string }[] = [
    { minutes: 10, label: 'stock.chatKick10' },
    { minutes: 60, label: 'stock.chatKick60' },
    { minutes: 1440, label: 'stock.chatKick1440' },
];
/** 메뉴에서 강퇴 기간을 펼쳤다(메뉴를 닫거나 다른 줄을 열면 접는다) */
const kickOpen = ref(false);
/** 강퇴 · 차단을 걸 수 있는 줄 — 남의 메시지(가린 · 보내는 중 줄은 메뉴가 없다)이고 권한이 있을 때 */
function canModerate(m: StockChatLine): boolean {
    return !m.mine && !m.hidden && !m.state && (canKick.value || canBan.value);
}
let restricting = false;
/**
 * 그 메시지를 쓴 사람을 강퇴 · 영구 차단 — 확인 창 뒤 서버에 걸고 결과를 토스트로 알린다.
 * @param {StockChatLine} m - 근거 메시지.
 * @param {StockChatRestrictionKind} kind - `KICK` · `BAN`.
 * @param {StockChatKickMinutes | null} minutes - 강퇴 기간(BAN 이면 null).
 */
async function restrictOf(m: StockChatLine, kind: StockChatRestrictionKind, minutes: StockChatKickMinutes | null): Promise<void> {
    actionFor.value = null;
    if (restricting) return;
    const name = nameOf(m);
    const choice = KICK_CHOICES.find((k) => k.minutes === minutes);
    const duration = choice ? t(choice.label) : '';
    const ban = kind === 'BAN';
    const ok = await confirm({
        title: ban ? t('stock.chatBanConfirmTitle', { name }) : t('stock.chatKickConfirmTitle', { name, duration }),
        message: ban ? t('stock.chatBanConfirmMessage') : t('stock.chatKickConfirmMessage'),
        confirmLabel: ban ? t('stock.chatBan') : t('stock.chatKick'),
        tone: 'danger',
    });
    if (!ok || restricting) return;
    restricting = true;
    try {
        const res = await restrict(m.id, kind, ban ? null : minutes);
        if (!res.changed) toast.show(t('stock.chatRestrictAlready'));
        else toast.success(ban ? t('stock.chatBanDone', { name }) : t('stock.chatKickDone', { name, duration }));
    } catch (e) {
        toast.error(e instanceof ApiError && e.code === 'CHAT_RESTRICT_PROTECTED' ? t('stock.chatRestrictProtected') : UtilBoardMessages.of(t, e));
    } finally {
        restricting = false;
    }
}

// ── 메시지 삭제(stock-page-contract 「채팅 메시지 삭제」 — 본인은 보낸 지 1시간 안 · 운영진은 언제든 누구 것이든. 막는 것은 서버다) ──
/**
 * 「삭제」 메뉴를 보일 줄 — 가린 · 보내는 중 · 실패한 줄은 빼고, 운영진이거나 내 메시지를 보낸 지 1시간 안일 때.
 * 시각은 메뉴를 열 때 잰다(열어 둔 채 1시간이 지나면 서버가 `CHAT_DELETE_EXPIRED` 로 막는다).
 * @param {StockChatLine} m - 메시지.
 * @returns {boolean} 보인다.
 */
function canDelete(m: StockChatLine): boolean {
    if (m.hidden || m.state) return false;
    if (canDeleteAny.value) return true;
    if (!m.mine) return false;
    const at = Date.parse(m.createdAt);
    return Number.isFinite(at) && Date.now() - at < UtilStock.CHAT_DELETE_MS;
}
let deleting = false;
/**
 * 메시지 삭제 — 확인 창(본인 글 · 운영진이 남의 글 문구가 다르다) 뒤 서버에 지우고, 성공하면 그 줄은 채팅 상태가 바로 가리고 「삭제했어요」 토스트, 오류도 토스트.
 * @param {StockChatLine} m - 지울 메시지.
 */
async function deleteOf(m: StockChatLine): Promise<void> {
    actionFor.value = null;
    if (deleting) return;
    const own = m.mine;
    const ok = await confirm({
        title: own ? t('stock.chatDeleteConfirmTitle') : t('stock.chatDeleteStaffConfirmTitle'),
        message: own ? t('stock.chatDeleteConfirmMessage') : t('stock.chatDeleteStaffConfirmMessage'),
        confirmLabel: t('stock.chatDelete'),
        tone: 'danger',
    });
    if (!ok || deleting) return;
    deleting = true;
    try {
        await remove(m.id);
        toast.success(t('stock.chatDeleteDone'));
    } catch (e) {
        toast.error(e instanceof ApiError && e.code === 'CHAT_DELETE_EXPIRED' ? t('stock.chatDeleteExpired') : UtilBoardMessages.of(t, e));
    } finally {
        deleting = false;
    }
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
        } else if (rankOpen.value) {
            rankOpen.value = false;
            e.preventDefault();
        } else if (stickerOpen.value) {
            closeSticker();
            e.preventDefault();
        }
        return;
    }
    const target = e.target as HTMLElement | null;
    if (e.ctrlKey || e.metaKey || e.altKey || settingsOpen.value || rankOpen.value || !target || target.isContentEditable || /^(INPUT|TEXTAREA|SELECT)$/.test(target.tagName)) return;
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
    // 내가 보내면 「새 메시지」 선은 없앤다(다시 들어오면 새 기준으로)
    lineOff.value = true;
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
