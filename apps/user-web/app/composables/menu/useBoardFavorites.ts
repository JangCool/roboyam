import { BOARD_FAVORITES_MAX, type BoardFavoriteItem } from '~/composables/menu/api/useBoardFavoriteApi.types';
import type { MenuContext, MenuItemRow, MenuSection } from '~/utils/util-menu';
import { ApiError } from '~/composables/common/useApiClient';
import UtilMenu from '~/utils/util-menu';

/** 담은 게시판이 줄에서 노랗게 반짝이는 시간(ms) */
const FLASH_MS = 1000;

/** 받은 즐겨찾기 — 누구의 것인지 함께 둔다(로그인·로그아웃·계정 전환이면 다시 받는다) */
interface SavedFavorites {
    userId: string;
    items: BoardFavoriteItem[];
}

/** 그 게시판(slug)의 즐겨찾기인가 — 메뉴 링크 항목(`kind: 'LINK'`)은 아니다 */
function isBoardItem(item: BoardFavoriteItem, slug: string): boolean {
    return item.kind === 'BOARD' && item.slug === slug;
}

/** 진행 중인 읽기 — 같은 화면 여러 곳이 불러도 한 번만 보낸다 */
let inflight: Promise<void> | null = null;
let inflightUser: string | null = null;
/** 반짝임 끄기 예약 */
let flashTimer: ReturnType<typeof setTimeout> | null = null;

/**
 * 게시판 즐겨찾기(`docs/features/board-favorites-contract.md`) — 메뉴 둘째 줄(데스크톱 `DaumMenuBar` · 모바일 `AppMobileMenuRows`)·모바일 게시판 격자·게시판 제목 옆 ☆(`BoardFavoriteStar`)·편집(`BoardFavoriteEditList`)이 **같은 상태**를 본다.
 * 서버와 말하는 것은 `useBoardFavoriteApi` 다(서버 연결됨). 컴포저블은 setup 에서 부른다.
 *
 * - 즐겨찾기는 로그인 회원만. 서버가 저장한 적 없는 회원에게도 기본 목록을 넣어 주므로(가입·첫 조회) 화면은 「저장한 적 없음」을 따로 가르지 않는다 — 빈 배열 = 회원이 모두 뺐다.
 * - 줄에 보일 것(`rowItems`): 담은 게시판(공개 메뉴에 보이는 것만, 회원이 정한 차례)이 있으면 그것, 없으면(비회원·모두 뺀 회원) **기본 즐겨찾기 그룹**의 게시판 —
 *   사이트 테마 메뉴 설정 `barGroupIds`(운영자 「기본 즐겨찾기 그룹」, 비거나 트리에 없으면 첫 최상위 그룹). 메뉴 위치·회원 보기 설정과 무관하고 서버 `BoardFavoriteRules.defaults` 와 같은 규칙이다
 *   (그룹 안 게시판 항목 깊이 우선 · 같은 게시판 한 번 · 최대 20).
 * - 모바일 격자(`gridGroups`)는 기본 즐겨찾기 그룹을 뺀 나머지 최상위 그룹을 접힘과 상관없이 모두 편다. 데스크톱 사이드·첫 줄 탭은 지금 배치 규칙(`UtilMenu.split`) 그대로다.
 * - 담기·빼기·순서 바꾸기는 모두 차례 전체 교체(`PUT`) — 화면을 먼저 바꾸고, 실패하면 되돌리고 오류 토스트. 새로 담은 것은 맨 앞.
 * - ☆ 를 누른 순간만 알린다: 담으면 토스트 + 줄 맨 앞 칸이 약 1초 노랗게(`flashSlug`), 빼면 토스트.
 *
 * @returns `rowItems` 줄에 놓을 칸 · `showingDefault` 기본 즐겨찾기 그룹을 보이는 중 · `favorites` 담은 게시판 칸(차례대로) · `hasFavorites` ·
 *   `showGuide` 즐겨찾기 없는 회원 안내를 보일지 · `gridGroups` 모바일 격자 그룹 · `flashSlug` 지금 반짝이는 게시판 ·
 *   `isFavorite(slug)` · `favoritable(slug)` 공개 메뉴에 보이는 게시판인가 · `toggle(slug)` ☆ · `remove(slug)` 편집의 × · `reorder(slugs)` 편집의 순서 · `ensureLoaded()`.
 */
