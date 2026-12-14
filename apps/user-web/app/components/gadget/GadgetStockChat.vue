<template>
    <!--
        지금 채팅 중 가젯(`STOCK_CHAT` — irobit-talk-contract 「지금 채팅 중」, 시안 desktop-talk-lower-abc.png B). **PC 전용** — 휴대폰 홈에서는 그리지 않는다(하단 탭에 채팅이 있다, `UtilGadget.isVisible`).
        채팅방은 주식 채팅방 하나뿐. 가젯 `data` 는 늘 null — 값은 주식 채팅의 공개 API(`GET /api/stock/chat/summary` 접속자 수 · `GET /api/stock/chat` 최근 메시지)를 브라우저에서 받는다(1분마다, 창이 보일 때만).
          · 머리: 「지금 채팅 중」(아이콘 초록) + 오른쪽 「● N명 대화 중 · 들어가기 ›」(주식 채팅 탭 `/stock?tab=chat`). 조용할 때(접속자 0)는 가젯을 바꾸지 않고 「마지막 대화 N시간 전 · 들어가기 ›」.
          · 본문: 최근 채팅 3줄(아바타 · 닉네임 · 말 한 줄 · 시간) — 전체가 채팅 탭 링크. 가린 메시지·사진만 있는 메시지는 주식 화면 LIVE CHAT 카드(`StockLiveChatCard`)와 같은 문구.
        받지 못했거나 메시지가 없으면 숫자 줄을 빼고 첫 마디를 권하는 안내(가젯 전체를 오류로 바꾸지 않는다).
    -->
    <GadgetFrame :gadget="frameGadget" :empty="false">
        <template #head>
            <NuxtLink
                :to="chatTo"
                class="ml-2 inline-flex shrink-0 grow-[999] items-center justify-end gap-1 whitespace-nowrap rounded text-xs font-semibold focus-visible:outline-2 focus-visible:outline-primary"
                data-testid="home-stock-chat-enter"
            >
                <template v-if="online !== null && online > 0">
                    <span class="inline-flex items-center gap-1 text-green-600 dark:text-green-400" data-testid="home-stock-chat-online">
                        <span class="size-1.5 rounded-full bg-current" aria-hidden="true" />{{ t('home.chatGadgetOnline', { n: online.toLocaleString() }) }}
                    </span>
                    <span class="text-muted-color" aria-hidden="true">·</span>
                </template>
                <template v-else-if="lastAgo">
                    <span class="font-normal text-muted-color" data-testid="home-stock-chat-last">{{ t('home.chatGadgetLast', { ago: lastAgo }) }}</span>
                    <span class="text-muted-color" aria-hidden="true">·</span>
                </template>
                <span class="font-normal text-muted-color hover:text-color">{{ t('home.chatGadgetEnter') }} ›</span>
            </NuxtLink>
        </template>

        <ul v-if="state === 'loading'" class="m-0 list-none p-0 pt-1" role="status" :aria-label="t('common.loading')">
            <li v-for="n in ROWS" :key="n" class="flex h-[2.125rem] items-center gap-2" aria-hidden="true">
                <span class="size-5 shrink-0 animate-pulse rounded-full bg-surface-200 dark:bg-surface-800" />
                <span class="h-3 w-14 animate-pulse rounded bg-surface-200 dark:bg-surface-800" />
                <span class="h-3 flex-1 animate-pulse rounded bg-surface-200 dark:bg-surface-800" :class="n % 2 ? 'max-w-48' : 'max-w-36'" />
            </li>
        </ul>
        <NuxtLink v-else-if="recent.length === 0" :to="chatTo" class="flex min-h-[6.375rem] items-center justify-center rounded-md text-xs text-muted-color hover:text-color focus-visible:outline-2 focus-visible:outline-primary" data-testid="home-stock-chat-empty">
            {{ t('stock.liveChatEmpty') }}
        </NuxtLink>
        <NuxtLink v-else :to="chatTo" class="block rounded-md pt-1 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary" data-testid="home-stock-chat">
            <ul class="m-0 list-none p-0">
                <li v-for="m in recent" :key="m.id" class="gadget-hover flex h-[2.125rem] min-w-0 items-center gap-2 rounded text-[0.8125rem]" data-testid="home-stock-chat-row">
                    <img :src="avatarOf(m)" alt="" class="size-5 shrink-0 rounded-full bg-surface-100 object-cover dark:bg-surface-800" loading="lazy" decoding="async" />
                    <span class="max-w-[6.5rem] shrink-0 truncate text-xs font-bold" :class="m.guestCode ? 'text-muted-color' : UtilStock.nickClass(m.nickname)">{{ UtilStockMessages.chatName(t, m) }}</span>
                    <span v-if="!m.hidden && m.text" class="chat-line min-w-0 flex-1 truncate"><EmoticonText :text="m.text" /></span>
                    <span v-else class="min-w-0 flex-1 truncate" :class="m.hidden ? 'text-muted-color' : ''">{{ line(m) }}</span>
                    <span class="shrink-0 whitespace-nowrap text-[0.6875rem] tabular-nums text-muted-color">{{ time.ago(m.createdAt, now) }}</span>
                </li>
            </ul>
        </NuxtLink>
    </GadgetFrame>
