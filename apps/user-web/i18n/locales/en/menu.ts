/**
 * Menu (left, right and top menus, hamburger, mobile top tabs) states, buttons and accessibility texts. Same keys and order as `ko/menu.ts`.
 * ⚠ `@` and `|` inside a message are not plain characters (wrap them as `{'@'}` · `{'|'}`).
 */
export default {
    // 접근성 이름(스크린리더)
    navLabel: 'Main menu',
    externalLabel: '(external link)',
    openSubmenu: 'Open the {name} submenu',
    tabsLabel: 'Board tabs',
    loadingLabel: 'Loading menu',
    groupButtonLabel: '{title}, items: {count}',

    // 상태·단추
    errorTitle: "Couldn't load the menu",
    emptyTitle: 'No menu to show',
    emptyHome: 'Go home',
    tabsRetry: 'Reload menu',
    boardsEmpty: 'No boards to show',
    investmentNotice: 'Investment notice',

    // 기본 메뉴(서버 메뉴를 못 받았을 때)의 고정 항목
    home: 'Home',

    // 게시판 즐겨찾기(메뉴 둘째 줄 · 모바일 게시판 격자 · 게시판 제목 옆 ☆ — `useBoardFavorites`)
    favRowLabel: 'Favorite boards',
    favMark: 'Favorites',
    favEdit: 'Edit favorites',
    favEditShort: 'Edit',
    favEditHint: 'Drag ≡ or use ↑↓ to reorder. The top one comes first in the row.',
    favEditEmpty: 'No favorites yet. Tap ☆ next to a board title to add one.',
    favDone: 'Done',
    favGuide: 'Tap ☆ to turn this row into your favorites',
    favAdded: 'Added to favorites — find it on the second menu row',
    favRemoved: 'Removed from favorites',
    favLimit: 'You can keep up to {max} favorites. Remove one in Edit first.',
    favSaveFailed: "Couldn't save your favorites. Please try again shortly.",
    favAddLabel: 'Add {name} to favorites',
    favRemoveLabel: 'Remove {name} from favorites',
    favDragLabel: 'Drag {name} to reorder',
    favUpLabel: 'Move {name} up',
    favDownLabel: 'Move {name} down',
    gridLabel: 'All boards',
    gridCollapse: 'Hide boards',
    gridExpand: 'Show boards',

    // 전체 화면 메뉴(`/menu` — 모바일 하단 탭 「메뉴」)
    shortcutsTitle: 'Shortcuts',
    pageSeoDescription: 'The menu and every board on {site}.',
};
