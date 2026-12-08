package com.community.menu.dto;

import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * 메뉴 트리의 노드 하나 — 저장된 트리(DB), 저장 요청(정리·검사한 것), 미리보기 입력이 모두 이 모양이다. 공개 응답·관리자 응답은 이것으로 만든다.
 *
 * @param id         노드 ID. 저장 전 새 노드는 null
 * @param kind       {@code FOLDER} · {@code ITEM}
 * @param label      이름(항목은 null = 대상 이름)
 * @param audience   {@code ALL} · {@code GUEST} · {@code MEMBER} · {@code GRADE_MIN} · {@code STAFF}
 * @param minGrade   {@code GRADE_MIN} 일 때의 등급 키. 그 밖에는 null
 * @param targetType 항목의 연결 유형(모르는 유형도 그대로). 폴더는 선택 연결의 유형(화면이 아는 유형만) 또는 null(연결 없음)
 * @param targetId   {@code BOARD} 의 게시판 ID(글자). 모르는 유형의 값도 그대로
 * @param targetKey  {@code BUILTIN} 의 앱 화면 키. 모르는 유형의 값도 그대로
 * @param settings   유형별 설정 — {@code PATH} {@code {path,newTab}} · {@code URL} {@code {href,newTab}} · 모르는 유형은 받은 그대로 · 그 밖에는 null
 * @param children   하위 노드(폴더만, 항목은 빈 목록)
 * @param divider    상단 가로 메뉴 첫 줄에서 이 노드 옆의 세로 구분선 {@code NONE} · {@code BEFORE} · {@code AFTER}(null 은 {@code NONE})
 * @param linkClick  연결이 있는 폴더의 상단 첫 줄 탭을 누를 때 {@code NAVIGATE_OPEN}(이동하고 하위 메뉴도 열기) · {@code NAVIGATE}(이동만).
 *                   항목·연결 없는 폴더는 null
 * @param shortcut   바로가기 — 같은 그룹의 다른 묶음(폴더)에 진짜 자리가 있는 게시판을 이 묶음에도 보이게 둔 {@code BOARD} 항목(menu-shortcut-contract).
 *                   게시판의 소속 묶음은 진짜 자리(바로가기 아닌 항목)가 정한다. 폴더·그 밖의 항목은 false
 * @param textColor  글자 색(V186) — null = 기본, 게시판 표시색 12색 키({@code BoardFields.COLORS}) 또는 {@code #RRGGBB}(대문자). 폴더·항목 모두
 * @param bold       굵게(V186)
 * @param badge      이름 옆 배지 글자(V186) — null = 없음, 코드포인트 {@value MenuLimits#BADGE_MAX}개까지
 * @param nameStyle  이름 모양(V258) {@code TEXT}(null 도 이것) · {@code LOGO}(항목만 — 이름 자리에 {@code nameArt} 그림)
 * @param nameArt    이름 그림(V258) — {@code LOGO} 항목만, 그 밖에는 null
 * @param logoOrder  로고 옆 메뉴 순서(V291) — null = 로고 옆 아님, 1부터 = 로고 옆 차례. 최상위 항목만(폴더·폴더 안 항목은 null), 한 묶음에
 *                   {@code MenuLimits.LOGO_SIDE_MAX}개까지 — 검사({@code MenuTreeValidator})가 1..n 으로 다시 매긴다
 * @param icon       아이콘(V306) — null = 없음(점 그대로), Tabler 선 아이콘 이름({@code MenuItemIcons.ALL}). 항목만(폴더는 null)
 * @param dotColor   점 색(V303) — null = 없음, 글자 색과 같은 값 규칙(13색 키 또는 {@code #RRGGBB} 대문자). 항목만(폴더는 null) — 게시판 항목은 화면이 게시판 색을 먼저 쓴다
 */
public record MenuNode(Long id, String kind, String label, String nameEn, boolean visible, String audience, String minGrade, boolean collapsible,
                       boolean collapsed, boolean autoAdd, String targetType, String targetId, String targetKey, JsonNode settings, boolean mobileTab,
                       List<MenuNode> children, String divider, String linkClick, boolean shortcut, String textColor, boolean bold,
                       String badge, String nameStyle, MenuNameArt nameArt, Integer logoOrder, String dotColor, String icon) {

    public static final String FOLDER = "FOLDER";
    public static final String ITEM = "ITEM";

    /** 이름 모양 — 보통 글자(기본) */
    public static final String NAME_STYLE_TEXT = "TEXT";

    /** 이름 모양 — 로고 글꼴 그림(항목만, {@code nameArt} 필수) */
    public static final String NAME_STYLE_LOGO = "LOGO";

    /** 구분선 없음 */
    public static final String DIVIDER_NONE = "NONE";

    /** 폴더 연결 탭을 누르면 이동하고 하위 메뉴도 연다(기본) */
    public static final String LINK_CLICK_NAVIGATE_OPEN = "NAVIGATE_OPEN";

    /** 폴더 연결 탭을 누르면 이동만 한다 */
    public static final String LINK_CLICK_NAVIGATE = "NAVIGATE";

    public MenuNode {
        children = children == null ? List.of() : List.copyOf(children);
        divider = divider == null ? DIVIDER_NONE : divider;
        nameStyle = nameStyle == null ? NAME_STYLE_TEXT : nameStyle;
    }

    /** 아이콘이 없는 노드 — 검사({@code MenuTreeValidator})가 요청의 칸을 다시 붙인다 */
    public MenuNode(Long id, String kind, String label, String nameEn, boolean visible, String audience, String minGrade, boolean collapsible,
                    boolean collapsed, boolean autoAdd, String targetType, String targetId, String targetKey, JsonNode settings, boolean mobileTab,
                    List<MenuNode> children, String divider, String linkClick, boolean shortcut, String textColor, boolean bold,
                    String badge, String nameStyle, MenuNameArt nameArt, Integer logoOrder, String dotColor) {
        this(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey, settings, mobileTab,
                children, divider, linkClick, shortcut, textColor, bold, badge, nameStyle, nameArt, logoOrder, dotColor, null);
    }

    /** 점 색이 없는 노드 — 검사({@code MenuTreeValidator})가 요청의 칸을 다시 붙인다 */
    public MenuNode(Long id, String kind, String label, String nameEn, boolean visible, String audience, String minGrade, boolean collapsible,
                    boolean collapsed, boolean autoAdd, String targetType, String targetId, String targetKey, JsonNode settings, boolean mobileTab,
                    List<MenuNode> children, String divider, String linkClick, boolean shortcut, String textColor, boolean bold,
                    String badge, String nameStyle, MenuNameArt nameArt, Integer logoOrder) {
        this(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey, settings, mobileTab,
                children, divider, linkClick, shortcut, textColor, bold, badge, nameStyle, nameArt, logoOrder, null);
    }

    /** 로고 옆이 아닌 노드 — 검사({@code MenuTreeValidator})가 요청의 칸을 다시 붙인다 */
    public MenuNode(Long id, String kind, String label, String nameEn, boolean visible, String audience, String minGrade, boolean collapsible,
                    boolean collapsed, boolean autoAdd, String targetType, String targetId, String targetKey, JsonNode settings, boolean mobileTab,
                    List<MenuNode> children, String divider, String linkClick, boolean shortcut, String textColor, boolean bold,
                    String badge, String nameStyle, MenuNameArt nameArt) {
        this(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey, settings, mobileTab,
                children, divider, linkClick, shortcut, textColor, bold, badge, nameStyle, nameArt, null);
    }

    /** 이름 그림이 없는 노드(보통 글자) — 검사({@code MenuTreeValidator})가 요청의 칸을 다시 붙인다 */
    public MenuNode(Long id, String kind, String label, String nameEn, boolean visible, String audience, String minGrade, boolean collapsible,
                    boolean collapsed, boolean autoAdd, String targetType, String targetId, String targetKey, JsonNode settings, boolean mobileTab,
                    List<MenuNode> children, String divider, String linkClick, boolean shortcut, String textColor, boolean bold,
                    String badge) {
        this(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey, settings, mobileTab,
                children, divider, linkClick, shortcut, textColor, bold, badge, NAME_STYLE_TEXT, null);
    }

    /** 글자 색·강조가 없는 노드 — 검사({@code MenuTreeValidator})가 요청의 칸을 다시 붙인다 */
    public MenuNode(Long id, String kind, String label, String nameEn, boolean visible, String audience, String minGrade, boolean collapsible,
                    boolean collapsed, boolean autoAdd, String targetType, String targetId, String targetKey, JsonNode settings, boolean mobileTab,
                    List<MenuNode> children, String divider, String linkClick, boolean shortcut) {
        this(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey, settings, mobileTab,
                children, divider, linkClick, shortcut, null, false, null);
    }

    /** 바로가기가 아닌 노드 */
    public MenuNode(Long id, String kind, String label, String nameEn, boolean visible, String audience, String minGrade, boolean collapsible,
                    boolean collapsed, boolean autoAdd, String targetType, String targetId, String targetKey, JsonNode settings, boolean mobileTab,
                    List<MenuNode> children, String divider, String linkClick) {
        this(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey, settings, mobileTab,
                children, divider, linkClick, false);
    }

    /** 구분선·폴더 연결 탭 동작이 없는 노드(설치 프리셋·게시판 자동 추가·대상 정리) — 검사({@code MenuTreeValidator})가 요청의 칸을 다시 붙인다 */
    public MenuNode(Long id, String kind, String label, String nameEn, boolean visible, String audience, String minGrade, boolean collapsible,
                    boolean collapsed, boolean autoAdd, String targetType, String targetId, String targetKey, JsonNode settings, boolean mobileTab,
                    List<MenuNode> children) {
        this(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey, settings, mobileTab,
                children, DIVIDER_NONE, null);
    }

    public MenuNode withDivider(String newDivider) {
        return new MenuNode(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey, settings,
                mobileTab, children, newDivider, linkClick, shortcut, textColor, bold, badge, nameStyle, nameArt, logoOrder, dotColor, icon);
    }

    public boolean isFolder() {
        return FOLDER.equals(kind);
    }

    public boolean isItem() {
        return ITEM.equals(kind);
    }

    /** 연결 대상이 있는 폴더인가 */
    public boolean hasFolderLink() {
        return isFolder() && targetType != null;
    }

    public MenuNode withChildren(List<MenuNode> newChildren) {
        return new MenuNode(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey, settings,
                mobileTab, newChildren, divider, linkClick, shortcut, textColor, bold, badge, nameStyle, nameArt, logoOrder, dotColor, icon);
    }

    public MenuNode withAutoAdd(boolean value) {
        return new MenuNode(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, value, targetType, targetId, targetKey, settings,
                mobileTab, children, divider, linkClick, shortcut, textColor, bold, badge, nameStyle, nameArt, logoOrder, dotColor, icon);
    }

    public MenuNode withId(Long newId) {
        return new MenuNode(newId, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey, settings,
                mobileTab, children, divider, linkClick, shortcut, textColor, bold, badge, nameStyle, nameArt, logoOrder, dotColor, icon);
    }

    public MenuNode withShortcut(boolean value) {
        return new MenuNode(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey, settings,
                mobileTab, children, divider, linkClick, value, textColor, bold, badge, nameStyle, nameArt, logoOrder, dotColor, icon);
    }

    /** 글자 색·굵게·배지를 붙인다(정리를 마친 값) */
    public MenuNode withStyle(String newTextColor, boolean newBold, String newBadge) {
        return new MenuNode(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey, settings,
                mobileTab, children, divider, linkClick, shortcut, newTextColor, newBold, newBadge, nameStyle, nameArt, logoOrder, dotColor, icon);
    }

    /** 이름 모양·그림을 붙인다(정리를 마친 값 — TEXT 면 그림 null) */
    public MenuNode withNameArt(String newNameStyle, MenuNameArt newNameArt) {
        return new MenuNode(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey, settings,
                mobileTab, children, divider, linkClick, shortcut, textColor, bold, badge, newNameStyle, newNameArt, logoOrder, dotColor, icon);
    }

    /** 로고 옆 순서를 붙인다(정리를 마친 값 — null = 로고 옆 아님) */
    public MenuNode withLogoOrder(Integer newLogoOrder) {
        return new MenuNode(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey, settings,
                mobileTab, children, divider, linkClick, shortcut, textColor, bold, badge, nameStyle, nameArt, newLogoOrder, dotColor, icon);
    }

    /** 점 색을 붙인다(정리를 마친 값 — null = 없음) */
    public MenuNode withDotColor(String newDotColor) {
        return new MenuNode(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey, settings,
                mobileTab, children, divider, linkClick, shortcut, textColor, bold, badge, nameStyle, nameArt, logoOrder, newDotColor, icon);
    }

    /** 아이콘을 붙인다(정리를 마친 값 — null = 없음) */
    public MenuNode withIcon(String newIcon) {
        return new MenuNode(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey, settings,
                mobileTab, children, divider, linkClick, shortcut, textColor, bold, badge, nameStyle, nameArt, logoOrder, dotColor, newIcon);
    }

    /** 이름을 그림으로 그리는 항목인가(LOGO 이고 그림이 있음) */
    public boolean drawsNameArt() {
        return isItem() && NAME_STYLE_LOGO.equals(nameStyle) && nameArt != null;
    }

    /** 트리의 노드 수(하위 포함) */
    public static int count(List<MenuNode> nodes) {
        int total = 0;
        for (MenuNode node : nodes) {
            total += 1 + count(node.children());
        }
        return total;
    }
}
