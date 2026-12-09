<template>
    <!-- 「채팅에 인용」 단추 — 주식 화면 가젯 공통(사용자 2026-12-09). 아이콘은 말풍선 + 오른쪽 화살표(Tabler message-forward — 「이걸 채팅으로 보낸다」).
         누르면 부르는 쪽이 `quote` 를 받아 채팅 입력 줄에 붙인다. 글 줄 안에 두어도 링크로 번지지 않게 막는다 -->
    <button
        type="button"
        class="grid shrink-0 cursor-pointer place-items-center rounded-md text-muted-color hover:bg-surface-100 hover:text-primary focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800"
        :class="small ? 'size-6' : 'size-7'"
        :aria-label="label ? `${t('stock.chatQuoteToChat')} — ${label}` : t('stock.chatQuoteToChat')"
        :title="t('stock.chatQuoteToChat')"
        @click.stop.prevent="emit('quote')"
    >
        <TablerIcon name="message-forward" :class="small ? 'size-3.5' : 'size-4'" />
    </button>
</template>

<script setup lang="ts">
interface Props {
    /** 화면 읽기 이름에 붙일 대상(글 제목 등) */
    label?: string;
    /** 줄 안에 두는 작은 단추(24px) */
    small?: boolean;
}

withDefaults(defineProps<Props>(), { label: '', small: false });
const emit = defineEmits<{ quote: [] }>();
const { t } = useI18n();
</script>
