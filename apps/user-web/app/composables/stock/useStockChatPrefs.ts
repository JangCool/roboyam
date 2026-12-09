import type { StockChatLine } from '~/composables/stock/useStockChat.types';
import type { StockChatBlocked, StockChatBookmark, StockChatPrefs } from '~/utils/util-stock-chat-prefs';
import UtilStockChatPrefs from '~/utils/util-stock-chat-prefs';

/**
 * 채팅 설정(톱니 — 사용자 2026-12-09 「야선지지 채팅 설정 참고해서 할 수 있는 것」) — 이 브라우저에만 둔다(localStorage, 서버 저장 없음).
 * 글자 크기 · @멘션 알림 소리 · 회원 채팅만 보기 · 종목 칩 눌러 차트로 · 비속어 가림 · 북마크 · 차단(닉네임 · 손님 표시).
 * 화면 여럿(PC 카드 · 모바일 전체 화면)이 같은 값을 보도록 `useState` 로 나눠 쓰고, 처음 쓸 때 한 번 읽어 바뀔 때마다 적는다.
 */
export function useStockChatPrefs() {
    const prefs = useState<StockChatPrefs>('stock-chat-prefs', () => UtilStockChatPrefs.defaults());
    const loaded = useState<boolean>('stock-chat-prefs-loaded', () => false);

    if (import.meta.client && !loaded.value) {
        loaded.value = true;
        prefs.value = UtilStockChatPrefs.read(localStorage.getItem(UtilStockChatPrefs.STORAGE_KEY));
    }
    if (import.meta.client) {
        watch(
            prefs,
            (value) => {
                try {
                    localStorage.setItem(UtilStockChatPrefs.STORAGE_KEY, JSON.stringify(value));
                } catch {
                    // 저장 칸이 꽉 찼거나 막혔으면 이번 화면에서만 쓴다
                }
            },
            { deep: true },
        );
    }

    function set<K extends keyof StockChatPrefs>(key: K, value: StockChatPrefs[K]): void {
        prefs.value = { ...prefs.value, [key]: value };
    }

    /** 글자 크기 한 단계 키우기 · 줄이기 */
    function stepFont(delta: number): void {
        set('fontStep', UtilStockChatPrefs.clampFont(prefs.value.fontStep + delta));
    }

    function isBlocked(m: StockChatLine): boolean {
        if (m.mine) return false;
        const key = UtilStockChatPrefs.who(m);
        return prefs.value.blocked.some((b) => b.key === key);
    }

    function block(m: StockChatLine, label: string): void {
        const key = UtilStockChatPrefs.who(m);
        if (prefs.value.blocked.some((b) => b.key === key)) return;
        const next: StockChatBlocked = { key, label };
        set('blocked', [next, ...prefs.value.blocked].slice(0, UtilStockChatPrefs.BLOCK_MAX));
    }

    function unblock(key: string): void {
        set(
            'blocked',
            prefs.value.blocked.filter((b) => b.key !== key),
        );
    }

    function isBookmarked(id: string): boolean {
        return prefs.value.bookmarks.some((b) => b.id === id);
    }

    /** 북마크 넣기 · 빼기 — 넣었으면 true */
    function toggleBookmark(m: StockChatLine, name: string, text: string): boolean {
        if (isBookmarked(m.id)) {
            removeBookmark(m.id);
            return false;
        }
        const next: StockChatBookmark = { id: m.id, name, text: text.slice(0, UtilStockChatPrefs.BOOKMARK_TEXT_MAX), createdAt: m.createdAt };
        set('bookmarks', [next, ...prefs.value.bookmarks].slice(0, UtilStockChatPrefs.BOOKMARK_MAX));
        return true;
    }

    function removeBookmark(id: string): void {
        set(
            'bookmarks',
            prefs.value.bookmarks.filter((b) => b.id !== id),
        );
    }

    return { prefs, set, stepFont, isBlocked, block, unblock, isBookmarked, toggleBookmark, removeBookmark };
}