export function useBoardFavorites() {
    const api = useBoardFavoriteApi();
    const translate = useTranslate();
    const toast = useAppToast();
    const { prompt } = useLoginPrompt();
    const { user } = useAuth();
    const route = useRoute();
    const { slug: currentSlug } = useCurrentBoard();
    const { nodes } = useMenu();
    // 기본 즐겨찾기 그룹 = 사이트 테마 메뉴 설정 `barGroupIds` — 메뉴 위치·회원 보기 설정과 무관(서버 `BoardFavoriteRules.defaults` 와 같은 기준)
    const { siteBarGroupIds } = useTheme();

    /** 받은 즐겨찾기 — undefined 아직 안 물어봄 · null 비회원이거나 못 받음 */
    const saved = useState<SavedFavorites | null | undefined>('board-favorites', () => undefined);
    /** 방금 담아 반짝이는 게시판 slug */
    const flashSlug = useState<string | null>('board-favorite-flash', () => null);

    const userId = computed(() => user.value?.id ?? null);
    /** 지금 회원의 담은 목록(받기 전·비회원·다른 회원 것이면 null) */
    const items = computed<BoardFavoriteItem[] | null>(() => (saved.value && saved.value.userId === userId.value ? saved.value.items : null));

    /** 지금 있는 곳 — 메뉴 칸 밝히기(`MenuItemRow.active`)에 쓴다. 접힘은 쓰지 않는다(격자·즐겨찾기는 접지 않는다) */
    const context = computed<MenuContext>(() => {
        const activeId = UtilMenu.activeId(nodes.value, route.path, currentSlug.value);
        const active = activeId === null ? undefined : UtilMenu.items(nodes.value).find((node) => node.id === activeId);
        return { activeId, activeSlug: active?.type === 'BOARD' ? (active.board?.slug ?? null) : null, memory: {} };
    });

    /** 메뉴 트리 구역(접힘 무시) — 최상위 그룹마다 하나, 하위 그룹은 평평하게 */
    const sections = computed<MenuSection[]>(() => UtilMenu.sections(nodes.value, context.value, false));

    /**
     * 기본 즐겨찾기 그룹 ID — `barGroupIds` 중 이 사람의 트리에 있는 최상위 그룹, 하나도 없으면 첫 최상위 그룹 하나(서버 `BoardFavoriteRules.defaults` 와 같은 규칙).
     * 데스크톱 사이드·첫 줄 탭은 이것이 아니라 지금 배치 규칙(`UtilMenu.split`)을 따른다 — 이 값은 즐겨찾기 줄의 기본 목록과 모바일 격자만 정한다.
     */
    const defaultGroupIds = computed<Set<string>>(() => {
        const groups = nodes.value.filter((node) => node.kind === 'GROUP');
        const wanted = new Set(siteBarGroupIds.value);
        const picked = groups.filter((group) => wanted.has(group.id));
        return new Set((picked.length ? picked : groups.slice(0, 1)).map((group) => group.id));
    });

    /** 공개 메뉴에 보이는 게시판 칸 — slug → 칸(같은 게시판의 바로가기 줄이 있으면 진짜 자리 줄을 쓴다) */
    const boardRows = computed(() => {
        const map = new Map<string, MenuItemRow>();
        for (const section of sections.value) {
            for (const block of section.blocks) {
                for (const row of block.items) {
                    const slug = row.node.type === 'BOARD' ? row.node.board?.slug : undefined;
                    if (!slug) continue;
                    const seen = map.get(slug);
                    if (!seen || (seen.node.shortcut === true && row.node.shortcut !== true)) map.set(slug, row);
                }
            }
        }
        return map;
    });

    /** 담은 게시판 칸(회원이 정한 차례) — 공개 메뉴에 없는 게시판(꺼짐·볼 수 없음)은 빠져 보인다 */
    const favorites = computed<MenuItemRow[]>(() => (items.value ?? []).flatMap((item) => (item.kind === 'BOARD' ? (boardRows.value.get(item.slug) ?? []) : [])));
    const hasFavorites = computed(() => favorites.value.length > 0);

    /** 기본 즐겨찾기 그룹의 게시판 칸 — 메뉴 차례(깊이 우선)대로, 같은 게시판은 한 번, 최대 20개(서버가 가입·첫 조회 때 넣는 기본 목록과 같다). 게시판 아닌 링크는 넣지 않는다 */
    const defaultRows = computed<MenuItemRow[]>(() => {
        const seen = new Set<string>();
        const out: MenuItemRow[] = [];
        for (const section of sections.value) {
            if (!section.group || !defaultGroupIds.value.has(section.key)) continue;
            for (const row of section.blocks.flatMap((block) => block.items)) {
                const board = row.node.type === 'BOARD' ? row.node.board : null;
                if (!board || seen.has(board.id) || out.length >= BOARD_FAVORITES_MAX) continue;
                seen.add(board.id);
                out.push(row);
            }
        }
        return out;
    });

    const showingDefault = computed(() => !hasFavorites.value);
    const rowItems = computed<MenuItemRow[]>(() => (hasFavorites.value ? favorites.value : defaultRows.value));
    /** 안내 「☆ 를 누르면 …」 — 즐겨찾기를 받아 왔는데 비어 있는 회원에게만(비회원·받는 중에는 없다) */
    const showGuide = computed(() => items.value !== null && !hasFavorites.value);

    /** 모바일 격자 — 기본 즐겨찾기 그룹을 뺀 나머지 최상위 그룹, 접힘과 상관없이 모든 칸 */
    const gridGroups = computed<MenuSection[]>(() => sections.value.filter((section) => section.group !== null && !defaultGroupIds.value.has(section.key)));

    function isFavorite(slug: string): boolean {
        return items.value?.some((item) => isBoardItem(item, slug)) ?? false;
    }

    function favoritable(slug: string | null | undefined): boolean {
        return !!slug && boardRows.value.has(slug);
    }

    /** 받는다 — 비회원이면 부르지 않고 비운다. 이미 이 회원 것을 받았으면 다시 묻지 않는다 */
    async function ensureLoaded(): Promise<void> {
        const who = userId.value;
        if (who === null) {
            saved.value = null;
            return;
        }
        if (saved.value?.userId === who) return;
        if (inflight && inflightUser === who) return inflight;
        inflightUser = who;
        inflight = (async () => {
            try {
                const res = await api.list();
                if (userId.value === who) saved.value = { userId: who, items: res.items };
            } catch {
                // 못 받았다 — 빈 목록으로 두지 않고(「모두 뺐다」와 섞이지 않게) null 로 둬 기본 즐겨찾기 그룹을 보인다. ☆ 를 누르면 다시 묻는다
                if (userId.value === who) saved.value = null;
            } finally {
                inflight = null;
                inflightUser = null;
            }
        })();
        return inflight;
    }

    /** 차례 전체를 저장한다 — 화면을 먼저 바꾸고 실패하면 되돌린다. 성공 여부를 돌려준다 */
    async function save(next: BoardFavoriteItem[]): Promise<boolean> {
        const who = userId.value;
        if (who === null) return false;
        const before = items.value ?? [];
        saved.value = { userId: who, items: next };
        try {
            const res = await api.replace(next);
            if (userId.value === who) saved.value = { userId: who, items: res.items };
            return true;
        } catch (error) {
            if (userId.value === who) saved.value = { userId: who, items: before };
            // 서버 검증(400 `fields.items`)은 서버 문구 그대로, 그 밖은 화면 문구
            const message = error instanceof ApiError && error.code === 'VALIDATION' ? (error.fields?.items ?? error.fields?.boardIds ?? error.message) : translate('menu.favSaveFailed');
            toast.error(message);
            return false;
        }
    }

    /** 방금 담은 게시판을 약 1초 반짝인다 */
    function flash(slug: string): void {
        flashSlug.value = slug;
        if (flashTimer) clearTimeout(flashTimer);
        flashTimer = setTimeout(() => {
            if (flashSlug.value === slug) flashSlug.value = null;
            flashTimer = null;
        }, FLASH_MS);
    }

    /** ☆ — 비회원은 로그인 안내. 담으면 맨 앞(반짝임 + 토스트), 빼면 토스트 */
    async function toggle(slug: string): Promise<void> {
        if (userId.value === null) {
            prompt('favorite');
            return;
        }
        await ensureLoaded();
        const current = items.value ?? [];
        if (current.some((item) => isBoardItem(item, slug))) {
            if (await save(current.filter((item) => !isBoardItem(item, slug)))) toast.show(translate('menu.favRemoved'));
            return;
        }
        const board = boardRows.value.get(slug)?.node.board;
        if (!board) return;
        if (current.length >= BOARD_FAVORITES_MAX) {
            toast.error(translate('menu.favLimit', { max: BOARD_FAVORITES_MAX }));
            return;
        }
        const next: BoardFavoriteItem[] = [{ kind: 'BOARD', boardId: board.id, slug: board.slug }, ...current];
        flash(slug);
        if (await save(next)) toast.success(translate('menu.favAdded'));
    }

    /** 편집의 × — 조용히 뺀다(토스트는 ☆ 만) */
    async function remove(slug: string): Promise<void> {
        const current = items.value ?? [];
        await save(current.filter((item) => !isBoardItem(item, slug)));
    }

    /**
     * 편집의 순서 — 보이는 게시판의 새 차례(맨 앞 = 줄 맨 앞). 공개 메뉴에서 빠져 안 보이는 담은 게시판은 뒤에 그대로 둔다(다시 보이면 돌아온다).
     * @param {readonly string[]} slugs - 보이는 담은 게시판 slug 의 새 차례.
     */
    async function reorder(slugs: readonly string[]): Promise<void> {
        const current = items.value ?? [];
        // 메뉴 링크 항목(`kind: 'LINK'`)은 아직 화면이 다루지 않아 뒤에 그대로 둔다(타입 맞춤만 — 링크 항목 편집은 화면 작업 몫)
        const bySlug = new Map(current.flatMap((item) => (item.kind === 'BOARD' ? [[item.slug, item] as const] : [])));
        const shown = slugs.flatMap((slug) => bySlug.get(slug) ?? []);
        const hidden = current.filter((item) => item.kind !== 'BOARD' || !slugs.includes(item.slug));
        const next = [...shown, ...hidden];
        if (next.every((item, index) => item === current[index])) return;
        await save(next);
    }

    // 로그인·로그아웃·계정 전환 — 그 회원의 목록을 받는다(같은 회원이면 `ensureLoaded` 가 다시 묻지 않는다)
    watch(userId, () => void ensureLoaded(), { immediate: true });

    return { rowItems, showingDefault, favorites, hasFavorites, showGuide, gridGroups, flashSlug, isFavorite, favoritable, toggle, remove, reorder, ensureLoaded };
}
