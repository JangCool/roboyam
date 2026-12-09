import type { ComputedRef } from 'vue';

/** 주식 화면 주소(`/stock` 과 그 아래)인가 */
function isStockPath(path: string | null | undefined): boolean {
    return !!path && (path === '/stock' || path.startsWith('/stock/') || path.startsWith('/stock?'));
}

/**
 * 불장연구소(주식) 구역인가 — 여기서는 메뉴 둘째 줄(즐겨찾기 줄)을 그리지 않는다(사용자 2026-12-08 「불장연구소에는 즐겨찾기 영역 빼」).
 * 주식 화면(`/stock` 과 그 아래)뿐 아니라, 「누르면 가는 곳」이 주식 화면인 메뉴 그룹(불장연구소) 안의 게시판(개미 광장·주식 강좌 …)에 있을 때도 그렇다(사용자 2026-12-09 「불장연구소에서 게시판 메뉴 누르면 즐겨찾기 메뉴가 안 나와도 돼」).
 */
export function useShellChrome(): { stockArea: ComputedRef<boolean> } {
    const route = useRoute();
    const { sections } = useMenuItems('side');
    const stockArea = computed(
        () =>
            isStockPath(route.path) ||
            sections.value.some((section) => isStockPath(section.group?.path) && section.blocks.some((block) => block.items.some((row) => row.here))),
    );
    return { stockArea };
}
