/**
 * 메뉴 설정 API 가 주고받는 모양 — `GET /api/menu` (docs/api-menu.md 5절).
 * ⚠ ID 는 모두 문자열이다(Snowflake 64비트). 숫자로 바꾸지 않는다.
 *
 * 서버가 보는 사람 기준으로 이미 걸러서(보이는 대상·꺼진 게시판·판매 스위치 꺼진 공동구매 …) 정렬까지 끝내 준다 —
 * 화면은 다시 거르거나 정렬하지 않는다. 모르는 칸(새 연결 유형의 `extra`)은 무시한다.
 */

/** 게시판 항목이 실어 오는 게시판 요약 — 메뉴 점 색(`color` 가 있을 때만)·투자 고지 표시·"지금 보는 곳" 판정(`slug`)에 쓴다 */
export interface MenuBoardRef {
    id: string;
    /** 게시판 코드 — `useCurrentBoard().slug` 와 맞춰 글 상세·글쓰기 화면에서도 이 항목을 밝힌다 */
    slug: string;
    /** 운영자가 고른 표시색(12색 프리셋 이름) 또는 null(색 없음 — 점을 그리지 않는다) */
    color: string | null;
    /** 투자 고지가 붙는 게시판인가 — 메뉴 이름·숨김·위치와 무관하게 게시판 설정이 정한다 */
    investmentNotice: boolean;
}

/**
 * 상단 가로 메뉴(첫 줄)에서 이 노드 옆에 긋는 세로 구분선 — `BEFORE` 왼쪽 · `AFTER` 오른쪽 · `NONE`(또는 없음) 없음. 운영자가 메뉴 구성에서 최상위 노드에 정한다(사용자 결정 2026-10-28).
 * 세로 메뉴·햄버거에서는 쓰지 않는다. 서버가 그룹·항목마다 준다(2026-10-29) — 개발 모드는 `?divider=<이름>:before|after,…` 로 덮어 미리 볼 수 있다(`useMenu`).
 */
export type MenuDivider = 'NONE' | 'BEFORE' | 'AFTER';

/** 연결 대상이 있는 끝 노드(게시판·앱 화면·외부 링크) */
export interface MenuItemNode {
    id: string;
    kind: 'ITEM';
    /** 연결 유형 — `BOARD` · `BUILTIN` · `URL`(외부 링크) (뒤에 더 생겨도 화면은 `path`·`label`·`newTab`·`extra` 만 그린다) */
    type: string;
    /** `BUILTIN` 의 앱 화면 키(`HOME`·`GROUP_BUYS`·`GROUPS_MINE`·`GROUPS_ALL`), 그 밖에는 null */
    key: string | null;
    /** 이미 용어·메뉴 구성이 반영된 글자 — 화면이 용어 표로 다시 만들지 않는다 */
    label: string;
    /** 선택 영문명 — 언어가 `en` 이고 비어 있지 않으면 `label` 대신 보인다(`UtilI18n.localizedName`). 서버가 아직 안 주거나 비었으면 null/없음 */
    nameEn?: string | null;
    path: string;
    /** true 면 그 아래 주소(`path/…`)도 이 항목이 밝다 */
    matchPrefix: boolean;
    newTab: boolean;
    /** 모바일 상단 탭에 올릴 항목인가(탭 순서는 `MenuResponse.mobileTabs` 가 정한다) */
    mobileTab: boolean;
    /**
     * 바로가기 — 다른 묶음에 진짜 자리가 있는 게시판을 이 묶음에도 보이게 둔 줄(`BOARD` 만, 운영자 「다른 묶음에도 보이기」). 모양·링크는 일반 게시판 항목과 같다.
     * 게시판의 소속 묶음(지금 있는 곳 묶음·글쓰기 게시판 고르기 묶음·게시판 모음·하단 커뮤니티 탭)은 바로가기가 아닌 항목(진짜 자리) 기준이다. 없으면 false.
     * 서버가 모든 항목에 늘 싣는다(일반 항목 false, 2026-11-08 — 서버 `MenuItemNodeView.shortcut`). 화면은 `UtilMenu.parse` 에서 `true` 일 때만 바로가기로 읽는다.
     */
    shortcut?: boolean;
    /** `BOARD` 항목에만 있다 */
    board?: MenuBoardRef | null;
    /** 유형이 더 실어 보낸 칸 — 있는 키만 그린다(모르는 키는 무시). `external: true` 면 작은 외부 링크 아이콘(`URL` 의 `https://` 주소). 없으면 null */
    extra?: Record<string, unknown> | null;
    /** 상단 가로 메뉴에서 옆에 긋는 구분선(`MenuDivider`) — 없으면 없음 */
    divider?: MenuDivider | null;
    /**
     * 메뉴 글자 색(운영자 「글자 색」) — null 기본 · 12색 프리셋 이름 · `#RRGGBB`(직접 고른 색). 이름 앞 점(●)의 게시판 표시색(`board.color`)과는 따로다.
     * 그릴 때 라이트·다크 짝으로 푼다(`UtilMenu.textStyle` → `UtilColor.cssPair`). 옛 응답이면 없음 = 기본(menu-contract 「메뉴 항목 글자 색·강조」)
     */
    textColor?: string | null;
    /**
     * 이름 앞 점(●) 색(운영자 「점 색」 — 게시판이 아닌 항목용, 사용자 2026-12-08 「공시 소식에도 색상」) — 값 규칙은 `textColor` 와 같다.
     * 게시판 항목은 게시판 표시색(`board.color`)이 먼저다. 옛 응답이면 없음 = 점 없음
     */
    dotColor?: string | null;
    /**
     * 이름 앞 아이콘(운영자 「아이콘」 — 사용자 2026-12-08 「진화 대피소는 비구름」) — 정해진 Tabler 선 아이콘 이름(`MENU_ICONS`)만, 있으면 점(●) 대신 그린다(색은 점과 같은 색).
     * 목록에 없는 값·옛 응답이면 없음 = 점 그대로
     */
    icon?: string | null;
    /** 이름을 굵게(운영자 「강조 › 굵게」) — 없으면 false */
    bold?: boolean;
    /** 이름 뒤 작은 배지 글자(1~4자, 운영자 「강조 › 배지」) — 배지 색 = 글자 색(기본이면 주 색). 없으면 null */
    badge?: string | null;
    /**
     * 이름 그림(운영자 「이름 모양 › 로고 글꼴 그림」 — `docs/features/achu-page-contract.md`) — 이름을 아이로빗 캐릭터 로고 글꼴(개구체 Gaegu 700)로 굳힌 SVG 패스.
     * 저장할 때 만들어 두므로 공개 사이트는 글꼴을 받지 않는다. 없으면(null·옛 응답) 보통 글자. 지금 언어가 영문명을 보일 때는 쓰지 않는다. 색은 글자 색을 따른다
     */
    nameArt?: MenuNameArt | null;
    /**
     * 로고 옆 순서(운영자 「로고 옆에 두기」 — menu-logo-side-contract) — null = 로고 옆 아님, 1부터 = 로고 옆 링크 줄의 차례. 최상위 항목(그룹 밖)에만 온다.
     * 로고 옆 항목은 막대·사이드·모바일 첫 줄에 다시 나오지 않는다(`UtilMenu.split`·`UtilMenu.withoutLogoItems`). 옛 응답이면 없음 → null 로 읽는다(`UtilMenu.parse`)
     */
    logoOrder: number | null;
}

