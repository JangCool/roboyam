/**
 * 메뉴 관리 API 가 주고받는 모양 — 공개 사이트 메뉴(메뉴 그룹 · 그룹별 트리)와 관리자 사이트 메뉴. API 목록은 `useMenuApi.ts` 머리말, 서버 DTO 는 `server/admin/.../menu/dto/**`.
 * ⚠ ID 는 모두 문자열이다(Snowflake 64비트). 저장 전 새 노드는 `id: null`.
 *
 * 공개 사이트가 받는 `GET /api/menu?set=main` 응답(user-web `useMenuApi.types.ts` 의 `MenuResponse`)은 이 트리를 **서버가 보는 사람 기준으로 걸러** 만든다:
 * 폴더(`FOLDER`)는 거기서 `kind: 'GROUP'` 이고 `collapsible`·`collapsed` 를 그대로 싣는다. 항목은 `type`(=`targetType`)·`key`(=`targetKey`)·`label`(비면 대상 이름)·`path`·`matchPrefix`·`newTab`·`mobileTab`·`board`·`extra` 로 바뀐다.
 */
import type { AdminMenuMode } from '~/utils/util-admin-menu';

// ── 공개 사이트 메뉴: 메뉴 그룹 ─

/** 메뉴 그룹의 위치·용도 — 좌측 사이드(기본 내비게이션) · 마이페이지 사이드 · 공동구매 영역 사이드 · 사용자 정의(화면 코드가 key 로 불러 씀) */
export type MenuPlacement = 'SIDE' | 'MYPAGE' | 'GROUP_BUY' | 'CUSTOM';

/** 메뉴 그룹(메뉴 세트) 하나 — 각 그룹이 독립된 트리를 가진다 */
export interface MenuSet {
    /** 코드 — `^[a-z][a-z0-9-]*$` 2~30자, 만든 뒤 바꿀 수 없다(유일) */
    key: string;
    /** 이름 1~20자 */
    name: string;
    nameEn: string | null;
    placement: MenuPlacement;
    enabled: boolean;
    /** 설명(선택, 100자) */
    description: string | null;
    /** 기본 그룹 — 지우거나 key 를 바꿀 수 없다 */
    system: boolean;
    /** 트리의 노드 수(하위 포함) */
    nodeCount: number;
    updatedAt: string | null;
}

/** `POST /api/admin/menu-sets` 요청 */
export interface MenuSetCreateRequest {
    key: string;
    name: string;
    nameEn: string | null;
    placement: MenuPlacement;
    enabled: boolean;
    description: string | null;
}

/** `PUT /api/admin/menu-sets/{key}` 요청 — key 는 주소에 있고 바꿀 수 없다 */
export type MenuSetUpdateRequest = Omit<MenuSetCreateRequest, 'key'>;

// ── 공개 사이트 메뉴: 트리 ─

/** 보이는 대상 — 모두 · 비로그인만 · 로그인 · 등급 이상(`minGrade`) · 게시판 매니저·스텝(게시판 매니저·스텝을 하나라도 맡은 회원) */
export type MenuAudience = 'ALL' | 'GUEST' | 'MEMBER' | 'GRADE_MIN' | 'STAFF';

/**
 * 구분선 — 공개 사이트 상단 가로 메뉴(첫 줄)에서 이 노드의 왼쪽(`BEFORE`)·오른쪽(`AFTER`)에 세로 줄을 긋는다. 최상위 노드에서만 뜻이 있고 세로 메뉴·햄버거에서는 쓰지 않는다.
 * 서버 `menu_nodes.divider`(V105) — 요청에서 빠지면 `NONE`.
 */
export type MenuDivider = 'NONE' | 'BEFORE' | 'AFTER';

/** 연결이 있는 폴더의 상단 탭을 누르면 — `NAVIGATE_OPEN` 이동하고 그 폴더 하위 메뉴도 연다(기본) · `NAVIGATE` 이동만 한다(가는 곳이 그 폴더 안이면 지금 있는 곳 규칙으로 하위 메뉴가 보인다) */
export type MenuLinkClick = 'NAVIGATE_OPEN' | 'NAVIGATE';

/** 화면이 아는 연결 유형. 응답에 다른 값이 오면 화면은 「알 수 없는 유형」으로 보이고 그대로 돌려보낸다 */
export type MenuKnownTargetType = 'BOARD' | 'BUILTIN' | 'PATH' | 'URL' | 'GADGET_PAGE';