</template>

<script setup lang="ts">
import type { Gadget } from '~/composables/gadget/api/useGadgetApi.types';
import type { StockChatMessage, StockChatSummary } from '~/composables/stock/api/useStockApi.types';
import UtilAvatar from '~/utils/util-avatar';
import UtilStock from '~/utils/util-stock';
import UtilStockMessages from '~/utils/util-stock-messages';

interface Props {
    gadget: Gadget;
}

const props = withDefaults(defineProps<Props>(), {});

/** 보여 줄 최근 메시지 줄 수 */
const ROWS = 3;
/** 다시 받는 간격(ms) — 창이 보일 때만 */
const REFRESH_MS = 60_000;
/** 초록(채팅 — 주식 화면 「● 실시간」과 같은 색) */
const GREEN = '#16a34a';

const { t } = useI18n();
const api = useStockApi();
const time = useDisplayTime();
const { now } = useGadgetShared();

/** 주식 채팅 탭 — 가젯 「더보기」가 따로 없으면 여기로도 */
const chatTo = { path: UtilStock.PATH, query: UtilStock.tabQuery('CHAT') };

/** 틀에 넘길 가젯 — 제목이 비면 기본 이름, 아이콘은 운영자가 고른 것이 없으면 말풍선(초록) */
const frameGadget = computed<Gadget>(() => {
    const style = props.gadget.style;
    const noIcon = style.iconSource === 'PRIME' && !style.icon;
    return {
        ...props.gadget,
        title: props.gadget.title || t('home.chatGadgetTitle'),
        style: { ...style, icon: noIcon ? 'pi-comments' : style.icon, iconColor: style.iconColor ?? GREEN },
    };
});

const state = ref<'loading' | 'ready'>('loading');
const summary = ref<StockChatSummary | null>(null);
const messages = ref<StockChatMessage[]>([]);

/** 최근 3줄(오래된 것 위 · 최신 아래 — 채팅 화면과 같은 차례) */
const recent = computed(() => messages.value.slice(-ROWS));
/** 접속자 수 — 요약을 못 받았으면 최근 메시지 조회의 값, 둘 다 없으면 null(숫자 줄을 뺀다) */
const online = computed<number | null>(() => summary.value?.online ?? null);
/** 마지막 대화 — 요약의 시각(서버가 주면) 또는 받은 마지막 메시지 시각 */
const lastAgo = computed(() => {
    const iso = summary.value?.lastMessageAt ?? messages.value.at(-1)?.createdAt ?? null;
    return iso ? time.value.ago(iso, now.value) : '';
});

function avatarOf(m: StockChatMessage): string {
    if (m.hidden || m.guestCode) return UtilAvatar.FALLBACK_URL;
    return m.avatarStillUrl ?? m.avatarUrl ?? UtilAvatar.FALLBACK_URL;
}

function line(m: StockChatMessage): string {
    if (m.hidden) return UtilStockMessages.chatHidden(t, m);
    return m.text || (m.image ? t('stock.chatPhoto') : '');
}

let controller: AbortController | null = null;

/** 요약·최근 메시지를 따로 받는다 — 하나가 실패해도 나머지는 그린다 */
async function load(): Promise<void> {
    controller?.abort();
    const own = new AbortController();
    controller = own;
    // 요약의 `after` 는 비운다 — 하단 탭 배지의 「마지막으로 본 메시지」 기준(`useStockChatSummary`)을 건드리지 않는다
    const [s, c] = await Promise.allSettled([api.chatSummary(null, own.signal), api.chat(null, own.signal)]);
    if (own.signal.aborted) return;
    summary.value = s.status === 'fulfilled' ? s.value : null;
    if (c.status === 'fulfilled') {
        messages.value = c.value.items;
        if (!summary.value) summary.value = { online: c.value.online, lastMessageId: c.value.items.at(-1)?.id ?? null, newCount: null };
    }
    state.value = 'ready';
}

let timer: ReturnType<typeof setInterval> | null = null;
onMounted(() => {
    void load();
    timer = setInterval(() => {
        if (document.visibilityState === 'visible') void load();
    }, REFRESH_MS);
});
onBeforeUnmount(() => {
    controller?.abort();
    if (timer) clearInterval(timer);
});
</script>

<style scoped>
/* 한 줄 미리 보기 — 로보티콘·짤은 글자 높이에 맞춰 작게(주식 화면 LIVE CHAT 카드와 같다) */
.chat-line :deep(img.emoticon),
.chat-line :deep(img.jjal) {
    display: inline-block;
    width: 1.25rem;
    height: 1.25rem;
    margin: 0 0.125rem;
    object-fit: contain;
    vertical-align: middle;
}
</style>