/** 메뉴 이름 그림 — `d` 는 (0,0)~(w,h) 안의 채움 패스, `em` 은 그릴 높이(글자 크기의 배수), `sw` 는 같은 색 테두리 두께(viewBox 단위 — 캐릭터 로고처럼 획을 두껍게, 없으면 0) */
export interface MenuNameArt {
    d: string;
    w: number;
    h: number;
    em: number;
    sw?: number;
}

/** 폴더형 노드 — 이름과 아래 노드들, 그리고 이름을 누르면 가는 곳(선택) */
export interface MenuGroupNode {
    id: string;
    kind: 'GROUP';
    label: string;
    /**
     * 그룹 이름을 누르면 가는 곳(운영자가 폴더에 연결을 골랐고 이 사람이 그 대상을 볼 수 있을 때만 서버가 준다 — 서버 `MenuViewComposer.folderLink`, 못 보면 null) — 항목의 `path` 와 같은 모양.
     * 없으면(null) 이름은 펼치기·접기만 한다. 있으면 이름이 링크이고 펼치기·접기는 옆 화살표가 맡는다(세로 메뉴·상단 드롭다운). 지금 있는 곳 판정에는 쓰지 않는다.
     */
    path?: string | null;
    /** `path` 를 새 탭으로 여는가 */
    newTab?: boolean;
    /** 상단 첫 줄 그룹 탭을 누르면 — `NAVIGATE_OPEN` 이동하고 그 그룹 하위 메뉴도 연다(기본) · `NAVIGATE` 이동만(운영자가 폴더에서 고른다) */
    linkClick?: 'NAVIGATE_OPEN' | 'NAVIGATE';
    /** 항목의 `extra` 와 같다 — `external: true` 면 외부 링크 아이콘 */
    extra?: Record<string, unknown> | null;
    /** 선택 영문명 — `label` 의 영문명(없으면 null/없음) */
    nameEn?: string | null;
    /** 세로 메뉴·햄버거에서 제목을 눌러 접을 수 있는가(상단 가로 메뉴는 무시한다) */
    collapsible: boolean;
    /** 브라우저가 기억한 접힘이 없을 때의 처음 상태 */
    collapsed: boolean;
    /** 상단 가로 메뉴에서 이 그룹 이름 탭 옆에 긋는 구분선(`MenuDivider`) — 없으면 없음 */
    divider?: MenuDivider | null;
    /** 그룹 이름의 글자 색 — 항목의 `textColor` 와 같은 값·규칙(운영자가 폴더 창에서 고른다). 옛 응답이면 없음 = 기본 */
    textColor?: string | null;
    /** 그룹 이름을 굵게 — 항목의 `bold` 와 같다. 없으면 false */
    bold?: boolean;
    /** 그룹 이름 뒤 배지 글자(1~4자) — 항목의 `badge` 와 같다. 없으면 null */
    badge?: string | null;
    /** 그룹 이름 앞 아이콘(서버 V339 — 항목의 `icon` 과 같은 목록, 예: 상단 그룹 「AI·로봇」의 `ai-robot`). 있으면 이름 앞 그림 글자 대신 그린다. 없으면 null */
    icon?: MenuIconName | null;
    children: MenuNode[];
}

export type MenuNode = MenuGroupNode | MenuItemNode;

/** `GET /api/menu` 응답 */
export interface MenuResponse {
    nodes: MenuNode[];
    /** 모바일 상단 탭에 올릴 항목의 ID — 트리 깊이 우선 순서로 서버가 만든 배열이다(화면이 트리를 훑어 다시 계산하지 않는다) */
    mobileTabs: string[];
    /** 바뀌었는지 비교용 불투명 문자열 — 화면은 쓰지 않아도 된다 */
    version?: string;
}
