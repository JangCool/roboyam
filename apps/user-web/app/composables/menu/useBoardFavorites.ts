import { BOARD_FAVORITES_MAX, type BoardFavoriteItem, type BoardFavoriteLinkItem } from '~/composables/menu/api/useBoardFavoriteApi.types';
import type { MenuItemNode } from '~/composables/menu/api/useMenuApi.types';
import type { BoardFavoriteKeyText } from '~/composables/menu/useBoardFavorites.types';
import { MENU_ICONS, type MenuContext, type MenuIconName, type MenuItemRow, type MenuSection } from '~/utils/util-menu';
import { ApiError } from '~/composables/common/useApiClient';
import UtilColor from '~/utils/util-color';
import UtilMenu from '~/utils/util-menu';

/** 담은 항목이 줄에서 노랗게 반짝이는 시간(ms) */
const FLASH_MS = 1000;

/** 담을 수 있는 메뉴 링크 항목의 연결 유형 — 서버 `BoardFavoriteRules.LINK_TYPES` 와 같다(사이트 안 주소만. 그룹·외부 링크 `URL`·앱 화면 `BUILTIN`·가젯 페이지는 아니다) */
const LINK_TYPES: readonly string[] = ['PATH'];

/** 게시판 열쇠 */
function boardKey(slug: string): BoardFavoriteKeyText {
    return `board:${slug}`;
}

/** 담은 항목의 열쇠 */
function itemKey(item: BoardFavoriteItem): BoardFavoriteKeyText {
    return item.kind === 'BOARD' ? boardKey(item.slug) : `link:${item.menuNodeId}`;
}

/** 메뉴 칸의 열쇠 — 담을 수 있는 칸(게시판 항목 · `PATH` 링크 항목)만, 그 밖은 null(☆ 없음) */
function rowKey(row: MenuItemRow): BoardFavoriteKeyText | null {
    const node = row.node;
    if (node.type === 'BOARD') return node.board?.slug ? boardKey(node.board.slug) : null;
    return LINK_TYPES.includes(node.type) ? `link:${node.id}` : null;
}

/** 메뉴에서 못 찾은 링크 즐겨찾기를 응답의 표시 값(label·path …)으로 그린 칸 — 서버가 보이는 항목만 주므로 드물다(화면의 메뉴가 늦게 바뀐 때) */
function fallbackRow(item: BoardFavoriteLinkItem): MenuItemRow {
    const icon = item.icon !== null && (MENU_ICONS as readonly string[]).includes(item.icon) ? (item.icon as MenuIconName) : null;
    const dotColor = UtilColor.normalize(item.dotColor);
    const node: MenuItemNode = {
        id: item.menuNodeId,
        kind: 'ITEM',
        type: 'PATH',
        key: null,
        label: item.label,
        nameEn: item.nameEn,
        path: item.path,
        matchPrefix: item.matchPrefix,
        newTab: item.newTab,
        mobileTab: false,
        logoOrder: null,
        dotColor,
        icon,
    };
    return { key: item.menuNodeId, node, level: 0, active: false, here: false, notice: false, color: dotColor, icon };
}

/** 받은 즐겨찾기 — 누구의 것인지 함께 둔다(로그인·로그아웃·계정 전환이면 다시 받는다) */
interface SavedFavorites {
    userId: string;
    items: BoardFavoriteItem[];
}

/** 진행 중인 읽기 — 같은 화면 여러 곳이 불러도 한 번만 보낸다 */
let inflight: Promise<void> | null = null;
let inflightUser: string | null = null;
/** 반짝임 끄기 예약 */
let flashTimer: ReturnType<typeof setTimeout> | null = null;

