<template>
    <!--
        한 줄 토크 질문 글의 본문 자리(irobit-talk-contract 「게시판 글·목록」, 시안 final-flow-irobit-asks.png ③) — 왼쪽 로봇 아바타(사이트 로고 로봇) + 옅은 주황 말풍선 안에 본문(슬롯 — 글 화면의 본문 그대로),
        말풍선 아래 작은 안내 「※ 사람·정당 찬반보다 「내 경험」을 나눠요.」. 질문 글이 아니면(`on` 끔) 슬롯만 그대로 그린다.
        `compact`(홈 위 한 줄 토크 시트 — 시안 talk-sheet v2 A′): 아바타를 작게(36px, 옅은 주황 바탕) · 말풍선에 주황 테두리 · 위아래 여백과 아래 안내 줄은 뺀다.
    -->
    <div v-if="on" class="flex items-start" :class="compact ? 'gap-2.5' : 'gap-3 py-5'" data-testid="irobit-talk-bubble">
        <span
            class="grid shrink-0 place-items-center"
            :class="compact ? 'irobit-talk-bot size-9 rounded-xl' : 'size-11 rounded-full bg-surface-100 dark:bg-surface-800'"
            aria-hidden="true"
        >
            <img :src="UtilIrobitTalk.ROBOT_URL" alt="" class="site-logo-light object-contain" :class="compact ? 'h-5 w-6' : 'h-6 w-7'" />
            <img :src="UtilIrobitTalk.ROBOT_DARK_URL" alt="" class="site-logo-dark object-contain" :class="compact ? 'h-5 w-6' : 'h-6 w-7'" />
        </span>
        <div class="min-w-0 flex-1">
            <div class="irobit-talk-bubble text-color" :class="compact ? 'irobit-talk-bubble--line rounded-2xl rounded-tl-[4px] border px-3 pb-2.5 pt-2' : 'rounded-2xl rounded-tl-sm px-4 py-3'">
                <slot />
            </div>
            <p v-if="!compact" class="m-0 mt-2 text-xs text-muted-color">{{ t('irobitTalk.rule') }}</p>
        </div>
    </div>
    <slot v-else />
</template>

<script setup lang="ts">
import UtilIrobitTalk from '~/utils/util-irobit-talk';

interface Props {
    /** 한 줄 토크 질문 글인가 — 끄면 슬롯만 */
    on?: boolean;
    /** 작은 모양(홈 위 시트) — 작은 아바타 · 테두리 말풍선 · 아래 안내 없음 */
    compact?: boolean;
}

withDefaults(defineProps<Props>(), { on: false, compact: false });

const { t } = useI18n();
</script>

<style scoped>
/* 옅은 주황 말풍선 — 다크는 조금 진하게. 안의 본문은 글 화면의 위아래 여백(py-5)을 뺀다 */
.irobit-talk-bubble {
    background: color-mix(in srgb, #d97706 10%, transparent);
}
html[data-color-scheme='dark'] .irobit-talk-bubble {
    background: color-mix(in srgb, #d97706 18%, transparent);
}
.irobit-talk-bubble :deep([data-testid='post-body']) {
    padding-block: 0;
}
/* 작은 모양 — 바탕을 더 옅게 + 주황 테두리, 로봇 아바타는 옅은 주황 바탕. 다크는 `html[...]` 앞마디로(scoped 의 `:global(…) .x` 는 뒤 선택자를 버린다) */
.irobit-talk-bubble--line {
    background: color-mix(in srgb, #d97706 7%, transparent);
    border-color: color-mix(in srgb, #d97706 30%, transparent);
}
html[data-color-scheme='dark'] .irobit-talk-bubble--line {
    background: color-mix(in srgb, #d97706 14%, transparent);
    border-color: color-mix(in srgb, #d97706 40%, transparent);
}
.irobit-talk-bot {
    background: color-mix(in srgb, #d97706 12%, transparent);
}
</style>
