<template>
    <!--
        IROBIT 한 줄 토크 주제 칩(커뮤니티 · AI·로봇 · 주식) — 주황 `#d97706` 은 주제 칩과 경고에만 쓴다(irobit-talk-contract 「이름·모양」).
        `soft` 면 옅은 주황 바탕 + 주황 글자(후보 줄), 아니면 주황 바탕 + 흰 글자(지금 걸린 질문 칸). 주제가 없으면(회원 제안) 「주제 없음」 회색.
    -->
    <span
        class="inline-flex shrink-0 items-center justify-center rounded px-1.5 py-0.5 text-[11px] leading-none font-semibold whitespace-nowrap"
        :class="topic ? (soft ? 'bg-[#d97706]/12 text-[#b45309] dark:bg-[#d97706]/20 dark:text-[#fbbf24]' : 'bg-[#d97706] text-white') : 'bg-surface-100 text-muted-color dark:bg-surface-800'"
    >
        <span class="chip-label">{{ topic ? t(`irobitTalk.topic.${topic}`) : t('irobitTalk.noTopic') }}</span>
    </span>
</template>

<script setup lang="ts">
import type { IrobitTalkTopic } from '~/composables/content/api/useIrobitTalkApi.types';

interface Props {
    topic: IrobitTalkTopic | null;
    soft?: boolean;
}

withDefaults(defineProps<Props>(), { soft: false });

const { t } = useI18n();
</script>
