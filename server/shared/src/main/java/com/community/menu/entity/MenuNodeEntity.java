package com.community.menu.entity;

import com.community.menu.dto.MenuNode;
import com.community.menu.service.MenuSettingsJson;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 메뉴 노드 하나 — V43__menus.sql 의 {@code menu_nodes}. 트리 저장은 그룹의 노드를 모두 지우고 다시 넣는다(전체 교체)라 고치는 도메인 메서드가 없다.
 * 화면과 주고받는 모양은 {@link MenuNode} 이고 이 엔티티는 저장 형태일 뿐이다.
 */
@Entity
@Table(name = "menu_nodes")
public class MenuNodeEntity {

    @Id
    private Long id;

    private String setKey;
    private Long parentId;
    private String kind;
    private int sortOrder;
    private String label;
    private String nameEn;
    private boolean visible;
    private String audience;
    private String minGrade;
    private boolean collapsible;
    private boolean collapsed;
    private boolean autoAdd;
    private String targetType;
    private String targetId;
    private String targetKey;

    /** 유형별 설정 JSON 글자(모르는 유형은 받은 그대로) */
    @JdbcTypeCode(SqlTypes.JSON)
    private String settings;

    private boolean mobileTab;

    /** 상단 메뉴 첫 줄 구분선 NONE · BEFORE · AFTER(V105) */
    private String divider;

    // description 칸(V105 항목 설명)은 더 읽고 쓰지 않는다(V279 삭제 예정)

    /** 연결이 있는 폴더의 상단 탭 동작 NAVIGATE_OPEN · NAVIGATE — 항목·연결 없는 폴더는 null(V107) */
    private String linkClick;

    /** 바로가기 — 다른 묶음에 진짜 자리가 있는 게시판(BOARD 항목만, V167) */
    private boolean shortcut;

    /** 글자 색 — null = 기본, 12색 키 또는 #RRGGBB(V186) */
    private String textColor;

    /** 굵게(V186) */
    private boolean bold;

    /** 이름 옆 배지 글자 — null = 없음(V186) */
    private String badge;

    /** 이름 모양 TEXT · LOGO(V258) — 폴더·그림 없는 항목은 TEXT */
    private String nameStyle;

    /** 이름 그림 JSON {d,w,h,em,sw} — LOGO 항목만, 그 밖에는 null(V258) */
    @JdbcTypeCode(SqlTypes.JSON)
    private String nameArt;

    /** 로고 옆 메뉴 순서 — null = 로고 옆 아님, 1부터(최상위 항목만, V291) */
    private Integer logoOrder;

    /** 점 색 — null = 없음, 13색 키 또는 #RRGGBB(항목만, V303) */
    private String dotColor;

    /** 아이콘 — null = 없음, Tabler 선 아이콘 이름(항목만, V306) */
    private String icon;

    protected MenuNodeEntity() {
    }

    /** 정리·검사를 마친 노드를 저장 형태로 — 하위 노드는 부르는 쪽이 따로 넣는다 */
    public static MenuNodeEntity of(long id, String setKey, Long parentId, int sortOrder, MenuNode node) {
        MenuNodeEntity entity = new MenuNodeEntity();
        entity.id = id;
        entity.setKey = setKey;
        entity.parentId = parentId;
        entity.kind = node.kind();
        entity.sortOrder = sortOrder;
        entity.label = node.label();
        entity.nameEn = node.nameEn();
        entity.visible = node.visible();
        entity.audience = node.audience();
        entity.minGrade = node.minGrade();
        entity.collapsible = node.collapsible();
        entity.collapsed = node.collapsed();
        entity.autoAdd = node.autoAdd();
        entity.targetType = node.targetType();
        entity.targetId = node.targetId();
        entity.targetKey = node.targetKey();
        entity.settings = MenuSettingsJson.write(node.settings());
        entity.mobileTab = node.mobileTab();
        entity.divider = node.divider();
        entity.linkClick = node.hasFolderLink() ? node.linkClick() : null;
        entity.shortcut = node.isItem() && node.shortcut();
        entity.textColor = node.textColor();
        entity.bold = node.bold();
        entity.badge = node.badge();
        // 그림은 LOGO 항목만 — 폴더·TEXT 는 그림을 두지 않는다(DB CHECK ck_menu_nodes_name_art)
        boolean art = node.drawsNameArt();
        entity.nameStyle = art ? MenuNode.NAME_STYLE_LOGO : MenuNode.NAME_STYLE_TEXT;
        entity.nameArt = art ? MenuSettingsJson.writeNameArt(node.nameArt()) : null;
        // 로고 옆은 최상위 항목만(DB CHECK ck_menu_nodes_logo_order)
        entity.logoOrder = node.isItem() && parentId == null ? node.logoOrder() : null;
        entity.dotColor = node.isItem() ? node.dotColor() : null;
        entity.icon = node.icon(); // 항목 · 폴더(V339 — 그룹 이름 앞 아이콘) 모두
        return entity;
    }

    /** 저장 형태 → 노드(하위 없음) */
    public MenuNode toNode() {
        return new MenuNode(id, kind, label, nameEn, visible, audience, minGrade, collapsible, collapsed, autoAdd, targetType, targetId, targetKey,
                MenuSettingsJson.read(settings), mobileTab, java.util.List.of(), divider, linkClick, shortcut, textColor, bold, badge, nameStyle,
                MenuSettingsJson.readNameArt(nameArt), logoOrder, dotColor, icon);
    }

    public Long getId() {
        return id;
    }

    public String getSetKey() {
        return setKey;
    }

    public Long getParentId() {
        return parentId;
    }

    public String getKind() {
        return kind;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public boolean isAutoAdd() {
        return autoAdd;
    }
}
