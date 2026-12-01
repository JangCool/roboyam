<template>
    <!--
        「/」 넣기 메뉴의 목록(계약 editor-quick-insert) — 위치·열고 닫기·키보드(↑↓·Enter·Esc)는 `RichEditor` 가 맡고, 이 부품은 목록만 그린다.
        데스크톱: 커서 아래 작은 세로 목록(머리 줄 + 항목). 모바일: 키보드 위 가로 큰 단추 줄.
        초점은 에디터에 그대로 둔다 — 단추는 mousedown 을 막고, 에디터가 `aria-activedescendant` 로 고른 항목을 알린다.
    -->
    <div :class="mobile ? 'px-2.5 pt-2 pb-2.5' : 'w-64 p-1.5'" data-testid="rich-slash-menu">
        <p class="m-0 text-[0.6875rem] text-muted-color" :class="mobile ? 'mb-1.5 ml-1' : 'px-2 pt-1 pb-1.5'">
            {{ query ? t('richEditor.quick.filtered', { query }) : mobile ? t('richEditor.quick.mobileHint') : t('richEditor.quick.hint') }}
        </p>
        <div
            :id="listId"
            role="listbox"
            :aria-label="t('richEditor.quick.label')"
            :aria-orientation="mobile ? 'horizontal' : 'vertical'"
            :class="mobile ? 'no-scrollbar flex gap-2 overflow-x-auto' : 'flex flex-col gap-0.5'"
        >
            <button
                v-for="(item, index) in items"
                :id="optionId(item.key)"
                :key="item.key"
                type="button"
                role="option"
                tabindex="-1"
                :aria-selected="index === active"
                :class="mobile ? mobileClass(index === active) : desktopClass(index === active)"
                :data-testid="`rich-slash-${item.key}`"
                @mousedown.prevent
                @mouseenter="emit('hover', index)"
                @click="emit('pick', item.key)"
            >
                <template v-if="mobile">
                    <i :class="item.icon" class="text-lg" aria-hidden="true" />
                    <span class="text-xs leading-none">{{ item.label }}</span>
                </template>
                <template v-else>
                    <i :class="item.icon" class="w-4 text-center text-sm" aria-hidden="true" />
                    <span class="min-w-0 flex-1 truncate">{{ item.label }}</span>
                    <span v-if="item.hint" class="shrink-0 text-[0.6875rem] text-muted-color">{{ item.hint }}</span>
                </template>
            </button>
        </div>
        <p v-if="items.length === 0" class="m-0 px-2 py-2 text-xs text-muted-color" role="status">{{ t('richEditor.quick.empty') }}</p>
    </div>
</template>

<script setup lang="ts">
import type { RichQuickItemKey } from '#layers/rich-editor/utils/util-rich-quick';
import type { RichSlashMenuItem } from '#layers/rich-editor/components/RichEditorSlashMenu.types';

interface Props {
    /** 목록 요소 id — 에디터의 `aria-controls` */
    listId: string;
    items: RichSlashMenuItem[];
    /** 키보드로 고른 항목 차례 */
    active?: number;
    /** 「/」 뒤에 친 거르기 글자 */
    query?: string;
    /** 모바일(키보드 위 가로 줄) */
    mobile?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
    active: 0,
    query: '',
    mobile: false,
});

const emit = defineEmits<{
    pick: [key: RichQuickItemKey];
    hover: [index: number];
}>();

const { t } = useI18n();

function optionId(key: RichQuickItemKey): string {
    return `${props.listId}-${key}`;
}

function desktopClass(on: boolean): string {
    return [
        'flex h-9 w-full items-center gap-2.5 rounded-md border-0 px-2.5 text-left text-sm',
        on ? 'bg-primary-50 text-primary dark:bg-primary-950/60' : 'bg-transparent text-color hover:bg-surface-100 dark:hover:bg-surface-800',
    ].join(' ');
}

function mobileClass(on: boolean): string {
    return [
        'flex size-16 shrink-0 flex-col items-center justify-center gap-1.5 rounded-xl border',
        on ? 'border-primary bg-primary-50 text-primary dark:bg-primary-950/60' : 'border-surface bg-surface-50 text-color dark:bg-surface-800',
    ].join(' ');
}
</script>
