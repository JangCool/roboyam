<template>
    <!--
        말머리 — 모양(mobile-nav-prefix-style-contract 1절)은 위에서 건 값(`providePrefixStyle` — 게시판 목록·소모임 글 목록) 또는 섞인 목록 기본값(`usePrefixStyle`), `mode` 를 주면 그것.
          · TEXT  칩 없이 12px 글자 — 운영자가 고른 색이면 그 색 글자, 「자동」·운영진 전용은 회색. 이어진 글자 사이 「|」·제목 앞이면 뒤에 「|」는 `main.css` `.prefix-text`
          · MUTED 회색 칩(옅은 바탕 + 가는 테두리 + 흐린 글자) — 지정 색은 무시
          · COLOR 색상 칩 — 운영자가 고른 표시색이 있으면 그 색, 없으면 id 로 정한 색, 운영진 전용은 회색
          · OUTLINE 테두리 칩(바탕 없음) — 운영자가 고른 색 글자 + 같은 색 옅은 테두리, 「자동」·운영진 전용은 회색. 게시판 설정 값이 아니라 `mode` 로만(글 목록 가젯 `prefixShape: OUTLINE`)
        한 줄 토크 질문 글의 말머리(공통 키 `IROBIT_TALK` — irobit-talk-contract)는 모양과 관계없이 주황: 글자·테두리 모양은 주황 글자(다크 amber-400), 칩 모양은 주황 바탕 + 흰 글자.
        칩 글자 세로 맞춤은 components.md 2-4
    -->
    <span v-if="style === 'TEXT'" class="prefix-text text-xs font-normal" :class="talk ? UtilIrobitTalk.TEXT_CLASS : textStyle ? '' : 'text-muted-color'" :style="textStyle" :data-inline="inline ? '' : undefined" data-prefix-style="TEXT">{{ prefix.name }}</span>
    <span
        v-else-if="style === 'OUTLINE'"
        class="inline-flex items-center justify-center whitespace-nowrap rounded border px-1.5 py-[3px] text-[0.6875rem] font-semibold leading-none"
        :class="talk ? UtilIrobitTalk.TEXT_CLASS : textStyle ? '' : 'text-muted-color'"
        :style="{ ...textStyle, borderColor: 'color-mix(in srgb, currentColor 45%, transparent)' }"
        data-prefix-style="OUTLINE"
    >
        <span class="chip-label">{{ prefix.name }}</span>
    </span>
    <span
        v-else-if="talk"
        class="inline-flex items-center justify-center rounded bg-[#d97706] px-1.5 py-1 text-[0.6875rem] font-semibold leading-none text-white"
        :data-prefix-style="style"
        data-irobit-talk
    >
        <span class="chip-label">{{ prefix.name }}</span>
    </span>
    <span
        v-else-if="style === 'MUTED'"
        class="inline-flex items-center justify-center rounded border border-surface bg-surface-50 px-1.5 py-[3px] text-[0.6875rem] font-semibold leading-none text-muted-color dark:bg-surface-900"
        data-prefix-style="MUTED"
    >
        <span class="chip-label">{{ prefix.name }}</span>
    </span>
    <span
        v-else
        class="inline-flex items-center justify-center rounded px-1.5 py-1 text-[0.6875rem] font-semibold leading-none"
        :class="tagStyle ? '' : UtilBoard.tagClass(UtilBoard.prefixTone(prefix))"
        :style="tagStyle"
        data-prefix-style="COLOR"
    >
        <span class="chip-label">{{ prefix.name }}</span>
    </span>
</template>

<script setup lang="ts">
import type { PostPrefixStyle } from '~/composables/board/api/useBoardApi.types';
import type { PostPrefixRef } from '~/composables/board/api/usePostApi.types';
import UtilBoard from '~/utils/util-board';
import UtilIrobitTalk from '~/utils/util-irobit-talk';

interface Props {
    prefix: PostPrefixRef;
    /** 제목 앞 한 줄 안(칩 위치 `BEFORE`·한 줄짜리 자리) — 글자 모양이면 뒤에 「|」 */
    inline?: boolean;
    /** 모양을 직접 정한다(글 보기 머리 — 게시판 정보의 `prefixStyle`, 글 목록 가젯 테두리 칩 `OUTLINE`). 없으면 위에서 건 값·섞인 목록 기본값 */
    mode?: PostPrefixStyle | 'OUTLINE' | null;
}

const props = withDefaults(defineProps<Props>(), { inline: false, mode: null });

const contextStyle = usePrefixStyle();
const style = computed<PostPrefixStyle | 'OUTLINE'>(() => props.mode ?? contextStyle.value);
const tagStyle = computed(() => UtilBoard.tagStyle(props.prefix.color, props.prefix.staffOnly));
/** 한 줄 토크 질문 글의 말머리 — 주황(지정 색·운영진 회색보다 먼저) */
const talk = computed(() => UtilIrobitTalk.isTalk(props.prefix));
const textStyle = computed(() => (talk.value ? undefined : UtilBoard.prefixTextStyle(props.prefix.color, props.prefix.staffOnly)));
</script>
