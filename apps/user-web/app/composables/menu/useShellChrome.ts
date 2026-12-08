import type { ComputedRef } from 'vue';

/**
 * 주식 화면(`/stock` 과 그 아래)인가 — 여기서는 메뉴 둘째 줄(즐겨찾기 줄)을 그리지 않는다(사용자 2026-12-08 「불장연구소에는 즐겨찾기 영역 빼」).
 */
export function useShellChrome(): { stockArea: ComputedRef<boolean> } {
    const route = useRoute();
    const stockArea = computed(() => route.path === '/stock' || route.path.startsWith('/stock/'));
    return { stockArea };
}
