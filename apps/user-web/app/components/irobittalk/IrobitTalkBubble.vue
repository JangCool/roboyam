<template>
    <!--
        한 줄 토크 질문 글의 본문 자리(irobit-talk-contract 「게시판 글·목록」, 시안 final-flow-irobit-asks.png ③) — 왼쪽 로봇 아바타(사이트 로고 로봇) + 옅은 주황 말풍선 안에 본문(슬롯 — 글 화면의 본문 그대로),
        말풍선 아래 작은 안내 「※ 사람·정당 찬반보다 「내 경험」을 나눠요.」. 질문 글이 아니면(`on` 끔) 슬롯만 그대로 그린다.
    -->
    <div v-if="on" class="flex items-start gap-3 py-5" data-testid="irobit-talk-bubble">
        <span class="grid size-11 shrink-0 place-items-center rounded-full bg-surface-100 dark:bg-surface-800" aria-hidden="true">
            <img :src="UtilIrobitTalk.ROBOT_URL" alt="" class="site-logo-light h-6 w-7 object-contain" />
            <img :src="UtilIrobitTalk.ROBOT_DARK_URL" alt="" class="site-logo-dark h-6 w-7 object-contain" />
        </span>
        <div class="min-w-0 flex-1">
            <div class="irobit-talk-bubble rounded-2xl rounded-tl-sm px-4 py-3 text-color">
                <slot />
            </div>
            <p class="m-0 mt-2 text-xs text-muted-color">{{ t('irobitTalk.rule') }}</p>
        </div>
    </div>
    <slot v-else />
</template>

<script setup lang="ts">
import UtilIrobitTalk from '~/utils/util-irobit-talk';

interface Props {
    /** 한 줄 토크 질문 글인가 — 끄면 슬롯만 */
    on?: boolean;
}

withDefaults(defineProps<Props>(), { on: false });

const { t } = useI18n();
</script>

<style scoped>
/* 옅은 주황 말풍선 — 다크는 조금 진하게. 안의 본문은 글 화면의 위아래 여백(py-5)을 뺀다 */
.irobit-talk-bubble {
    background: color-mix(in srgb, #d97706 10%, transparent);
}
:global([data-color-scheme='dark']) .irobit-talk-bubble {
    background: color-mix(in srgb, #d97706 18%, transparent);
}
.irobit-talk-bubble :deep([data-testid='post-body']) {
    padding-block: 0;
}
</style>
