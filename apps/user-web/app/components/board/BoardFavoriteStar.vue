<template>
    <!--
        즐겨찾기 ☆ 단추(`docs/features/board-favorites-contract.md`) — 게시판 제목 옆 · 모바일 게시판 격자 칸(게시판과 메뉴 링크 항목 `PATH`). 모양만 그리고, 누르면 `toggle` 을 알린다(담기·빼기·로그인 안내는 부르는 쪽이 `useBoardFavorites().toggle`·`toggleKey`).
        담겨 있으면 채운 노란 별, 아니면 빈 별(흐린 글자색). 칸 안 링크 옆에 놓이므로 누름을 위로 넘기지 않는다.
    -->
    <button
        type="button"
        class="inline-flex shrink-0 cursor-pointer items-center justify-center rounded-full focus-visible:outline-2 focus-visible:outline-primary"
        :class="[size === 'sm' ? 'size-7 text-[0.8125rem]' : 'size-8 text-base', on ? 'text-amber-500 hover:text-amber-600' : 'text-muted-color hover:text-color']"
        :aria-pressed="on ? 'true' : 'false'"
        :aria-label="on ? t('menu.favRemoveLabel', { name }) : t('menu.favAddLabel', { name })"
        data-testid="board-favorite-star"
        @click.stop.prevent="emit('toggle')"
    >
        <i :class="on ? 'pi pi-star-fill' : 'pi pi-star'" aria-hidden="true" />
    </button>
</template>

<script setup lang="ts">
interface Props {
    /** 담겨 있는가 */
    on: boolean;
    /** 항목 이름(게시판·메뉴 링크 항목, 지금 언어) — 화면 읽기용 이름에 쓴다 */
    name: string;
    /** `sm` 격자 칸(28px) · `md` 제목 옆(32px) */
    size?: 'sm' | 'md';
}

withDefaults(defineProps<Props>(), { size: 'md' });

const emit = defineEmits<{ toggle: [] }>();

const { t } = useI18n();
</script>