interface MenuNodeBase {
    /** 저장 전 새 노드는 null */
    id: string | null;
    /** 이름 — 항목은 비우면(`null`·빈 글자) 대상 이름을 따른다 */
    label: string | null;
    nameEn: string | null;
    visible: boolean;
    audience: MenuAudience;
    /** `GRADE_MIN` 일 때의 등급 키. 그 밖에는 null */
    minGrade: string | null;
    /** 구분선(서버가 늘 준다, 새 노드는 `NONE`) */
    divider: MenuDivider;
    /**
     * 글자 색 — null 기본 · 12색 프리셋 이름(`BoardColor`, 서버 `BoardFields.COLORS`) · `#RRGGBB`(직접 고른 색, 서버가 대문자로 정리). 이름 앞 점(●)의 게시판 표시색과 따로다.
     * 서버 `menu_nodes.text_color`(shared V186) — 폴더·항목 모두 실린다(폴더 창·항목 창에서 고친다). 잘못된 값은 400 `fields["nodes[i]….textColor"]`. 옛 응답이면 없음 = 기본(menu-contract 「메뉴 항목 글자 색·강조」).
     */
    textColor?: string | null;
    /** 이름을 굵게 — 서버 `menu_nodes.bold`(기본 false). 옛 응답이면 없음 = false */
    bold?: boolean;
    /** 이름 뒤 배지 글자 1~4자(코드포인트) — 배지 색 = 글자 색(기본이면 주 색). 서버 `menu_nodes.badge`(앞뒤 공백 정리, 빈 값 null). 5자 이상은 400 `…badge` */
    badge?: string | null;
}

/** 폴더 — 이름과 하위 노드, 그리고 이름을 누르면 가는 곳(선택). 깊이 3 까지 */
export interface MenuFolderDto extends MenuNodeBase {
    kind: 'FOLDER';
    /** 접을 수 있는가 */
    collapsible: boolean;
    /** 처음에 접힌 채인가(`collapsible` 일 때만 뜻이 있다) */
    collapsed: boolean;
    /** 새 게시판 자동 추가 폴더 — `SIDE` 그룹에서만, 한 그룹 안에서 한 폴더만 */
    autoAdd: boolean;
    /**
     * 폴더 이름을 누르면 가는 곳(선택, 서버 shared V107 `menu_nodes` 의 같은 칸 + `link_click`) — 항목과 같은 칸·같은 검사(서버 `MenuTreeValidator.folderLink`, 오류 경로도 항목과 같은 꼴)(`BOARD`·`BUILTIN`·`PATH`·`URL`). 연결이 없으면 네 칸 모두 null.
     * 한 그룹 안 한 번 규칙(게시판·앱 화면)과 로그인 필요 화면의 보이는 대상 규칙은 폴더 연결에 걸지 않는다 — 방문자가 그 대상을 볼 수 없으면 공개 응답에서 폴더는 이름만 남는다.
     */
    targetType?: MenuKnownTargetType | null;
    targetId?: string | null;
    targetKey?: string | null;
    settings?: Record<string, unknown> | null;
    /** 연결이 있을 때 공개 사이트 상단 첫 줄의 폴더 탭을 누르면 — 이동하고 하위 메뉴도 열기(기본) · 이동만. 연결이 없으면 null. 연결이 있는데 빠지면 서버가 `NAVIGATE_OPEN` 으로 저장한다 */
    linkClick?: MenuLinkClick | null;
    /** 그룹 이름 앞 아이콘(V339 — 항목의 `icon` 과 같은 목록·검사). 옛 응답이면 없음 = null */
    icon?: string | null;
    children: MenuNodeDto[];
}

