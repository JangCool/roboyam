<template>
    <!--
        모바일 LIVE CHAT 가젯(stock-page-contract — 사용자 2026-12-08 「채팅 가젯 이렇게 만들어줘, 채팅 참여하면 채팅 탭으로」).
        모바일 시세·글 탭에만 둔다(예전 아래쪽 한 줄 띠를 대신한다). 머리 「LIVE CHAT」 · 「● 실시간」(연결됐을 때) + 「지금 이야기 중 · N명 접속」,
        안쪽 상자 = 최근 메시지 3줄(닉네임 · 내용 한 줄 — 줄 높이 28px · 글자 13px, 사용자 2026-12-12 「높이 살짝 더 줄이고 글자 작게·여백 조정」) + 「채팅 참여하기 ›」 — 상자 전체가 채팅 탭(`?tab=chat`, 뒤로 가기 기록을 쌓지 않는다)으로 가는 링크.
        가린 메시지는 「운영자가 가린 메시지예요」, 사진만 있으면 「사진」. 메시지가 없으면 첫 마디를 권한다.
    -->
    <section class="gadget-card" :aria-labelledby="headingId" data-testid="stock-live-chat">
        <div class="flex items-center gap-2">
            <h2 :id="headingId" class="m-0 min-w-0 flex-1 truncate text-lg font-extrabold tracking-tight">{{ t('stock.liveChatTitle') }}</h2>
            <!-- 실시간 표시 — 시세 목록의 「● 실시간」과 같은 모양, 실시간 연결이 붙어 있을 때만. 점이 커졌다 작아지며 바깥 고리가 퍼진다(사용자 2026-12-08), 움직임 줄이기 설정이면 멈춘다 -->
            <span v-if="status === 'ready'" class="inline-flex shrink-0 items-center gap-1.5 text-xs font-semibold text-green-600 dark:text-green-400" data-testid="stock-live-chat-live">
                <span class="relative inline-flex size-2" aria-hidden="true">
                    <span class="live-dot-ring absolute inset-0 rounded-full bg-current" />
                    <span class="live-dot-core relative size-2 rounded-full bg-current" />
                </span>{{ t('stock.live') }}
            </span>
        </div>
        <p class="m-0 mt-0.5 flex items-center gap-1.5 text-[0.8125rem] text-muted-color">
            <i class="pi pi-comment text-xs" aria-hidden="true" />
            <span>{{ t('stock.liveChatNow') }}</span>
            <template v-if="status === 'ready'">
                <span aria-hidden="true">·</span>
                <span class="font-semibold tabular-nums text-color" data-testid="stock-live-chat-online">{{ t('stock.liveChatOnline', { n: online.toLocaleString('en-US') }) }}</span>
            </template>
        </p>

        <NuxtLink
            :to="{ path: UtilStock.PATH, query: UtilStock.tabQuery('CHAT') }"
            replace
            class="group mt-2 block rounded-xl border border-hairline bg-surface-50 px-3 pt-1.5 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary dark:bg-surface-900"
            data-testid="stock-live-chat-join"
        >
            <ul v-if="status === 'loading'" class="m-0 list-none p-0" aria-hidden="true">
                <li v-for="n in ROWS" :key="n" class="flex h-7 items-center gap-2">
                    <span class="h-3 w-12 animate-pulse rounded bg-surface-200 dark:bg-surface-700" />
                    <span class="h-3 flex-1 animate-pulse rounded bg-surface-200 dark:bg-surface-700" :class="n % 2 ? 'max-w-48' : 'max-w-36'" />
                </li>
            </ul>
            <p v-else-if="recent.length === 0" class="m-0 flex h-[5.25rem] items-center justify-center text-xs text-muted-color">{{ t('stock.liveChatEmpty') }}</p>
            <ul v-else class="m-0 list-none p-0" data-testid="stock-live-chat-rows">
                <li v-for="m in recent" :key="m.id" class="flex h-7 min-w-0 items-center gap-2 text-[0.8125rem]">
                    <span class="max-w-[6.5rem] shrink-0 truncate text-xs font-bold" :class="m.guestCode ? 'text-muted-color' : UtilStock.nickClass(m.nickname)">{{ UtilStockMessages.chatName(t, m) }}</span>
                    <!-- 로보티콘·이모지(`:emo-ID:` 토큰)는 채팅과 같이 그림으로(사용자 2026-12-08) -->
                    <span v-if="!m.hidden && m.text" class="live-line min-w-0 flex-1 truncate"><EmoticonText :text="m.text" /></span>
                    <span v-else class="min-w-0 flex-1 truncate" :class="m.hidden ? 'text-muted-color' : ''">{{ line(m) }}</span>
                </li>
            </ul>
            <span class="mt-1 flex h-9 items-center border-t border-hairline text-xs font-semibold text-muted-color group-hover:text-color">
                <span class="flex-1">{{ t('stock.liveChatJoin') }}</span>
                <i class="pi pi-angle-right text-sm" aria-hidden="true" />
            </span>
        </NuxtLink>
    </section>
</template>

<script setup lang="ts">
import type { StockChatMessage } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';
import UtilStockMessages from '~/utils/util-stock-messages';

interface Props {
    messages: StockChatMessage[];
    online: number;
    status: 'loading' | 'ready' | 'error';
}

const props = defineProps<Props>();

/** 보여 줄 최근 메시지 줄 수 */
const ROWS = 3;

const { t } = useI18n();
const headingId = useId();

/** 최근 3줄(오래된 것 위 · 최신 아래 — 채팅 화면과 같은 차례) */
const recent = computed(() => props.messages.slice(-ROWS));

function line(m: StockChatMessage): string {
    if (m.hidden) return UtilStockMessages.chatHidden(t, m);
    return m.text || (m.image ? t('stock.chatPhoto') : '');
}
</script>

<style scoped>
/* 한 줄 미리 보기 — 로보티콘(채팅은 100px)·짤은 글자 높이에 맞춰 작게 */
.live-line :deep(img.emoticon),
.live-line :deep(img.jjal) {
    display: inline-block;
    width: 1.25rem;
    height: 1.25rem;
    margin: 0 0.125rem;
    object-fit: contain;
    vertical-align: middle;
}
/* 실시간 점 — 가운데 점은 커졌다 작아지고(숨쉬기), 바깥 고리는 커지며 사라진다 */
.live-dot-core {
    animation: live-dot-breathe 1.6s ease-in-out infinite;
}
.live-dot-ring {
    animation: live-dot-ring 1.6s ease-out infinite;
}
@keyframes live-dot-breathe {
    0%,
    100% {
        transform: scale(0.75);
    }
    50% {
        transform: scale(1.15);
    }
}
@keyframes live-dot-ring {
    0% {
        transform: scale(1);
        opacity: 0.55;
    }
    100% {
        transform: scale(2.6);
        opacity: 0;
    }
}
@media (prefers-reduced-motion: reduce) {
    .live-dot-core,
    .live-dot-ring {
        animation: none;
    }
    .live-dot-ring {
        opacity: 0;
    }
}
</style>
