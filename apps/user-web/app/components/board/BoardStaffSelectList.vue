<template>
    <!--
        게시판 목록 「선택」 모드(매니저·스텝·운영자 회원 계정 — `UtilBoardStaffBulk.enabled`). 테마·목록 모양(목록형·카드형·갤러리·핫딜)과 관계없이 이 한 가지 줄 목록으로 그린다.
        머리: [전체 선택](이 쪽에서 고를 수 있는 글 전부) · 「N개 선택」. 줄: 체크칸 · 제목(말머리 포함) · 작성자 · 날짜 — 줄 어디를 눌러도 체크칸이 바뀐다(이 모드에서는 글로 가지 않는다).
        고를 수 없는 줄(공지·고정 · 이미 숨긴 글 · 소모임 글 · 내 글 · 같은 게시판 운영진의 글 — 단건 ⋯ 메뉴가 빼는 것과 같다)은 체크칸을 끄고 까닭 딱지를 붙인다. 운영진 글 표시(`staffProtected`)가 없는 옛 응답이면 서버가 막는다(결과에 까닭).
        선택은 부르는 화면이 가진다(`v-model:selected` — 고른 글 ID, 고른 차례).
    -->
    <div data-testid="board-staff-select-list">
        <div class="flex items-center gap-2 border-b border-surface px-1 py-2 text-sm">
            <Checkbox
                :model-value="allChecked"
                :indeterminate="someChecked"
                binary
                :input-id="`${uid}-all`"
                :disabled="selectable.length === 0 || disabled"
                data-testid="board-staff-select-all"
                @update:model-value="toggleAll"
            />
            <label :for="`${uid}-all`" class="cursor-pointer font-medium">{{ t('boardStaffAction.bulkSelectAll') }}</label>
            <span class="ml-auto text-xs tabular-nums text-muted-color">{{ t('boardStaffAction.bulkSelectable', { n: selectable.length }) }}</span>
        </div>
        <ul class="m-0 list-none p-0">
            <li v-for="item in items" :key="`${item.pinnedRow ? 'p' : ''}${item.row.id}`" class="border-b border-surface" :class="item.block ? 'opacity-60' : ''" data-testid="board-staff-select-row">
                <label class="flex items-start gap-2.5 px-1 py-2.5" :class="item.block || disabled ? 'cursor-default' : 'cursor-pointer hover:bg-surface-50 dark:hover:bg-surface-900'">
                    <Checkbox
                        :model-value="selectedSet.has(item.row.id)"
                        binary
                        :input-id="`${uid}-${item.row.id}`"
                        :disabled="Boolean(item.block) || disabled"
                        class="mt-0.5"
                        @update:model-value="toggle(item.row.id, Boolean($event))"
                    />
                    <span class="min-w-0 flex-1">
                        <span class="line-clamp-1 text-sm leading-snug">
                            <PostRowTitle :row="item.row" :new-post-hours="newPostHours" />
                        </span>
                        <span class="mt-1 flex flex-wrap items-center gap-x-1.5 text-xs text-muted-color">
                            <PostAuthorLabel :author="item.row.author" />
                            <span aria-hidden="true">·</span>
                            <PostListDate :iso="item.row.createdAt" :mode="dateDisplay" />
                            <span v-if="item.block" class="rounded bg-surface-100 px-1.5 py-0.5 text-[0.6875rem] font-medium dark:bg-surface-800" data-testid="board-staff-select-block">
                                {{ t(`boardStaffAction.bulkBlock_${item.block}`) }}
                            </span>
                        </span>
                    </span>
                </label>
            </li>
        </ul>
    </div>
</template>

<script setup lang="ts">
import type { BoardDateDisplay } from '~/composables/board/api/useBoardApi.types';
import type { PostRow } from '~/composables/board/api/usePostApi.types';
import type { BoardStaffBulkBlock } from '~/utils/util-board-staff-bulk';
import UtilBoardStaffBulk from '~/utils/util-board-staff-bulk';

interface Props {
    /** 일반 글 */
    rows: PostRow[];
    /** 고정 공지 — 맨 위, 고를 수 없다 */
    pinned: PostRow[];
    /** 고른 글 ID(고른 차례) */
    selected: string[];
    /** 내 회원 ID — 내 글은 고를 수 없다 */
    myId: string | null;
    dateDisplay: BoardDateDisplay;
    newPostHours: number;
    /** 처리 중이라 바꿀 수 없다 */
    disabled?: boolean;
}

const props = withDefaults(defineProps<Props>(), { disabled: false });
const emit = defineEmits<{ 'update:selected': [ids: string[]] }>();

const { t } = useI18n();
const uid = useId();

const items = computed<Array<{ row: PostRow; pinnedRow: boolean; block: BoardStaffBulkBlock | null }>>(() => [
    ...props.pinned.map((row) => ({ row, pinnedRow: true, block: UtilBoardStaffBulk.blockOf(row, true, props.myId) })),
    ...props.rows.map((row) => ({ row, pinnedRow: false, block: UtilBoardStaffBulk.blockOf(row, false, props.myId) })),
]);
/** 이 쪽에서 고를 수 있는 글 ID */
const selectable = computed(() => items.value.filter((item) => !item.block).map((item) => item.row.id));
const selectedSet = computed(() => new Set(props.selected));
const allChecked = computed(() => selectable.value.length > 0 && selectable.value.every((id) => selectedSet.value.has(id)));
const someChecked = computed(() => !allChecked.value && selectable.value.some((id) => selectedSet.value.has(id)));

function toggle(id: string, on: boolean): void {
    if (on) {
        if (!selectedSet.value.has(id)) emit('update:selected', [...props.selected, id]);
    } else emit('update:selected', props.selected.filter((x) => x !== id));
}

/** 전체 선택 — 다 골라져 있으면 이 쪽 것을 모두 풀고, 아니면 이 쪽에서 고를 수 있는 것을 모두 고른다 */
function toggleAll(): void {
    if (allChecked.value) {
        const here = new Set(selectable.value);
        emit('update:selected', props.selected.filter((id) => !here.has(id)));
    } else emit('update:selected', [...props.selected, ...selectable.value.filter((id) => !selectedSet.value.has(id))]);
}
</script>
