import UtilStock from '~/utils/util-stock';

/**
 * 「개장까지 HH:MM:SS」 — 다음 개장 시각까지 남은 시간을 매초 센다(stock-page-contract). 부른 컴포넌트가 사라지면 멈춘다.
 * 매초 바뀌는 글자를 그 글자를 그리는 부품 안에서만 세려고 따로 둔다(페이지 전체가 매초 다시 그려지지 않게).
 * @param {MaybeRefOrGetter<string | null>} at - 다음 개장 시각(ISO-8601). 없으면 빈 글자.
 * @returns {ComputedRef<string>} `HH:MM:SS` · 시각을 모르면 빈 글자.
 */
export function useStockCountdown(at: MaybeRefOrGetter<string | null>): ComputedRef<string> {
    const now = ref(Date.now());
    let timer: ReturnType<typeof setInterval> | null = null;
    onMounted(() => {
        timer = setInterval(() => (now.value = Date.now()), 1000);
    });
    onBeforeUnmount(() => {
        if (timer) clearInterval(timer);
    });
    return computed(() => {
        const iso = toValue(at);
        const ms = iso ? Date.parse(iso) : Number.NaN;
        return Number.isNaN(ms) ? '' : UtilStock.countdown(ms - now.value);
    });
}