/** 항목 — 연결 대상이 있는 끝 노드. 깊이 4 까지 */
export interface MenuItemDto extends MenuNodeBase {
    kind: 'ITEM';
    /** 연결 유형(`MenuKnownTargetType` 또는 화면이 모르는 새 유형) */
    targetType: string;
    /** `BOARD` 의 게시판 ID · `GADGET_PAGE` 의 가젯 페이지 ID */
    targetId: string | null;
    /** `BUILTIN` 의 앱 화면 키(`UtilMenu.BUILTINS`) — 화면에서는 `PATH`·`GADGET_PAGE` 와 함께 「사이트 화면」 하나로 보인다 */
    targetKey: string | null;
    /** 유형별 설정 — `PATH`: `{ path, newTab }` · `URL`: `{ href, newTab }` · 그 밖에는 null(모르는 유형은 받은 그대로) */
    settings: Record<string, unknown> | null;
    /** 모바일 상단 탭 — `SIDE` 그룹에서만, 그룹당 10개까지 */
    mobileTab: boolean;
    /**
     * 서버가 본 항목 상태(트리 응답에만 있다, 서버 `MenuItemView.Resolved`) — 화면은 같은 규칙(`UtilMenu.itemStatus`)으로 스스로 계산하고
     * 저장 요청에는 싣지 않는다(`UtilMenu.toDto` 가 다시 만든다). 값은 `UtilMenu` 의 `MenuItemStatus` 와 같다.
     */
    resolved?: { status: 'OK' | 'BOARD_INACTIVE' | 'SALES_OFF' | 'TARGET_MISSING' | 'UNKNOWN_TYPE' } | null;
    /**
     * 바로가기 — 다른 묶음(폴더)에 진짜 자리가 있는 게시판을 이 묶음에도 보이게 둔 항목(`BOARD` 만, 「다른 묶음에도 보이기」). 빠지면 false.
     * 서버 계획: 유일 색인 `ux_menu_nodes_board` 를 바로가기 아닌 항목(진짜 자리)에만 건다 — 진짜 자리는 하나, 바로가기는 여러 묶음. 게시판의 소속 묶음은 진짜 자리 기준.
     * 규칙(서버 `MenuTreeValidator`): 폴더 안에만 · 같은 그룹에 진짜 자리가 있어야 · 진짜 자리와 같은 폴더·같은 폴더 두 번 불가 · 모바일 탭 false. 서버 연결됨(2026-11-08, shared V167) — 응답은 늘 싣는다.
     */
    shortcut?: boolean;
    /**
     * 이름 모양 — `TEXT` 보통 글자(기본) · `LOGO` 로고 글꼴 그림(achu-page-contract). 응답에 없으면 `TEXT`
     */
    nameStyle?: MenuNameStyle;
    /** 이름 그림 — `LOGO` 일 때 저장 전에 화면이 이름으로 만들어 보낸다(`useMenuNameArt`). `TEXT` 면 null */
    nameArt?: MenuNameArt | null;
    /**
     * 로고 옆 순서(서버 `menu_nodes.logo_order`, V291 — menu-logo-side-contract) — null = 로고 옆 아님, 1..n = 로고 옆 줄의 차례.
     * 최상위 항목만(폴더·폴더 안 항목은 400 `logoOrder`), 묶음당 5개까지(넘으면 400). 서버가 (logoOrder, 트리 차례)로 1..n 으로 다시 매겨 저장한다. 옛 응답이면 없음 = null
     */
    logoOrder: number | null;
    /**
     * 점 색(서버 `menu_nodes.dot_color`, shared V303) — 게시판이 아닌 항목(사이트 화면 · 외부 링크)의 이름 앞 점(●) 색. null = 점 없음.
     * 값 규칙은 `textColor` 와 같다(13색 키 · `#RRGGBB`, 틀리면 400 `dotColor`). 게시판 항목은 공개 메뉴가 게시판 표시색을 먼저 쓰므로 화면은 null 로 보낸다. 옛 응답이면 없음 = null
     */
    dotColor?: string | null;
    /**
     * 이름 앞 아이콘(서버 `menu_nodes.icon` — 사용자 2026-12-08 「멘탈회복센터는 하트비트」) — 정해진 Tabler 선 아이콘 이름(`MENU_ICONS`, 서버 `MenuItemIcons`)만, 있으면 공개 메뉴가 점(●) 대신 그린다(색은 점과 같은 색).
     * 목록 밖이면 400 `icon`. 옛 응답이면 없음 = null
     */
    icon?: string | null;
}

/**
 * 메뉴 이름 그림 — 이름을 캐릭터 로고 글꼴(개구체 Gaegu 700)로 굳힌 패스. `d` 는 (0,0)~(w,h) 안의 채움 패스(소수 한 자리),
 * `em` 은 공개 메뉴에서 그릴 높이(글자 크기 배수), `sw` 는 같은 색 테두리 두께(viewBox 단위 — 획을 두껍게)
 */
export interface MenuNameArt {
    d: string;
    w: number;
    h: number;
    em: number;
    sw: number | null;
}

/** 메뉴 항목 이름 모양 — 보통 글자 · 로고 글꼴 그림 */
export type MenuNameStyle = 'TEXT' | 'LOGO';

export type MenuNodeDto = MenuFolderDto | MenuItemDto;

/** `GET·PUT /api/admin/menu-sets/{key}/tree` 응답 */
export interface MenuTreeResponse {
    set: MenuSet;
    nodes: MenuNodeDto[];
    /** 저장할 때 그대로 돌려보낸다(서버는 숫자 문자열 — 화면은 뜻을 읽지 않는다) — 그사이 다른 사람이 저장했거나 게시판을 만들거나 지웠으면 409 `MENU_VERSION_CONFLICT` */
    version: string;
    /** 이 운영자가 저장할 수 있는가(`layout.settings`) — false 면 화면은 읽기 전용 */
    editable: boolean;
}

