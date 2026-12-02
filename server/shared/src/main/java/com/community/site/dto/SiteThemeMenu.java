package com.community.site.dto;

import java.util.List;

/**
 * 테마 하나의 메뉴 설정(운영자 값) — 칸마다 {@code THEME} 은 그 테마의 기본값을 따른다. 허용 값·테마 기본값은 {@code SiteThemeMenus}.
 * 관리자 응답은 모양 5칸을 {@code menuStyle} 로 묶고, 공개 응답({@code GET /api/site/theme})은 평평하게 낸다.
 * 예전 「최상위 항목 위치」({@code topItems}, LOGO · MENU)는 메뉴 항목별 「로고 옆에 두기」({@code menu_nodes.logo_order})로 바꾸며 뺐다(V291, menu-logo-side-contract).
 *
 * @param menuPosition TOP · LEFT · RIGHT · TOP_LEFT · TOP_RIGHT
 * @param barGroupIds  섞인 배치에서 상단 띠에 둘 최상위 그룹 ID(공개 메뉴 main 의 폴더 ID) — 비면 첫 그룹
 * @param menuWidth    CONTENT · FULL
 * @param menuOverflow SCROLLBAR · ARROWS
 * @param menuBold     메뉴 막대 글자 기본 굵게(V187) — 끄면 얇고 메뉴 항목의 「굵게」만 굵다. 테마 기본 따름(THEME)이 없는 켬·끔이다
 */
public record SiteThemeMenu(String menuPosition, List<String> barGroupIds, String menuWidth, String menuOverflow, Style style,
                            boolean menuBold) {

    public SiteThemeMenu {
        // 검사 전 요청 값에 null 이 섞일 수 있어 List.copyOf 대신 복사본을 감싼다(검사는 SiteThemeMenus.check)
        barGroupIds = barGroupIds == null ? List.of() : java.util.Collections.unmodifiableList(new java.util.ArrayList<>(barGroupIds));
    }

    /**
     * 메뉴 모양 5칸 — user-web {@code MENU_STYLE_VALUES} 와 같은 이름·값.
     * 예전 {@code menuGroupStyle}·{@code menuDescription} 은 게시판 즐겨찾기 배포로 뺐다(board-favorites-contract 「설정 정리」 — V278 NOT NULL 해제, V279 칸 삭제 예정).
     *
     * @param sideGroupStyle COLUMN · PICK
     * @param menuSize       NORMAL · COMPACT
     * @param mobileMenu     PICKED · MENU
     * @param stickyMenu     ON · OFF
     * @param mobileHeader   BRAND · PLAIN
     */
    public record Style(String sideGroupStyle, String menuSize, String mobileMenu, String stickyMenu, String mobileHeader) {
    }
}
