/** 브라우저에 기억해 둔 비회원 이름 키 — 이 브라우저에만 남는다(서버에 보내지 않음) */
const STORAGE_KEY = 'irobit.guestName';

/**
 * 비회원 이름 칸의 처음 값과 기억(사용자 결정 2026-12-01 「비회원 기본 + 기억」).
 *  - 처음 값: 이 브라우저에 기억한 이름이 있으면 그것, 없으면 기본 이름 「비회원」(i18n `post.guestDefaultName`).
 *  - 기억: 회원이 이름을 바꿔 적으면 그 이름을 기억한다(비우거나 기본 이름이면 기억을 지운다).
 *  - 서버 렌더에는 기본 이름만 쓰고, 기억한 이름은 화면이 뜬 뒤(`onMounted`) 읽는다 — 읽기·쓰기 실패(비공개 창 등)는 조용히 넘어간다.
 * @returns `defaultName` 기본 이름 · `stored()` 기억한 이름(없으면 null) · `initial()` 처음 값 · `remember(name)` 기억하기.
 */
export function useGuestNameMemory() {
    const { t } = useI18n();
    const defaultName = computed(() => t('post.guestDefaultName'));

    function stored(): string | null {
        if (import.meta.server) return null;
        try {
            const value = window.localStorage.getItem(STORAGE_KEY)?.trim();
            return value || null;
        } catch {
            return null;
        }
    }

    function initial(): string {
        return stored() ?? defaultName.value;
    }

    function remember(name: string): void {
        if (import.meta.server) return;
        const value = name.trim();
        try {
            if (!value || value === defaultName.value) window.localStorage.removeItem(STORAGE_KEY);
            else window.localStorage.setItem(STORAGE_KEY, value);
        } catch {
            // 기억하지 못해도 글쓰기에는 지장이 없다
        }
    }

    return { defaultName, stored, initial, remember };
}
