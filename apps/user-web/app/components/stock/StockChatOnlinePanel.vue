<template>
    <!--
        「지금 참여 중」 목록 내용(사용자 2026-12-16 시안 확정 — design/chat-online-list-mockup) — PC 떠 있는 목록 · 모바일 아래 시트가 같이 쓴다(그릇은 `StockChatOnlineList`).
        머리 「지금 참여 중」 + 초록 「23명」 + 오른쪽 옅게 「회원 18 · 손님 5」(모바일은 끝에 ✕) → 회원 줄(28px 아바타 · 굵은 닉네임 · 「운영자」·「나」 칩, 넘치면 목록 안 스크롤)
        → 「… 회원 n명 더」 → 회색 바탕 손님 줄(0명이면 없음) → 맨 아래 옅은 안내(이름을 누를 수 있을 때만).
    -->
    <div class="flex min-h-0 flex-col" data-testid="stock-chat-online-panel">
        <div class="flex shrink-0 items-baseline gap-1.5" :class="sheet ? 'pb-2.5 pl-[18px] pr-3 pt-1' : 'px-3.5 pb-2 pt-3'">
            <h3 :id="titleId" class="m-0 shrink-0 font-bold text-color" :class="sheet ? 'text-base' : 'text-[0.84375rem]'">{{ t('stock.chatOnlineTitle') }}</h3>
            <span class="shrink-0 font-bold tabular-nums text-green-700 dark:text-green-400" :class="sheet ? 'text-[0.8125rem]' : 'text-xs'">{{ t('stock.chatOnlineTotal', { n: total.toLocaleString('en-US') }) }}</span>
            <span v-if="data" class="ml-auto min-w-0 truncate tabular-nums text-muted-color" :class="sheet ? 'text-[0.8125rem]' : 'text-[0.71875rem]'" data-testid="stock-chat-online-split">
                {{ t('stock.chatOnlineSplit', { members: data.memberCount.toLocaleString('en-US'), guests: data.guestCount.toLocaleString('en-US') }) }}
            </span>
            <span v-else class="ml-auto" />
            <button
                v-if="sheet"
                type="button"
                class="-my-1 ml-1 grid size-9 shrink-0 cursor-pointer place-items-center self-center rounded-lg text-muted-color hover:bg-surface-100 hover:text-color focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800"
                :aria-label="t('common.close')"
                :title="t('common.close')"
                data-testid="stock-chat-online-close"
                @click="emit('close')"
            >
                <i class="pi pi-times text-sm" aria-hidden="true" />
            </button>
        </div>

        <!-- 불러오는 중(처음) — 줄 모양 뼈대 -->
        <div v-if="status === 'loading' && !data" role="status" :aria-label="t('common.loading')" class="border-t border-surface-100 py-1 dark:border-surface-800">
            <div v-for="n in 4" :key="n" class="flex items-center gap-2.5" :class="sheet ? 'min-h-11 px-[18px]' : 'px-3.5 py-1.5'" aria-hidden="true">
                <div class="size-7 shrink-0 animate-pulse rounded-full bg-surface-100 dark:bg-surface-800" />
                <div class="h-3 animate-pulse rounded bg-surface-100 dark:bg-surface-800" :class="n % 2 ? 'w-1/2' : 'w-1/3'" />
            </div>
        </div>
        <!-- 실패(처음) — 한 줄 안내 + 다시 시도 -->
        <div v-else-if="status === 'error' && !data" class="flex items-center gap-2 border-t border-surface-100 py-3 text-[0.8125rem] text-muted-color dark:border-surface-800" :class="sheet ? 'px-[18px]' : 'px-3.5'" role="alert" data-testid="stock-chat-online-error">
            <span class="min-w-0 flex-1">{{ t('stock.chatOnlineLoadFailed') }}</span>
            <button type="button" class="shrink-0 cursor-pointer rounded-md px-2 py-1 text-xs font-semibold text-primary hover:bg-surface-100 focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800" @click="emit('retry')">
                {{ t('common.retry') }}
            </button>
        </div>
        <template v-else-if="data">
            <ul
                class="m-0 min-h-0 list-none overflow-y-auto overscroll-contain border-t border-surface-100 p-0 pb-1 pt-0.5 dark:border-surface-800"
                :class="sheet ? 'max-h-[330px]' : 'max-h-[286px]'"
                :aria-label="t('stock.chatOnlineTitle')"
                data-testid="stock-chat-online-members"
            >
                <li v-for="m in members" :key="m.id" data-testid="stock-chat-online-member">
                    <component
                        :is="mentionable(m) ? 'button' : 'div'"
                        :type="mentionable(m) ? 'button' : undefined"
                        class="flex w-full items-center gap-2.5 text-left"
                        :class="[sheet ? 'min-h-11 px-[18px] py-1' : 'px-3.5 py-1.5', mentionable(m) ? 'cursor-pointer hover:bg-surface-50 focus-visible:bg-surface-50 focus-visible:outline-none dark:hover:bg-surface-800 dark:focus-visible:bg-surface-800' : '']"
                        :title="mentionable(m) ? t('stock.chatOnlineMention', { name: m.nickname }) : undefined"
                        @click="mentionable(m) && emit('mention', m.nickname)"
                    >
                        <img :src="avatarOf(m)" alt="" class="size-7 shrink-0 rounded-full bg-surface-100 object-cover dark:bg-surface-800" loading="lazy" decoding="async" />
                        <span class="min-w-0 flex-1 truncate font-semibold text-color" :class="sheet ? 'text-sm' : 'text-[0.8125rem]'">{{ m.nickname }}</span>
                        <span v-if="m.operator" class="shrink-0 rounded-full bg-blue-100 px-[7px] py-px text-[0.65625rem] font-bold text-blue-700 dark:bg-blue-950 dark:text-blue-300">{{ term('ADMIN_BADGE') }}</span>
                        <span v-if="m.me" class="shrink-0 rounded-full bg-amber-100 px-[7px] py-px text-[0.65625rem] font-bold text-amber-700 dark:bg-amber-950 dark:text-amber-300">{{ t('stock.chatOnlineMe') }}</span>
                    </component>
                </li>
                <!-- 회원이 없거나(손님만) 내가 차단한 회원뿐 — 옅은 한 줄 -->
                <li v-if="!members.length && !data.more" class="py-2.5 text-[0.8125rem] text-muted-color" :class="sheet ? 'px-[18px]' : 'px-3.5'" data-testid="stock-chat-online-none">
                    {{ data.members.length ? t('stock.chatOnlineBlockedOnly') : t('stock.chatOnlineGuestsOnly') }}
                </li>
                <li v-if="data.more > 0" class="pb-0.5 pt-1 text-[0.71875rem] text-muted-color" :class="sheet ? 'px-[18px]' : 'px-3.5'" data-testid="stock-chat-online-more">
                    {{ t('stock.chatOnlineMore', { n: data.more.toLocaleString('en-US') }) }}
                </li>
            </ul>
            <!-- 손님 — 이름 없이 수만 -->
            <div v-if="data.guestCount > 0" class="flex shrink-0 items-center gap-2.5 border-t border-surface-100 bg-surface-50 py-[9px] dark:border-surface-800 dark:bg-surface-800/60" :class="sheet ? 'px-[18px]' : 'px-3.5'" data-testid="stock-chat-online-guests">
                <span class="grid size-7 shrink-0 place-items-center rounded-full bg-surface-200 text-muted-color dark:bg-surface-700" aria-hidden="true"><i class="pi pi-user text-xs" /></span>
                <span class="font-semibold text-surface-700 dark:text-surface-200" :class="sheet ? 'text-sm' : 'text-[0.8125rem]'">{{ t('stock.chatOnlineGuests', { n: data.guestCount.toLocaleString('en-US') }) }}</span>
                <span class="ml-auto shrink-0 text-[0.6875rem] text-surface-400 dark:text-surface-500">{{ t('stock.chatOnlineGuestsNote') }}</span>
            </div>
            <p v-if="canMention" class="m-0 shrink-0 border-t border-surface-100 pb-[9px] pt-[7px] text-[0.6875rem] text-surface-400 dark:border-surface-800 dark:text-surface-500" :class="sheet ? 'px-[18px]' : 'px-3.5'">
                {{ t('stock.chatOnlineHint') }}
            </p>
        </template>
    </div>
