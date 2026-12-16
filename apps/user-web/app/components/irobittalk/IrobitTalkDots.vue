<template>
    <!--
        한 줄 토크 넘기기 점(irobit-talk-contract 「넘기기」, 사용자 2026-12-16 시안 C) — 주제마다 점 하나, 지금 것은 길쭉한 주황(16px), 나머지 6px 회색.
        누르면 그 주제로(`pick` — 몇 번째인지). 누르는 영역은 보이지 않게 넓힌다. 홈 가젯(`GadgetIrobitTalk`)이 모바일은 답하기 칸 아래, PC 격자는 게시판 뱃지 줄 오른쪽에 둔다.
    -->
    <div class="flex items-center justify-center gap-1.5" role="group" :aria-label="t('irobitTalk.topics')" data-testid="home-irobit-talk-dots">
        <button
            v-for="(topic, i) in topics"
            :key="topic.key"
            type="button"
            class="talk-dot relative h-1.5 cursor-pointer rounded-full transition-[width,background-color] duration-200 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-amber-600"
            :class="i === index ? 'w-4 bg-[#d97706]' : 'w-1.5 bg-surface-300 hover:bg-surface-400 dark:bg-surface-600 dark:hover:bg-surface-500'"
            :aria-label="t(`irobitTalk.topic.${topic.key}`)"
            :aria-current="i === index ? 'true' : undefined"
            :data-testid="`home-irobit-talk-dot-${topic.key}`"
            @click="emit('pick', i)"
        />
    </div>
</template>

<script setup lang="ts">
import type { IrobitTalkTopic } from '~/composables/gadget/api/useGadgetApi.types';

interface Props {
    /** 질문이 있는 주제들(차례대로) */
    topics: IrobitTalkTopic[];
    /** 지금 주제의 차례(0부터) */
    index: number;
}

defineProps<Props>();
const emit = defineEmits<{ pick: [index: number] }>();

const { t } = useI18n();
</script>

<style scoped>
/* 누르는 영역 — 보이지 않게 넓힌다(6px → 약 28px), 옆 점과 겹치지 않게 좌우는 간격의 절반만 */
.talk-dot::before {
    content: '';
    position: absolute;
    inset: -11px -3px;
}
</style>
