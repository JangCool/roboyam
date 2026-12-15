<template>
    <!--
        채팅 설정(톱니 — 사용자 2026-12-09 「야선지지 모바일 채팅방 환경설정 참고해서 할 수 있는 것」). 채팅 카드의 메시지 영역을 덮는 판이다(입력 줄은 그대로).
        탭: 설정(글자 크기 · 속보 알림 · 스티커 효과 · 알림 소리 · 회원 채팅만 · 종목 칩 이동 · 비속어 가림) · 북마크 · 차단 · 단축키. 값은 이 브라우저에만(`useStockChatPrefs`).
        Esc · ✕ 로 닫는다. 야선지지의 봇 알림 · 화제 채팅 고정 · 뉴스 카드 · 브라우저 푸시 · 닉네임 흐르는 효과는 우리 채팅에 그 기능이 없어 두지 않았다.
    -->
    <div
        class="absolute inset-0 z-30 flex min-h-0 flex-col bg-surface-0 dark:bg-surface-900"
        role="dialog"
        :aria-labelledby="titleId"
        data-testid="stock-chat-settings"
        @keydown.esc.stop.prevent="emit('close')"
    >
        <div class="flex shrink-0 items-center gap-1 border-b border-hairline px-[var(--gadget-card-pad-x)] py-1.5">
            <h3 :id="titleId" class="m-0 mr-auto text-sm font-bold">{{ t('stock.chatSettings') }}</h3>
            <button
                ref="closeRef"
                type="button"
                class="grid size-9 cursor-pointer place-items-center rounded-lg text-muted-color hover:bg-surface-100 hover:text-color focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800"
                :aria-label="t('stock.chatSettingsClose')"
                :title="t('stock.chatSettingsClose')"
                data-testid="stock-chat-settings-close"
                @click="emit('close')"
            >
                <i class="pi pi-times text-sm" aria-hidden="true" />
            </button>
        </div>
        <div class="flex shrink-0 gap-1 border-b border-hairline px-[var(--gadget-card-pad-x)] py-1.5" role="tablist" :aria-label="t('stock.chatSettings')">
            <button
                v-for="tb in TABS"
                :id="`${titleId}-tab-${tb}`"
                :key="tb"
                type="button"
                role="tab"
                class="min-h-8 cursor-pointer rounded-full px-3 text-xs font-semibold focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                :class="tb === tab ? 'bg-surface-800 text-surface-0 dark:bg-surface-100 dark:text-surface-900' : 'bg-surface-100 text-muted-color hover:text-color dark:bg-surface-800'"
                :aria-selected="tb === tab"
                :aria-controls="`${titleId}-panel`"
                :data-testid="`stock-chat-settings-tab-${tb}`"
                @click="tab = tb"
            >
                {{ t(`stock.chatSettingsTab.${tb}`) }}<span v-if="tb === 'bookmarks' && prefs.bookmarks.length" class="ml-1 tabular-nums opacity-70">{{ prefs.bookmarks.length }}</span><span v-else-if="tb === 'blocked' && prefs.blocked.length" class="ml-1 tabular-nums opacity-70">{{ prefs.blocked.length }}</span>
            </button>
        </div>

        <div :id="`${titleId}-panel`" class="min-h-0 flex-1 overflow-y-auto overscroll-contain px-[var(--gadget-card-pad-x)] py-1" role="tabpanel" :aria-labelledby="`${titleId}-tab-${tab}`">
            <!-- 설정 -->
            <template v-if="tab === 'settings'">
                <div class="flex items-center gap-3 border-b border-hairline py-3">
                    <div class="min-w-0 flex-1">
                        <p class="m-0 text-sm font-semibold">{{ t('stock.chatPrefFont') }}</p>
                        <p class="m-0 mt-0.5 text-xs text-muted-color">{{ t('stock.chatPrefFontHint') }}</p>
                    </div>
                    <div class="flex shrink-0 items-center gap-1" role="group" :aria-label="t('stock.chatPrefFont')">
                        <button type="button" :class="STEP_BTN" :disabled="prefs.fontStep <= UtilStockChatPrefs.FONT_MIN" :aria-label="t('stock.chatPrefFontDown')" data-testid="stock-chat-font-down" @click="stepFont(-1)">A−</button>
                        <span class="w-6 text-center text-sm font-bold tabular-nums" aria-live="polite" data-testid="stock-chat-font-step">{{ prefs.fontStep }}</span>
                        <button type="button" :class="STEP_BTN" :disabled="prefs.fontStep >= UtilStockChatPrefs.FONT_MAX" :aria-label="t('stock.chatPrefFontUp')" data-testid="stock-chat-font-up" @click="stepFont(1)">A+</button>
                    </div>
                </div>
                <label v-for="row in SWITCHES" :key="row" class="flex cursor-pointer items-center gap-3 border-b border-hairline py-3 last:border-b-0">
                    <span class="min-w-0 flex-1">
                        <span class="block text-sm font-semibold">{{ t(`stock.chatPref.${row}`) }}</span>
                        <span class="mt-0.5 block text-xs text-muted-color">{{ t(`stock.chatPrefHint.${row}`) }}</span>
                    </span>
                    <ToggleSwitch :model-value="prefs[row]" :data-testid="`stock-chat-pref-${row}`" @update:model-value="onSwitch(row, $event)" />
                </label>
            </template>

            <!-- 북마크 -->
            <template v-else-if="tab === 'bookmarks'">
                <p v-if="!prefs.bookmarks.length" class="m-0 py-8 text-center text-[0.8125rem] text-muted-color">{{ t('stock.chatBookmarksEmpty') }}</p>
                <ul v-else class="m-0 list-none p-0">
                    <li v-for="b in prefs.bookmarks" :key="b.id" class="flex items-start gap-2 border-b border-hairline py-2.5 last:border-b-0" data-testid="stock-chat-bookmark">
                        <div class="min-w-0 flex-1">
                            <p class="m-0 flex items-center gap-1.5 text-xs">
                                <span class="truncate font-bold">{{ b.name }}</span>
                                <time :datetime="b.createdAt" class="shrink-0 text-muted-color">{{ time.ago(b.createdAt, now) }}</time>
                            </p>
                            <p class="m-0 mt-0.5 text-[0.8125rem] leading-[1.45] [overflow-wrap:anywhere]"><EmoticonText :text="b.text || t('stock.chatImageAlt')" /></p>
                        </div>
                        <button type="button" :class="ICON_BTN" :aria-label="t('stock.chatBookmarkRemove')" :title="t('stock.chatBookmarkRemove')" @click="removeBookmark(b.id)">
                            <i class="pi pi-trash text-xs" aria-hidden="true" />
                        </button>
                    </li>
                </ul>
            </template>

            <!-- 차단 -->
            <template v-else-if="tab === 'blocked'">
                <p class="m-0 pt-2 text-xs text-muted-color">{{ t('stock.chatBlockedHint') }}</p>
                <p v-if="!prefs.blocked.length" class="m-0 py-8 text-center text-[0.8125rem] text-muted-color">{{ t('stock.chatBlockedEmpty') }}</p>
                <ul v-else class="m-0 list-none p-0">
                    <li v-for="b in prefs.blocked" :key="b.key" class="flex items-center gap-2 border-b border-hairline py-2 last:border-b-0" data-testid="stock-chat-blocked">
                        <span class="min-w-0 flex-1 truncate text-sm font-semibold">{{ b.label }}</span>
                        <Button type="button" :label="t('stock.chatUnblock')" size="small" severity="secondary" variant="outlined" @click="unblock(b.key)" />
                    </li>
                </ul>
            </template>

            <!-- 단축키 -->
            <dl v-else class="m-0 py-1">
                <div v-for="k in KEYS" :key="k.key" class="flex items-center gap-3 border-b border-hairline py-2.5 last:border-b-0">
                    <dt class="w-20 shrink-0">
                        <kbd class="rounded border border-hairline-strong bg-surface-50 px-1.5 py-0.5 font-mono text-xs font-semibold dark:bg-surface-800">{{ k.label }}</kbd>
                    </dt>
                    <dd class="m-0 text-[0.8125rem]">{{ t(`stock.chatKey.${k.key}`) }}</dd>
                </div>
            </dl>
        </div>
    </div>
