<template>
    <!--
        게시판 목록의 한 줄 토크 고정 줄(irobit-talk-contract 「게시판 글·목록」, 시안 final-flow-irobit-asks.png ②) — 공지 아래 옅은 주황 줄 하나.
        [로봇 그림 + 「한 줄 토크」 주황 칩] 제목(한 줄 말줄임) 「답 N」(주황) 「오늘」/날짜, 누르면 그 질문 글. 지금 걸린 질문(목록 응답 `irobitTalk`)만 — 지난 질문은 일반 글 줄.
        전체 공지 목록(`BoardGlobalNoticeList`)이 공지 줄 뒤에 그린다(목록형·카드형·갤러리형 모두).
    -->
    <li class="irobit-talk-pin border-b border-surface" data-testid="board-irobit-talk-pin">
        <NuxtLink :to="`/posts/${encodeURIComponent(pin.postId)}`" class="flex items-center gap-2 px-4 py-2.5 text-sm focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary md:px-3">
            <span class="inline-flex shrink-0 items-center gap-1 rounded bg-[#d97706] py-0.5 pl-1 pr-1.5 text-[11px] font-semibold leading-none text-white">
                <img :src="UtilIrobitTalk.ROBOT_URL" alt="" class="h-3 w-3.5 object-contain" aria-hidden="true" /><span class="chip-label">{{ t('irobitTalk.chip') }}</span>
            </span>
            <span class="min-w-0 flex-1 truncate font-medium hover:underline">{{ pin.title }}</span>
            <span class="shrink-0 text-xs font-bold tabular-nums" :class="UtilIrobitTalk.TEXT_CLASS">{{ t('irobitTalk.answers', { n: pin.commentCount.toLocaleString() }) }}</span>
            <span class="shrink-0 text-xs text-muted-color">{{ dateLabel }}</span>
        </NuxtLink>
    </li>
</template>

<script setup lang="ts">
import UtilTime from '#layers/display-time/utils/util-time';
import type { IrobitTalkPin } from '~/composables/board/api/usePostApi.types';
import UtilIrobitTalk from '~/utils/util-irobit-talk';

interface Props {
    pin: IrobitTalkPin;
}

const props = withDefaults(defineProps<Props>(), {});

const { t } = useI18n();
const time = useDisplayTime();

/** 오늘(서비스 날짜) 올린 질문이면 「오늘」, 아니면 짧은 날짜 */
const dateLabel = computed(() => {
    const day = UtilTime.serviceDayOf(props.pin.createdAt);
    return day !== null && day === UtilTime.serviceDayOf(Date.now()) ? t('irobitTalk.today') : time.value.shortDate(props.pin.createdAt);
});
</script>

<style scoped>
/* 옅은 주황 바탕 — 공지 줄(옅은 주 색상)과 구분, 다크는 조금 진하게 */
.irobit-talk-pin {
    background: color-mix(in srgb, #d97706 8%, transparent);
}
:global([data-color-scheme='dark']) .irobit-talk-pin {
    background: color-mix(in srgb, #d97706 14%, transparent);
}
</style>
