package com.community.menu.dto.response;

import com.community.menu.dto.MenuNameArt;
import tools.jackson.databind.JsonNode;

/**
 * 항목 — admin-web {@code MenuItemDto}. 모르는 유형은 {@code targetType}·{@code targetId}·{@code targetKey}·{@code settings} 를 저장된 그대로 돌려준다.
 *
 * @param divider     상단 가로 메뉴 첫 줄 구분선 {@code NONE} · {@code BEFORE} · {@code AFTER}
 * @param resolved 서버가 본 상태({@code OK}·{@code BOARD_INACTIVE}·{@code SALES_OFF}·{@code TARGET_MISSING}·{@code UNKNOWN_TYPE}) — 화면 타입에는 없는 덧붙임 칸이다(화면은 스스로 계산한다)
 * @param shortcut 바로가기 — 다른 묶음에 진짜 자리가 있는 게시판 항목(menu-shortcut-contract). 그 밖에는 false
 * @param textColor 글자 색 — null = 기본, 12색 키 또는 {@code #RRGGBB}(V186)
 * @param bold     굵게(V186)
 * @param badge    이름 옆 배지 글자 — 없으면 null(V186)
 * @param nameStyle 이름 모양 {@code TEXT} · {@code LOGO}(V258)
 * @param nameArt  이름 그림 {@code {d, w, h, em, sw}} — {@code LOGO} 일 때만, 그 밖에는 null(V258)
 * @param logoOrder 로고 옆 메뉴 순서(V291) — null = 로고 옆 아님, 1..n(최상위 항목만, 저장 때 정규화된 값)
 * @param icon      아이콘(V306) — null = 없음, Tabler 선 아이콘 이름
 * @param dotColor  점 색(V303) — null = 없음, 13색 키 또는 {@code #RRGGBB}
 */
public record MenuItemView(String id, String kind, String label, String nameEn, boolean visible, String audience, String minGrade, String targetType,
                           String targetId, String targetKey, JsonNode settings, boolean mobileTab, String divider, Resolved resolved,
                           boolean shortcut, String textColor, boolean bold, String badge, String nameStyle, MenuNameArt nameArt, Integer logoOrder, String dotColor, String icon)
        implements MenuTreeNodeView {

    /** 서버가 본 항목 상태 */
    public record Resolved(String status) {
    }
}
