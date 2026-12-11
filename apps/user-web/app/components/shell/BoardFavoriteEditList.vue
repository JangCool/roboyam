<template>
    <!--
        즐겨찾기 편집 목록(`docs/features/board-favorites-contract.md`) — 모바일 아래 시트(떠 있는 「+」 단추 `WriteFloatButton`)·데스크톱 즐겨찾기 줄 아래 작은 창(`DaumMenuBar`, PrimeVue Popover)이 같이 쓴다.
        담은 게시판과 메뉴 링크 항목(`PATH` — 예: 불장연구소 「공시 소식」)을 한 차례로 같은 줄 모양(아이콘 또는 색 점 + 이름)으로 보인다(2026-12-12).
        줄마다 ≡ 끌어 순서 바꾸기(포인터 — 마우스·손가락 같이, 끌기 라이브러리 없음) + ↑↓ 단추 + × 빼기. 맨 위 = 즐겨찾기 줄 맨 앞. ≡ 에 초점이 있으면 ↑↓ 키로도 옮긴다.
        바뀌는 즉시 저장한다(`useBoardFavorites().reorder`·`remove` — 화면 먼저, 실패하면 되돌림). 「완료」는 닫기만 알린다(`done`).
        `heading` 이면 제목·안내를 직접 그린다(작은 창) — 시트는 `AppSheet` 의 제목·설명을 쓴다.
    -->
    <div data-testid="board-favorite-edit">
        <div v-if="heading" class="px-4 pb-2 pt-3">
            <h3 class="m-0 text-sm font-semibold">{{ t('menu.favEdit') }}</h3>
            <p class="m-0 mt-0.5 text-xs text-muted-color">{{ t('menu.favEditHint') }}</p>
        </div>
        <p v-if="!rows.length" class="m-0 px-5 py-6 text-center text-sm text-muted-color">{{ t('menu.favEditEmpty') }}</p>
        <ol v-else ref="listEl" class="m-0 mt-2 list-none border-t border-hairline p-0" :aria-label="t('menu.favRowLabel')">
            <li
                v-for="(item, index) in rows"
                :key="item.key"
                :data-fav-key="item.key"
                class="flex items-center gap-0.5 border-b border-hairline py-1 pl-1.5 pr-2"
                :class="dragging === item.key ? 'relative z-10 bg-surface-100 shadow-sm dark:bg-surface-800' : 'bg-transparent'"
            >
                <button
                    type="button"
                    class="inline-flex size-8 shrink-0 cursor-grab touch-none items-center justify-center rounded text-muted-color hover:text-color focus-visible:outline-2 focus-visible:outline-primary active:cursor-grabbing"
                    :aria-label="t('menu.favDragLabel', { name: item.name })"
                    data-testid="board-favorite-drag"
                    @pointerdown="onPointerDown($event, item.key)"
                    @pointermove="onPointerMove"
                    @pointerup="onPointerEnd(true)"
                    @pointercancel="onPointerEnd(false)"
                    @keydown.up.prevent="move(index, -1)"
                    @keydown.down.prevent="move(index, 1)"
                >
                    <i class="pi pi-bars text-sm" aria-hidden="true" />
                </button>
                <span class="flex min-w-0 flex-1 items-center gap-1.5 text-sm">
                    <TablerIcon v-if="item.icon" :name="item.icon" class="inline-block size-3.5 shrink-0" :style="UtilBoard.textStyle(item.color)" data-testid="menu-icon" />
                    <i v-else-if="item.color" class="inline-block size-2 shrink-0 rounded-full" :style="UtilBoard.dotStyle(item.color)" aria-hidden="true" />
                    <span class="truncate">{{ item.name }}</span>
                </span>
                <button type="button" :class="iconButton" :disabled="index === 0" :aria-label="t('menu.favUpLabel', { name: item.name })" @click="move(index, -1)">
                    <i class="pi pi-arrow-up text-xs" aria-hidden="true" />
                </button>
                <button type="button" :class="iconButton" :disabled="index === rows.length - 1" :aria-label="t('menu.favDownLabel', { name: item.name })" @click="move(index, 1)">
                    <i class="pi pi-arrow-down text-xs" aria-hidden="true" />
                </button>
                <button type="button" :class="iconButton" :aria-label="t('menu.favRemoveLabel', { name: item.name })" data-testid="board-favorite-remove" @click="remove(item.key)">
                    <i class="pi pi-times text-xs" aria-hidden="true" />
                </button>
            </li>
        </ol>
        <div class="px-4 pt-3" :class="heading ? 'pb-3' : ''">
            <Button type="button" :label="t('menu.favDone')" size="small" class="w-full" data-testid="board-favorite-edit-done" @click="emit('done')" />
        </div>
    </div>
