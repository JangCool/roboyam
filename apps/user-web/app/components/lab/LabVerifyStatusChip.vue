<template>
    <!--
        질문·답변 상태 칩(시안 `design/maker-area-mockup` ②) — 미해결(빨강 테두리) · 해결됨(초록 테두리), 색은 가젯 「질문·답변」과 같다(`UtilLab.STATUS_CHIP`). 글자가 늘 있다(색만으로 가르지 않는다).
        질문·답변 글 줄(제목 앞 — `PostRowTitle`, 서버 `PostRow.qa`)이 쓴다(글 보기 머리는 칩이 아니라 「말머리 · 미해결」 글자). `inline` 이면 제목 앞 한 줄 안(오른쪽 여백·기준선 맞춤). 세로 맞춤 components.md 2-4.
    -->
    <span
        class="inline-flex shrink-0 items-center justify-center whitespace-nowrap rounded border px-1.5 py-[3px] text-[0.6875rem] font-semibold leading-none"
        :class="[UtilLab.STATUS_CHIP[status], inline ? 'mr-1 align-[1px]' : '']"
        :data-verify="status"
        data-testid="lab-verify-status"
    >
        <span class="sr-only">{{ t('lab.verifyStatusLabel') }}: </span>
        <span class="chip-label">{{ t(`lab.verifyStatus.${status}`) }}</span>
    </span>
</template>

<script setup lang="ts">
import type { QaStatus } from '~/composables/board/api/usePostApi.types';
import UtilLab from '~/utils/util-lab';

interface Props {
    status: QaStatus;
    /** 제목 앞 한 줄 안에 붙인다 */
    inline?: boolean;
}

withDefaults(defineProps<Props>(), { inline: false });

const { t } = useI18n();
</script>
