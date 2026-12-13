<template>
    <!--
        빈 게시판의 개척자 모집 안내(pioneer-history-contract 「의도」, 시안 02) — 일반 빈 상태 대신. 「이 게시판의 개척자를 기다려요」 · 처음 글을 쓴 n명에게 칭호 ·
        자리 동그라미(첫 삽 · 두 번째 · 세 번째 — 비었거나 확정 대기 중인 이름) · 혜택 칩 · 확정 조건 한 줄 · [첫 글 쓰고 개척자 되기](쓸 수 있을 때만).
        혜택 숫자(포인트 배수·한 달 강조 횟수)·확정 조건 숫자는 서버가 주면 숫자로, 아니면 숫자 없이.
    -->
    <div class="flex flex-col items-center px-4 py-10 text-center" data-testid="pioneer-recruit-empty">
        <div class="mb-3 grid size-12 place-items-center rounded-full bg-amber-100 dark:bg-amber-400/15" aria-hidden="true">
            <TablerIcon name="flag" class="size-6" :class="UtilPioneer.FLAG_CLASS" />
        </div>
        <p class="m-0 text-base font-bold">{{ t('pioneer.recruitTitle') }}</p>
        <p class="m-0 mt-1.5 text-sm leading-relaxed text-muted-color">
            {{ t('pioneer.recruitLead', { n: pioneers.slots }) }}
            <span class="inline-flex items-center gap-1 font-semibold text-color"><TablerIcon name="flag" class="size-3.5" :class="UtilPioneer.FLAG_CLASS" />{{ t('pioneer.boardPioneerName', { board: boardName }) }}</span>
            {{ t('pioneer.recruitTail') }}
            <br />{{ t('pioneer.recruitForever') }}
        </p>

        <ol class="m-0 mt-5 flex list-none gap-6 p-0 sm:gap-10" :aria-label="t('pioneer.slotsLabel')">
            <li v-for="slot in slotRows" :key="slot.rank" class="flex w-20 flex-col items-center gap-1.5">
                <span
                    class="grid size-10 place-items-center rounded-full text-sm font-bold"
                    :class="slot.holder ? 'bg-amber-100 text-amber-700 dark:bg-amber-400/15 dark:text-amber-300' : 'border border-dashed border-surface-400 text-muted-color dark:border-surface-500'"
                    aria-hidden="true"
                    >{{ slot.rank }}</span
                >
                <b class="text-xs font-semibold">{{ slot.label }}</b>
                <span class="max-w-full truncate text-[0.6875rem] text-muted-color">{{ slot.state }}</span>
            </li>
        </ol>

        <ul class="m-0 mt-5 flex list-none flex-wrap justify-center gap-1.5 p-0">
            <li v-for="benefit in benefits" :key="benefit.key" class="inline-flex items-center gap-1 rounded-full bg-surface-100 px-2.5 py-1 text-xs leading-none dark:bg-surface-800">
                <TablerIcon :name="benefit.icon" class="size-3.5 text-amber-600 dark:text-amber-300" />
                <span class="chip-label">{{ benefit.label }}</span>
            </li>
        </ul>
        <p class="m-0 mt-3 text-xs text-muted-color">{{ UtilPioneerMessages.rule(t, pioneers.minBodyChars, pioneers.holdDays) }}</p>

        <Button v-if="canWrite" type="button" :label="t('pioneer.recruitWrite')" icon="pi pi-pencil" class="mt-4" data-testid="pioneer-recruit-write" @click="emit('write')" />
    </div>
</template>

<script setup lang="ts">
import type { TablerIconName } from '~/components/common/TablerIcon.vue';
import type { BoardPioneers } from '~/composables/pioneer/api/usePioneerApi.types';
import UtilPioneer from '~/utils/util-pioneer';
import UtilPioneerMessages from '~/utils/util-pioneer-messages';

interface Props {
    pioneers: BoardPioneers;
    boardName: string;
    /** 글쓰기 단추를 보이나(쓸 수 있거나 로그인하면 쓸 수 있을 때) */
    canWrite?: boolean;
}

const props = withDefaults(defineProps<Props>(), { canWrite: false });
const emit = defineEmits<{ (e: 'write'): void }>();

const { t } = useI18n();

/** 자리 동그라미 — 설정 자리 수(최대 3칸까지 그린다) */
const slotRows = computed(() => {
    const count = Math.min(Math.max(props.pioneers.slots, 1), 3);
    return Array.from({ length: count }, (_, i) => {
        const rank = i + 1;
        const holder = props.pioneers.holders.find((h) => h.rank === rank) ?? null;
        return {
            rank,
            holder,
            label: rank === 1 ? t('pioneer.slotFirst') : UtilPioneerMessages.ordinal(t, rank),
            state: holder ? UtilPioneerMessages.memberName(t, holder.member, 'band') : t('pioneer.slotEmpty'),
        };
    });
});

/** 혜택 칩 — 영구 깃발 · 포인트 · 내 글 강조 */
const benefits = computed<{ key: string; icon: TablerIconName; label: string }[]>(() => {
    const multiplier = props.pioneers.pointMultiplier ?? null;
    const highlights = props.pioneers.highlightPerMonth ?? null;
    return [
        { key: 'flag', icon: 'flag', label: t('pioneer.benefitFlag') },
        { key: 'point', icon: 'star', label: multiplier ? t('pioneer.benefitPointN', { n: multiplier }) : t('pioneer.benefitPoint') },
        { key: 'highlight', icon: 'sparkles', label: highlights ? t('pioneer.benefitHighlightN', { n: highlights }) : t('pioneer.benefitHighlight') },
    ];
});
</script>