</template>

<script setup lang="ts">
import type { StockChatOnline, StockChatOnlineMember } from '~/composables/stock/api/useStockApi.types';
import UtilAvatar from '~/utils/util-avatar';

interface Props {
    /** 받은 목록(차단한 회원을 빼기 전) — 아직 없으면 null */
    data: StockChatOnline | null;
    status: 'loading' | 'ready' | 'error';
    /** 보여 줄 회원(내가 차단한 회원은 뺐다 — 수는 그대로) */
    members: StockChatOnlineMember[];
    /** 머리 초록 수 — 받기 전에는 채팅 접속 수 */
    total: number;
    /** 이름을 누르면 입력 칸에 `@닉네임` 을 넣는다(내가 쓸 수 있을 때) */
    canMention?: boolean;
    /** 모바일 아래 시트 모양(줄 44px · ✕) */
    sheet?: boolean;
    /** 제목 ID — 그릇(대화상자)의 `aria-labelledby` */
    titleId: string;
}

const props = withDefaults(defineProps<Props>(), {
    canMention: false,
    sheet: false,
});

const emit = defineEmits<{
    mention: [nickname: string];
    retry: [];
    close: [];
}>();

const { t } = useI18n();
const { term } = useSiteTerms();

/** 아바타 — 채팅 메시지 줄과 같은 규칙(움직이는 아바타는 정지 그림, 없으면 기본 그림) */
function avatarOf(m: StockChatOnlineMember): string {
    return m.avatarStillUrl ?? m.avatarUrl ?? UtilAvatar.FALLBACK_URL;
}

/** 누르면 부를 수 있는 줄 — 나는 빼고, 내가 쓸 수 있을 때만 */
function mentionable(m: StockChatOnlineMember): boolean {
    return props.canMention && !m.me;
}
</script>