</template>

<script setup lang="ts">
import type { StockChatSettingsTab } from '~/composables/stock/useStockChat.types';
import type { StockChatPrefs } from '~/utils/util-stock-chat-prefs';
import UtilStockChatPrefs from '~/utils/util-stock-chat-prefs';

interface Props {
    /** 「n분 전」 기준 시각(ms) */
    now?: number;
}
withDefaults(defineProps<Props>(), { now: () => Date.now() });

const tab = defineModel<StockChatSettingsTab>('tab', { default: 'settings' });
const emit = defineEmits<{ close: [] }>();

const { t } = useI18n();
const time = useDisplayTime();
const titleId = useId();
const { prefs, set, stepFont, unblock, removeBookmark } = useStockChatPrefs();

const TABS: StockChatSettingsTab[] = ['settings', 'bookmarks', 'blocked', 'keys'];
const SWITCHES = ['breakingToast', 'stickerFx', 'mentionSound', 'membersOnly', 'stockLink', 'profanity'] as const satisfies ReadonlyArray<keyof StockChatPrefs>;
const KEYS = [
    { key: 'focus', label: '/' },
    { key: 'escape', label: 'Esc' },
    { key: 'bottom', label: 'G G' },
    { key: 'menu', label: '↑ / ↓' },
    { key: 'pick', label: 'Tab' },
    { key: 'help', label: '?' },
] as const;
const STEP_BTN =
    'grid h-8 min-w-9 cursor-pointer place-items-center rounded-lg border border-hairline-strong px-2 text-xs font-bold hover:bg-surface-100 focus-visible:outline-2 focus-visible:outline-primary disabled:cursor-default disabled:opacity-40 dark:hover:bg-surface-800';
const ICON_BTN = 'grid size-8 shrink-0 cursor-pointer place-items-center rounded-md text-muted-color hover:bg-surface-100 hover:text-color focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800';

function onSwitch(row: (typeof SWITCHES)[number], value: boolean): void {
    set(row, value);
}

const closeRef = ref<HTMLButtonElement | null>(null);
onMounted(() => closeRef.value?.focus());
</script>