/**
 * 즐겨찾기(`docs/features/board-favorites-contract.md`) — 메뉴 둘째 줄(데스크톱 `DaumMenuBar` · 모바일 `AppMobileMenuRows`)·모바일 게시판 격자·게시판 제목 옆 ☆(`BoardFavoriteStar`)·편집(`BoardFavoriteEditList`)이 **같은 상태**를 본다.
 * 담는 것은 게시판과 메뉴 링크 항목(공개 메뉴의 `PATH` 항목 — 예: 불장연구소 「공시 소식」)이고, 한 차례·한도 20 을 함께 쓴다(계약 「메뉴 링크 항목 즐겨찾기 — 2026-12-12」).
 * 둘을 가르는 열쇠는 `board:<slug>` · `link:<menuNodeId>`(`keyOf(row)` — 담을 수 없는 칸이면 null). 게시판 제목 옆 ☆ 는 게시판용 얇은 함수(`isFavorite(slug)`·`toggle(slug)`·`favoritable(slug)`)를 쓴다.
 * 서버와 말하는 것은 `useBoardFavoriteApi` 다(서버 연결됨). 컴포저블은 setup 에서 부른다.
 *
 * - 즐겨찾기는 로그인 회원만. 서버가 저장한 적 없는 회원에게도 기본 목록을 넣어 주므로(가입·첫 조회) 화면은 「저장한 적 없음」을 따로 가르지 않는다 — 빈 배열 = 회원이 모두 뺐다.
 * - 줄에 보일 것(`rowItems`): 담은 항목(공개 메뉴에 보이는 게시판·링크 항목, 회원이 정한 차례)이 있으면 그것, 없으면(비회원·모두 뺀 회원) **기본 즐겨찾기 그룹**의 게시판 —
 *   사이트 테마 메뉴 설정 `barGroupIds`(운영자 「기본 즐겨찾기 그룹」, 비거나 트리에 없으면 첫 최상위 그룹). 메뉴 위치·회원 보기 설정과 무관하고 서버 `BoardFavoriteRules.defaults` 와 같은 규칙이다
 *   (그룹 안 게시판 항목 깊이 우선 · 같은 게시판 한 번 · 최대 20).
 * - 모바일 격자(`gridGroups`)는 기본 즐겨찾기 그룹을 뺀 나머지 최상위 그룹을 접힘과 상관없이 모두 편다. 데스크톱 사이드·첫 줄 탭은 지금 배치 규칙(`UtilMenu.split`) 그대로다.
 * - 담기·빼기·순서 바꾸기는 모두 차례 전체 교체(`PUT`) — 화면을 먼저 바꾸고, 실패하면 되돌리고 오류 토스트. 새로 담은 것은 맨 앞.
 * - ☆ 를 누른 순간만 알린다: 담으면 토스트 + 줄 맨 앞 칸이 약 1초 노랗게(`flashKey`), 빼면 토스트.
 *
 * @returns `rowItems` 줄에 놓을 칸 · `showingDefault` 기본 즐겨찾기 그룹을 보이는 중 · `favorites` 담은 칸(게시판·링크 항목, 차례대로) · `hasFavorites` ·
 *   `showGuide` 즐겨찾기 없는 회원 안내를 보일지 · `gridGroups` 모바일 격자 그룹 · `flashKey` 지금 반짝이는 항목의 열쇠 ·
 *   `keyOf(row)` 메뉴 칸의 열쇠(담을 수 없으면 null) · `linkRowAt(path)` 그 주소를 가리키는 링크 칸(화면 제목 옆 ☆) · `isFavoriteKey(key)` · `toggleKey(key)` ☆ · `remove(key)` 편집의 × · `reorder(keys)` 편집의 순서 ·
 *   게시판용 `isFavorite(slug)` · `favoritable(slug)` 공개 메뉴에 보이는 게시판인가 · `toggle(slug)` · `ensureLoaded()`.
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
    /** 방금 담아 반짝이는 항목의 열쇠(`board:<slug>` · `link:<menuNodeId>`) */
    const flashKey = useState<BoardFavoriteKeyText | null>('board-favorite-flash', () => null);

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

    /** 공개 메뉴에 보이는 담을 수 있는 링크 칸(`PATH` 항목) — 메뉴 노드 ID → 칸 */
    const linkRows = computed(() => {
        const map = new Map<string, MenuItemRow>();
        for (const section of sections.value) {
            for (const block of section.blocks) {
                for (const row of block.items) {
                    if (row.node.type !== 'BOARD' && rowKey(row) !== null && !map.has(row.node.id)) map.set(row.node.id, row);
                }
            }
        }
        return map;
    });

    /** 담은 항목의 칸 — 게시판은 공개 메뉴에 있을 때만, 링크 항목은 메뉴 항목(못 찾으면 응답의 표시 값으로 — 메뉴를 받은 뒤에만) */
    function rowOf(item: BoardFavoriteItem): MenuItemRow | null {
        if (item.kind === 'BOARD') return boardRows.value.get(item.slug) ?? null;
        return linkRows.value.get(item.menuNodeId) ?? (nodes.value.length ? fallbackRow(item) : null);
    }

    /** 담은 칸(회원이 정한 차례) — 공개 메뉴에 없는 게시판(꺼짐·볼 수 없음)은 빠져 보인다 */
    const favorites = computed<MenuItemRow[]>(() => (items.value ?? []).flatMap((item) => rowOf(item) ?? []));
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

    /** 메뉴 칸의 열쇠 — 게시판 항목·`PATH` 링크 항목만, 그 밖(그룹·외부 링크·앱 화면)은 null(☆ 를 그리지 않는다) */
    function keyOf(row: MenuItemRow): BoardFavoriteKeyText | null {
        return rowKey(row);
    }

    /**
     * 그 주소를 가리키는 담을 수 있는 링크 칸 — 공개 메뉴에 보이는 `PATH` 항목 가운데 주소가 정확히 같은 **첫 항목**(메뉴 트리 차례). 화면 제목 옆 ☆(`PageLinkFavoriteStar`)가 쓴다.
     * 앱 화면(`BUILTIN`)·가젯 페이지·그룹은 주소가 같아도 담을 수 없어 고르지 않는다. 메뉴를 받기 전이면 null.
     * @param {string} path - 지금 주소의 경로(`route.path`).
     * @returns {MenuItemRow | null} 링크 칸. 없으면 null.
     */
    function linkRowAt(path: string): MenuItemRow | null {
        for (const row of linkRows.value.values()) {
            if (UtilMenu.isSamePath(row.node.path, path)) return row;
        }
        return null;
    }

    function isFavoriteKey(key: BoardFavoriteKeyText): boolean {
        return items.value?.some((item) => itemKey(item) === key) ?? false;
    }

    /** 게시판용 — 게시판 제목 옆 ☆ */
    function isFavorite(slug: string): boolean {
        return isFavoriteKey(boardKey(slug));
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

    /** 방금 담은 항목을 약 1초 반짝인다 */
    function flash(key: BoardFavoriteKeyText): void {
        flashKey.value = key;
        if (flashTimer) clearTimeout(flashTimer);
        flashTimer = setTimeout(() => {
            if (flashKey.value === key) flashKey.value = null;
            flashTimer = null;
        }, FLASH_MS);
    }

    /** 새로 담을 항목 — 공개 메뉴에 보이는 게시판·링크 칸에서 만든다(못 찾으면 null — 담지 않는다) */
    function newItem(key: BoardFavoriteKeyText): BoardFavoriteItem | null {
        if (key.startsWith('board:')) {
            const board = boardRows.value.get(key.slice('board:'.length))?.node.board;
            return board ? { kind: 'BOARD', boardId: board.id, slug: board.slug } : null;
        }
        const node = linkRows.value.get(key.slice('link:'.length))?.node;
        if (!node) return null;
        return {
            kind: 'LINK',
            menuNodeId: node.id,
            label: node.label,
            nameEn: node.nameEn ?? null,
            path: node.path,
            matchPrefix: node.matchPrefix,
            newTab: node.newTab,
            icon: node.icon ?? null,
            dotColor: node.dotColor ?? null,
        };
    }

    /** ☆ — 비회원은 로그인 안내. 담으면 맨 앞(반짝임 + 토스트), 빼면 토스트. 한도(20)는 게시판·링크 항목 합쳐서 */
    async function toggleKey(key: BoardFavoriteKeyText): Promise<void> {
        if (userId.value === null) {
            prompt('favorite');
            return;
        }
        await ensureLoaded();
        const current = items.value ?? [];
        if (current.some((item) => itemKey(item) === key)) {
            if (await save(current.filter((item) => itemKey(item) !== key))) toast.show(translate('menu.favRemoved'));
            return;
        }
        const item = newItem(key);
        if (!item) return;
        if (current.length >= BOARD_FAVORITES_MAX) {
            toast.error(translate('menu.favLimit', { max: BOARD_FAVORITES_MAX }));
            return;
        }
        flash(key);
        if (await save([item, ...current])) toast.success(translate('menu.favAdded'));
    }

    /** 게시판용 ☆ — 게시판 제목 옆 */
    async function toggle(slug: string): Promise<void> {
        await toggleKey(boardKey(slug));
    }

    /** 편집의 × — 조용히 뺀다(토스트는 ☆ 만) */
    async function remove(key: BoardFavoriteKeyText): Promise<void> {
        const current = items.value ?? [];
        await save(current.filter((item) => itemKey(item) !== key));
    }

    /**
     * 편집의 순서 — 보이는 담은 항목의 새 차례(맨 앞 = 줄 맨 앞). 공개 메뉴에서 빠져 안 보이는 담은 게시판은 뒤에 그대로 둔다(다시 보이면 돌아온다).
     * @param {readonly BoardFavoriteKeyText[]} keys - 보이는 담은 항목 열쇠의 새 차례.
     */
    async function reorder(keys: readonly BoardFavoriteKeyText[]): Promise<void> {
        const current = items.value ?? [];
        const byKey = new Map(current.map((item) => [itemKey(item), item] as const));
        const shown = keys.flatMap((key) => byKey.get(key) ?? []);
        const hidden = current.filter((item) => !keys.includes(itemKey(item)));
        const next = [...shown, ...hidden];
        if (next.every((item, index) => item === current[index])) return;
        await save(next);
    }

    // 로그인·로그아웃·계정 전환 — 그 회원의 목록을 받는다(같은 회원이면 `ensureLoaded` 가 다시 묻지 않는다)
    watch(userId, () => void ensureLoaded(), { immediate: true });

    return {
        rowItems,
        showingDefault,
        favorites,
        hasFavorites,
        showGuide,
        gridGroups,
        flashKey,
        keyOf,
        linkRowAt,
        isFavoriteKey,
        toggleKey,
        remove,
        reorder,
        isFavorite,
        favoritable,
        toggle,
        ensureLoaded,
    };
}