/** `PUT /api/admin/menu-sets/{key}/tree` 요청 — 트리 전체 교체 */
export interface MenuTreeSaveRequest {
    version: string;
    nodes: MenuNodeDto[];
}

/** 고를 수 있는 게시판 */
export interface MenuBoardOption {
    id: string;
    slug: string;
    name: string;
    nameEn: string | null;
    /** 꺼진 게시판 — 메뉴에 넣을 수는 있지만 방문자에게 안 보인다 */
    active: boolean;
    /** 성인 전용 게시판(adult-board-contract — 19금 전용 가젯이 고르는 게시판). 옛 서버 응답에는 칸이 없을 수 있다 */
    adultOnly?: boolean;
}

/** 보이는 대상의 등급(서열 순서) */
export interface MenuGradeOption {
    gradeKey: string;
    label: string;
    /** 1 이 기본 등급 */
    level: number;
}

/** 고를 수 있는 가젯 페이지(연결 유형 `GADGET_PAGE`, `targetId` = `id` — 영문 주소가 바뀌어도 따라간다. 공개 주소 `/p/{key}`) */
export interface MenuGadgetPageOption {
    id: string;
    key: string;
    name: string;
    nameEn: string | null;
    /** 공개 주소 — 시스템 페이지 `TIPS` 는 `/tips`, 나머지는 `/p/{key}`(서버가 정한다 — tips-contract 「/tips 레이아웃 편집」) */
    path: string;
    /** 시스템 페이지 종류(팁·강좌·사용기 `TIPS`) — 일반 페이지는 null */
    systemPage: 'TIPS' | null;
}

/** `GET /api/admin/menu/target-options?set=` 응답 — 대상 고르기·상태 계산·미리보기에 쓰는 값 한 번에 */
export interface MenuTargetOptions {
    boards: MenuBoardOption[];
    /** 가젯 페이지(만든 차례, 2026-10-29) — 연결 유형 `GADGET_PAGE` */
    gadgetPages: MenuGadgetPageOption[];
    grades: MenuGradeOption[];
    /** 공동구매 판매 스위치 — 꺼지면 `GROUP_BUYS` 계열 앱 화면 항목은 방문자에게 안 보인다 */
    salesEnabled: boolean;
}

// ── 관리자 사이트 메뉴 ─

/** 묶음(구획 제목, 주소 없음) · 부모 항목(하위 화면을 펼침, 주소 없음) · 화면 항목(관리자 화면 또는 외부 링크) */
export type AdminMenuConfigKind = 'SECTION' | 'FOLDER' | 'SCREEN';

/** 관리자 메뉴 항목의 연결 유형 */
export type AdminMenuTargetType = 'ADMIN_SCREEN' | 'URL';

export interface AdminMenuConfigNodeDto {
    id: string | null;
    kind: AdminMenuConfigKind;
    /** 기본 이름의 i18n 키 — 지금 메뉴 정의에서 옮긴 묶음·부모 항목에만 있다(운영자가 만든 것은 null, 이름이 필수) */
    labelKey: string | null;
    /** 한국어 이름 덮어쓰기 — 비우면 기본 이름(화면 항목은 화면의 기본 이름) */
    label: string | null;
    labelEn: string | null;
    /** primeicons 클래스 — 부모 항목 아래의 하위 화면은 없다 */
    icon: string | null;
    visible: boolean;
    /** `SCREEN` 만 */
    targetType: AdminMenuTargetType | null;
    /** `ADMIN_SCREEN` 의 화면 키(`UtilAdminMenu.ITEMS` 의 잎 항목 key) */
    targetKey: string | null;
    /** `URL` 만 — `{ href, newTab }` */
    settings: { href: string; newTab: boolean } | null;
    /** `URL` 만 — 고르면 그 권한이 있는 운영자에게만 보인다. 화면 항목의 권한은 화면이 정해 여기 오지 않는다 */
    permission: string | null;
    /** `SECTION`·`FOLDER` 만(없으면 null) */
    children: AdminMenuConfigNodeDto[] | null;
}

/** `GET·PUT /api/admin/admin-menu` 응답 — 두 모드를 한 번에 */
export interface AdminMenuConfigResponse {
    modes: Record<AdminMenuMode, AdminMenuConfigNodeDto[]>;
    version: string;
    /** 이 운영자가 저장할 수 있는가(`admin-menu.manage`) */
    editable: boolean;
}

/** `PUT /api/admin/admin-menu` 요청 — 두 모드 전체 교체 */
export interface AdminMenuConfigSaveRequest {
    version: string;
    modes: Record<AdminMenuMode, AdminMenuConfigNodeDto[]>;
}