</template>

<script setup lang="ts">
import type { BoardFavoriteKeyText } from '~/composables/menu/useBoardFavorites.types';
import type { MenuItemRow } from '~/utils/util-menu';
import UtilBoard from '~/utils/util-board';

interface Props {
    /** 제목·안내를 직접 그리는가(데스크톱 작은 창) */
    heading?: boolean;
}

withDefaults(defineProps<Props>(), { heading: false });

const emit = defineEmits<{ done: [] }>();

const { t } = useI18n();
const { localizedName } = useLocalizedName();
const { favorites, keyOf, reorder, remove } = useBoardFavorites();

/** ↑↓·× 단추 — 32px 눌리는 면 */
const iconButton =
    'inline-flex size-8 shrink-0 cursor-pointer items-center justify-center rounded text-muted-color hover:text-color focus-visible:outline-2 focus-visible:outline-primary disabled:cursor-default disabled:opacity-30';

/** 끄는 동안의 차례(놓으면 저장하고 비운다) — 없으면 저장된 차례 */
const draft = ref<BoardFavoriteKeyText[] | null>(null);
/** 끌고 있는 항목의 열쇠 */
const dragging = ref<BoardFavoriteKeyText | null>(null);
const listEl = ref<HTMLElement | null>(null);

/** 보이는 담은 항목(공개 메뉴에 있는 게시판·링크 항목) — 열쇠(`board:<slug>` · `link:<노드 ID>`)·이름·아이콘·색 점과 함께 */
const rows = computed(() => {
    const byKey = new Map<BoardFavoriteKeyText, MenuItemRow>();
    for (const row of favorites.value) {
        const key = keyOf(row);
        if (key !== null && !byKey.has(key)) byKey.set(key, row);
    }
    const order = draft.value ?? [...byKey.keys()];
    return order.flatMap((key) => {
        const row = byKey.get(key);
        return row ? [{ key, name: localizedName(row.node.label, row.node.nameEn), color: row.color, icon: row.icon }] : [];
    });
});

/** ↑↓ — 한 칸 옮겨 바로 저장 */
function move(index: number, delta: number): void {
    const order = rows.value.map((item) => item.key);
    const to = index + delta;
    if (to < 0 || to >= order.length) return;
    [order[index], order[to]] = [order[to]!, order[index]!];
    void reorder(order);
}

function onPointerDown(event: PointerEvent, key: BoardFavoriteKeyText): void {
    if (event.button !== 0) return;
    (event.currentTarget as HTMLElement).setPointerCapture(event.pointerId);
    event.preventDefault();
    draft.value = rows.value.map((item) => item.key);
    dragging.value = key;
}

/** 끄는 손가락·마우스 높이로 자리를 정한다 — 끌고 있는 줄을 뺀 나머지 줄 중 가운데선이 손 위에 있는 줄 수 = 새 자리 */
function onPointerMove(event: PointerEvent): void {
    const key = dragging.value;
    if (!key || !draft.value || !listEl.value) return;
    const others = [...listEl.value.querySelectorAll<HTMLElement>('li[data-fav-key]')].filter((li) => li.dataset.favKey !== key);
    const to = others.filter((li) => {
        const rect = li.getBoundingClientRect();
        return rect.top + rect.height / 2 < event.clientY;
    }).length;
    const next = draft.value.filter((k) => k !== key);
    next.splice(to, 0, key);
    if (next.some((k, i) => k !== draft.value![i])) draft.value = next;
}

/** 놓았다(`commit`) — 차례가 바뀌었으면 저장. 취소(`pointercancel`)면 그대로 */
function onPointerEnd(commit: boolean): void {
    const next = draft.value;
    draft.value = null;
    dragging.value = null;
    if (commit && next) void reorder(next);
}
</script>
