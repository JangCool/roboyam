<template>
    <!-- 주소로 핫딜 쓰기 초안 상태 알약(만드는 중 · 검수 대기 · 게시됨 · 실패 · 버림) — 목록 줄과 서랍 요약이 같이 쓴다 -->
    <Tag :value="t(`hotdealDraft.status.${status}`)" :icon="STYLE[status].icon" :severity="STYLE[status].severity" class="text-[11px]!" />
</template>

<script setup lang="ts">
import type { UrlDraftStatus } from '~/composables/hotdeal/api/useHotdealUrlDraftApi.types';

interface Props {
    status: UrlDraftStatus;
}

withDefaults(defineProps<Props>(), {});

const { t } = useI18n();

const STYLE: Record<UrlDraftStatus, { icon: string; severity: 'secondary' | 'warn' | 'success' | 'danger' }> = {
    GENERATING: { icon: 'pi pi-spin pi-spinner', severity: 'secondary' },
    PENDING: { icon: 'pi pi-eye', severity: 'warn' },
    PUBLISHED: { icon: 'pi pi-check', severity: 'success' },
    FAILED: { icon: 'pi pi-exclamation-circle', severity: 'danger' },
    DISCARDED: { icon: 'pi pi-trash', severity: 'secondary' },
};
</script>
