<template>
    <!-- 한 줄 토크 질문 글의 글쓴이 옆 주황 「공식」 배지(irobit-talk-contract 「게시판 글·목록」) — 게시판 목록 줄·글 보기 머리가 같은 부품을 쓴다. 글자 세로 가운데는 components.md 2-4 -->
    <span class="inline-flex shrink-0 items-center justify-center rounded bg-[#d97706] px-1 py-[3px] text-[0.625rem] font-bold leading-none text-white" data-testid="irobit-talk-official">
        <span class="chip-label">{{ t('irobitTalk.official') }}</span>
    </span>
</template>

<script setup lang="ts">
const { t } = useI18n();
</script>
