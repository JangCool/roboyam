<template>
    <!--
        메뉴 항목 「아이콘」 칸 — 이름 앞 점(●) 대신 공개 메뉴에 그릴 선 아이콘(사용자 2026-12-08 「멘탈회복센터는 하트비트」).
        [없음] + 정해진 Tabler 선 아이콘(`MENU_ICONS` — 서버 `MenuItemIcons` 와 같은 목록)을 한 줄 단추로. 색은 공개 메뉴에서 점과 같은 색(게시판 표시색 · 점 색)이고 여기서는 글자색으로 보인다.
    -->
    <div class="flex flex-col gap-1.5">
        <span :id="`${idBase}-label`" class="text-sm font-medium">{{ t('menuConfig.field.icon') }}</span>
        <div role="radiogroup" :aria-labelledby="`${idBase}-label`" class="flex flex-wrap items-center gap-1.5" data-testid="menu-icon-field">
            <button
                type="button"
                role="radio"
                :aria-checked="model === null"
                class="h-8 rounded-md border px-2.5 text-xs transition-colors focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                :class="model === null ? 'border-primary bg-primary/10 font-semibold text-primary' : 'border-(--line) text-muted-color hover:text-color'"
                data-testid="menu-icon-none"
                @click="model = null"
            >
                {{ t('menuConfig.iconNone') }}
            </button>
            <button
                v-for="name in MENU_ICONS"
                :key="name"
                type="button"
                role="radio"
                :aria-checked="model === name"
                :aria-label="t(`menuConfig.icons.${name}`)"
                :title="t(`menuConfig.icons.${name}`)"
                class="grid size-8 place-items-center rounded-md border transition-colors focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-primary"
                :class="model === name ? 'border-primary bg-primary/10 text-primary' : 'border-(--line) text-muted-color hover:text-color'"
                :data-testid="`menu-icon-${name}`"
                @click="model = name"
            >
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="size-4" aria-hidden="true" focusable="false">
                    <path v-for="(d, i) in MENU_ICON_PATHS[name]" :key="i" :d="d" />
                </svg>
            </button>
        </div>
        <p class="m-0 text-xs leading-relaxed" :class="error ? 'text-red-600 dark:text-red-400' : 'text-muted-color'" :role="error ? 'alert' : undefined">
            {{ error || t('menuConfig.iconHelp') }}
        </p>
    </div>
</template>

<script setup lang="ts">
import { MENU_ICON_PATHS, MENU_ICONS, type MenuIconName } from '~/utils/util-menu';

/** 고른 아이콘 — null 이면 점 그대로 */
const model = defineModel<MenuIconName | null>({ required: true });

interface Props {
    /** 서버 칸 오류(`…icon`) */
    error?: string;
}

withDefaults(defineProps<Props>(), { error: '' });

const { t } = useI18n();
const idBase = useId();
</script>
