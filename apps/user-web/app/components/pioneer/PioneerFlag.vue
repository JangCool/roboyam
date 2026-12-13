<template>
    <!--
        개척자 깃발(pioneer-history-contract 규칙 11) — 1번 개척자 `flag-star` 선, 2·3번 `flag` 선, 호박색, 칩·글자 없음. 마우스를 올리면 「자유 게시판 첫 번째 개척자」.
        전설이 된 개척자(`dead` — 탈퇴, 규칙 6): 가볍게 개그로 — 유령 `ghost-2` + (`label` 이면) 「전설이 된 개척자」, 툴팁 「개척하다 장렬히 승천했어요 (탈퇴)」.
        작성자 줄(`PostAuthorLabel`)·게시판 개척자 띠·역사관·내 칭호가 같이 쓴다. 읽는 프로그램은 툴팁과 같은 글을 읽는다.
    -->
    <span
        v-if="dead"
        v-tooltip.top="deadTitle"
        class="inline-flex shrink-0 items-center gap-1 text-slate-500 dark:text-slate-300"
        role="img"
        :aria-label="deadTitle"
        data-pioneer-dead
    >
        <TablerIcon name="ghost-2" :class="iconClass" />
        <span v-if="label" class="text-[0.6875rem] font-medium leading-none" aria-hidden="true">{{ t('pioneer.deadLabel') }}</span>
    </span>
    <span v-else v-tooltip.top="flagTitle" class="inline-flex shrink-0 items-center" :class="UtilPioneer.FLAG_CLASS" role="img" :aria-label="flagTitle" :data-pioneer-rank="rank ?? undefined">
        <TablerIcon :name="UtilPioneer.flagIcon({ rank, first })" :class="iconClass" />
    </span>
</template>

<script setup lang="ts">
import UtilPioneer from '~/utils/util-pioneer';
import UtilPioneerMessages from '~/utils/util-pioneer-messages';

interface Props {
    /** 자리 순위 1~3 */
    rank?: number | null;
    /** 1번 개척자 */
    first?: boolean;
    /** 전설이 된 개척자(탈퇴) */
    dead?: boolean;
    /** 툴팁에 넣을 게시판 이름 — 주지 않으면 지금 보는 게시판(목록·글 보기가 `useCurrentBoard` 에 건다), 그것도 모르면 「첫 번째 개척자」 */
    boardName?: string | null;
    /** 전설이 된 개척자면 유령 옆에 「전설이 된 개척자」 글자 */
    label?: boolean;
    /** 아이콘 크기 클래스(작성자 줄 기본 14px) */
    iconClass?: string;
}

const props = withDefaults(defineProps<Props>(), { rank: null, first: false, dead: false, boardName: null, label: false, iconClass: 'size-3.5' });

const { t } = useI18n();
const currentBoard = useCurrentBoard();
const { bySlug } = useBoards();
const { localizedName } = useLocalizedName();
const board = computed(() => {
    if (props.boardName) return props.boardName;
    const current = bySlug(currentBoard.slug.value);
    return current ? localizedName(current.name, current.nameEn ?? null) : null;
});
const flagTitle = computed(() => UtilPioneerMessages.flagTitle(t, props.first && !props.rank ? 1 : props.rank, board.value));
const deadTitle = computed(() => t('pioneer.deadTooltip'));
</script>
