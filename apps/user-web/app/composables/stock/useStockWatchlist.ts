import { ApiError } from '~/composables/common/useApiClient';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilStock from '~/utils/util-stock';

/**
 * 주식 페이지 관심 항목(시세 목록 「관심 ★」 — stock-page-contract) — 회원별로 서버에 저장한다. 이 화면만 쓴다(공유 상태 아님).
 * - 보는 사람이 바뀌면(로그인·로그아웃) 다시 받는다. 비회원은 빈 목록이고, 담으려 하면 로그인 안내 시트(로그인 뒤 `/stock`).
 * - 별 누름은 낙관적으로 바로 바꾸고, 서버가 거절하면 되돌린 뒤 토스트로 알린다. 한도(30개)는 화면이 먼저 막고 서버가 다시 막는다(`409 WATCHLIST_FULL`).
 * @returns 관심 상태와 동작.
 */
export function useStockWatchlist() {
    const api = useStockApi();
    const { t } = useI18n();
    const { user } = useAuth();
    const { prompt } = useLoginPrompt();
    const toast = useAppToast();

    /** 관심 키 — 담은 차례 */
    const keys = ref<string[]>([]);
    const status = ref<'loading' | 'ready' | 'error'>('loading');
    const errorMessage = ref('');
    const watched = computed(() => new Set(keys.value));

    /** 서버에 보내는 중인 키 — 같은 키를 겹쳐 누르지 않게 */
    const pending = new Set<string>();
    let seq = 0;

    async function load(): Promise<void> {
        const mine = ++seq;
        if (!user.value) {
            keys.value = [];
            status.value = 'ready';
            return;
        }
        status.value = 'loading';
        try {
            const res = await api.watchlist();
            if (mine !== seq) return;
            keys.value = res.keys;
            status.value = 'ready';
        } catch (e) {
            if (mine !== seq) return;
            errorMessage.value = UtilBoardMessages.of(t, e);
            status.value = 'error';
        }
    }

    /** 비회원 — 로그인 안내 시트(로그인 뒤 주식 페이지로) */
    function askLogin(): void {
        prompt('favorite', UtilStock.PATH, { title: t('stock.watchLoginTitle'), description: t('stock.watchLoginText') });
    }

    function fullMessage(): string {
        return t('stock.watchFull', { n: UtilStock.WATCH_LIMIT });
    }

    /**
     * 별 누름 — 없으면 담고 있으면 뺀다
     * @param {string} key - 항목 키.
     */
    async function toggle(key: string): Promise<void> {
        if (!user.value) {
            askLogin();
            return;
        }
        if (pending.has(key) || status.value === 'loading') return;
        const before = keys.value;
        const index = before.indexOf(key);
        const adding = index < 0;
        if (adding && before.length >= UtilStock.WATCH_LIMIT) {
            toast.error(fullMessage());
            return;
        }
        keys.value = adding ? [...before, key] : before.filter((k) => k !== key);
        pending.add(key);
        try {
            const res = adding ? await api.watchAdd(key) : await api.watchRemove(key);
            // 다른 별도 보내는 중이면 그쪽 낙관적 바꿈을 덮지 않게 마지막 응답만 받아들인다
            if (pending.size === 1) keys.value = res.keys;
        } catch (e) {
            if (adding) keys.value = keys.value.filter((k) => k !== key);
            else if (!keys.value.includes(key)) {
                const next = [...keys.value];
                next.splice(Math.min(index, next.length), 0, key);
                keys.value = next;
            }
            toast.error(e instanceof ApiError && e.code === 'WATCHLIST_FULL' ? fullMessage() : UtilBoardMessages.of(t, e));
        } finally {
            pending.delete(key);
        }
    }

    watch(
        () => user.value?.id ?? null,
        () => void load(),
        { immediate: true },
    );

    return { keys, watched, status, errorMessage, load, toggle, askLogin };
}
