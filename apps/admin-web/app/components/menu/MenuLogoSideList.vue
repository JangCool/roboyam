<template>
    <!--
        「로고 옆 메뉴」 순서 목록(공개 사이트 메뉴 › 트리 위, SIDE 그룹 — menu-logo-side-contract) — 항목 편집 창에서 「로고 옆에 두기」를 켠 최상위 항목을 로고 옆 줄의 차례대로 보인다.
        줄마다 앞으로·뒤로 옮기기와 빼기(「로고 옆에 두기」 끄기). 바꾼 차례는 트리 초안에 들어가 트리와 함께 저장된다(따로 저장 단추 없음). 순서는 트리 차례와 따로다.
        켠 항목이 없으면 켜는 방법 한 줄만.
    -->
    <section class="flex flex-col gap-1.5 rounded-lg border border-(--line) px-3 py-2.5" :aria-labelledby="titleId" data-testid="menu-logo-side">
        <div class="flex flex-wrap items-center gap-x-2 gap-y-1">
            <h3 :id="titleId" class="m-0 text-[13px] font-semibold">{{ t('menuConfig.logoSideTitle') }}</h3>
            <span class="text-[11px] tabular-nums text-muted-color">{{ items.length }}/{{ max }}</span>
        </div>
        <p v-if="!items.length" class="m-0 text-xs text-muted-color">{{ t('menuConfig.logoSideEmpty') }}</p>
        <template v-else>
            <ol class="m-0 flex list-none flex-col gap-1 p-0">
                <li v-for="(item, index) in items" :key="item.key" class="flex min-w-0 items-center gap-2 rounded-md bg-surface-50 px-2 py-1 dark:bg-surface-900">
                    <span class="w-4 shrink-0 text-right text-[11px] tabular-nums text-muted-color">{{ index + 1 }}</span>
                    <span class="min-w-0 flex-1 truncate text-[13px]">{{ item.name }}</span>
                    <div v-if="!readonly" class="flex shrink-0 items-center gap-0.5">
                        <Button type="button" icon="pi pi-arrow-up" size="small" severity="secondary" variant="text" rounded :disabled="index === 0" :aria-label="t('menuConfig.logoSideUp', { name: item.name })" v-tooltip.top="t('menuConfig.logoSideUp', { name: item.name })" @click="emit('move', item.key, -1)" />
                        <Button
                            type="button"
                            icon="pi pi-arrow-down"
                            size="small"
                            severity="secondary"
                            variant="text"
                            rounded
                            :disabled="index === items.length - 1"
                            :aria-label="t('menuConfig.logoSideDown', { name: item.name })"
                            v-tooltip.top="t('menuConfig.logoSideDown', { name: item.name })"
                            @click="emit('move', item.key, 1)"
                        />
                        <Button type="button" icon="pi pi-times" size="small" severity="secondary" variant="text" rounded :aria-label="t('menuConfig.logoSideRemove', { name: item.name })" v-tooltip.top="t('menuConfig.logoSideRemove', { name: item.name })" @click="emit('remove', item.key)" />
                    </div>
                </li>
            </ol>
            <p class="m-0 text-[11px] text-muted-color">{{ t('menuConfig.logoSideNote') }}</p>
        </template>
    </section>
</template>

<script setup lang="ts">
import UtilMenu from '~/utils/util-menu';

interface Props {
    /** 로고 옆 줄의 차례대로 놓인 항목(화면 열쇠 · 보일 이름) */
    items: { key: string; name: string }[];
    /** 읽기 전용 — 옮기기·빼기 단추를 그리지 않는다 */
    readonly?: boolean;
}

withDefaults(defineProps<Props>(), { readonly: false });
const emit = defineEmits<{ (e: 'move', key: string, delta: -1 | 1): void; (e: 'remove', key: string): void }>();

const { t } = useI18n();
const titleId = useId();
const max = UtilMenu.LIMITS.logoSideMax;
</script>
