<template>
    <!--
        게시판 위 개척자 띠(pioneer-history-contract 규칙 11·13, 시안 16 · 03) — 「🚩 이 게시판의 개척자」 + 자리 주인(아바타 · 이름 · 깃발, 확정 대기는 「확정 대기」, 전설이 된 개척자는 유령) + 남은 자리.
        제목·「연혁 ›」을 누르면 이 게시판 역사관(`/history?board={slug}`). 비공개 프로필 회원은 「비공개 개척자」(깃발은 보인다).
        자리 주인도 남은 자리도 없으면 그리지 않는다(부모가 `enabled`·`boardEligible` 을 본다).
    -->
    <section class="flex flex-wrap items-center gap-x-4 gap-y-2 text-sm" :aria-label="t('pioneer.bandTitle')" data-testid="pioneer-band">
        <NuxtLink :to="historyTo" class="inline-flex shrink-0 items-center gap-1.5 font-semibold hover:underline focus-visible:outline-2 focus-visible:outline-primary" data-testid="pioneer-band-title">
            <TablerIcon name="flag" class="size-4" :class="UtilPioneer.FLAG_CLASS" />
            {{ t('pioneer.bandTitle') }}
        </NuxtLink>
        <ul class="m-0 flex min-w-0 flex-1 list-none flex-wrap items-center gap-x-4 gap-y-2 p-0">
            <li v-for="holder in holders" :key="holder.rank" class="inline-flex min-w-0 items-center gap-1.5" :data-pioneer-status="holder.status">
                <PioneerMemberChip :member="holder.member" :rank="holder.status === 'DEAD' ? null : holder.rank" :first="holder.first" :board-name="boardName" where="band" link dead-label size="2xs" />
                <span v-if="holder.status === 'PENDING'" class="shrink-0 text-xs text-muted-color">{{ t('pioneer.pending') }}</span>
            </li>
            <!-- 남은 자리 — 점선 동그라미에 다음 순위 + 「남은 자리 n」 -->
            <li v-if="pioneers.openSlots > 0" class="inline-flex items-center gap-1.5 text-xs" data-testid="pioneer-band-open">
                <span class="grid size-5 place-items-center rounded-full border border-dashed border-amber-500 text-[0.625rem] font-bold leading-none text-amber-600 dark:border-[#fbbf24] dark:text-[#fbbf24]" aria-hidden="true">{{ nextRank }}</span>
                <span class="font-semibold text-amber-700 dark:text-amber-300">{{ t('pioneer.openSlots', { n: pioneers.openSlots }) }}</span>
                <span class="text-muted-color max-sm:hidden">{{ t('pioneer.openSlotsHint', { ordinal: UtilPioneerMessages.ordinal(t, nextRank) }) }}</span>
            </li>
        </ul>
        <NuxtLink :to="historyTo" class="ml-auto shrink-0 text-xs text-muted-color hover:text-color hover:underline focus-visible:outline-2 focus-visible:outline-primary" data-testid="pioneer-band-history">
            {{ t('pioneer.bandHistory') }} ›
        </NuxtLink>
    </section>
</template>

<script setup lang="ts">
import type { BoardPioneers } from '~/composables/pioneer/api/usePioneerApi.types';
import UtilPioneer from '~/utils/util-pioneer';
import UtilPioneerMessages from '~/utils/util-pioneer-messages';

interface Props {
    pioneers: BoardPioneers;
    slug: string;
    /** 깃발 툴팁의 게시판 이름 */
    boardName?: string | null;
}

const props = withDefaults(defineProps<Props>(), { boardName: null });

const { t } = useI18n();
const historyTo = computed(() => UtilPioneer.historyLink(props.slug));
/** 순위 차례 */
const holders = computed(() => [...props.pioneers.holders].sort((a, b) => a.rank - b.rank));
/** 다음에 오는 순위 — 자리 주인 수 + 1 */
const nextRank = computed(() => props.pioneers.holders.length + 1);
</script>
