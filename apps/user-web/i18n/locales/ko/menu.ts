/**
 * 메뉴(왼쪽·오른쪽·상단 메뉴, 햄버거, 모바일 상단 탭)의 상태·단추·접근성 문구 — `components/shell/AppMenu*.vue`·`AppTop*.vue`, `utils/util-menu.ts`·`util-menu-messages.ts` 가 쓴다.
 * 메뉴 **항목·그룹의 글자는 여기 없다** — 서버가 주는 동적 이름이다(`nameEn` 규칙). `en/menu.ts` 와 같은 키, 같은 차례.
 * ⚠ 문구 안의 `@`·`|` 는 글자가 아니다(`{'@'}`·`{'|'}` 로 감싼다). `{title}` 같은 자리표시자는 값으로 채워진다.
 */
export default {
    // 접근성 이름(스크린리더)
    navLabel: '전체 메뉴',
    externalLabel: '(외부 링크)',
    openSubmenu: '「{name}」 하위 메뉴 열기',
    tabsLabel: '게시판 탭',
    loadingLabel: '메뉴를 불러오는 중',
    groupButtonLabel: '{title}, 항목 {count}개',

    // 상태·단추
    errorTitle: '메뉴를 불러오지 못했어요',
    emptyTitle: '보여 드릴 메뉴가 없어요',
    emptyHome: '홈으로',
    tabsRetry: '메뉴 다시 불러오기',
    boardsEmpty: '보여 드릴 게시판이 없어요',
    investmentNotice: '투자 고지',

    // 기본 메뉴(서버 메뉴를 못 받았을 때)의 고정 항목
    home: '홈',

    // 게시판 즐겨찾기(메뉴 둘째 줄 · 모바일 게시판 격자 · 게시판 제목 옆 ☆ — `useBoardFavorites`)
    favRowLabel: '즐겨찾기 게시판',
    favMark: '즐겨찾기',
    favEdit: '즐겨찾기 편집',
    favEditShort: '편집',
    favEditHint: '≡ 를 끌거나 ↑↓ 로 순서를 바꿔요. 맨 위가 줄 맨 앞이에요.',
    favEditEmpty: '담은 게시판이 없어요. 게시판 제목 옆 ☆ 를 눌러 담아요.',
    favDone: '완료',
    favGuide: '☆ 를 누르면 이 줄이 내 즐겨찾기로 바뀌어요',
    favAdded: '즐겨찾기에 담았어요 — 메뉴 둘째 줄에서 바로 갈 수 있어요',
    favRemoved: '즐겨찾기에서 뺐어요',
    favLimit: '즐겨찾기는 {max}개까지 담을 수 있어요. 편집에서 하나를 빼고 담아 주세요.',
    favSaveFailed: '즐겨찾기를 저장하지 못했어요. 잠시 후 다시 해 주세요.',
    favAddLabel: '「{name}」 즐겨찾기에 담기',
    favRemoveLabel: '「{name}」 즐겨찾기에서 빼기',
    favDragLabel: '「{name}」 끌어서 순서 바꾸기',
    favUpLabel: '「{name}」 위로',
    favDownLabel: '「{name}」 아래로',
    gridLabel: '게시판 모음',
    gridCollapse: '게시판 접기',
    gridExpand: '게시판 펼치기',

    // 전체 화면 메뉴(`/menu` — 모바일 하단 탭 「메뉴」)
    shortcutsTitle: '바로 가기',
    pageSeoDescription: '{site}의 메뉴와 모든 게시판이에요.',
};
