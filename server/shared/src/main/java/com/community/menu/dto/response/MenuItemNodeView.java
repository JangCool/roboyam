package com.community.menu.dto.response;

import com.community.menu.dto.MenuNameArt;
import java.util.Map;

/**
 * 공개 메뉴의 항목 — user-web {@code MenuItemNode}.
 *
 * @param id        노드 ID(문자열). 관리자 미리보기의 저장 전 노드는 null
 * @param type      연결 유형({@code BOARD}·{@code BUILTIN}·{@code PATH}·{@code URL})
 * @param key       {@code BUILTIN} 의 앱 화면 키, 그 밖에는 null
 * @param label     이름 — 비어 있던 항목은 대상 이름
 * @param nameEn    영문명(없으면 null)
 * @param board     {@code BOARD} 항목에만 있다
 * @param extra     유형이 더 실어 보낸 칸({@code URL} 의 {@code external}). 없으면 null
 * @param divider   상단 가로 메뉴 첫 줄에서 이 항목 옆의 구분선 {@code NONE} · {@code BEFORE} · {@code AFTER}
 * @param shortcut  바로가기 — 다른 묶음에 진짜 자리가 있는 게시판 줄(menu-shortcut-contract). 나머지 칸은 일반 게시판 항목과 같다. 그 밖에는 false
 * @param textColor 글자 색 — null = 기본, 게시판 표시색 12색 키 또는 {@code #RRGGBB}(V186)
 * @param bold      굵게(V186)
 * @param badge     이름 옆 배지 글자(4자까지) — 없으면 null(V186)
 * @param nameArt   이름 그림(V258) — 이름 모양 LOGO 이고 그림이 있을 때만, 그 밖에는 null. 화면은 영문명을 보이는 언어면 보통 글자로 그린다
 * @param logoOrder 로고 옆 메뉴 순서(V291) — null = 로고 옆 아님, 1부터(최상위 항목만). 보는 사람에게 안 보이는 항목이 빠지면 번호가 비어 있을 수 있다(차례로만 쓴다)
 * @param icon      아이콘(V306) — null = 없음(점 그대로), Tabler 선 아이콘 이름({@code MenuItemIcons.ALL}). 색은 점 색과 같다(게시판 항목은 게시판 표시색)
 * @param dotColor  점 색(V303) — null = 없음, 13색 키 또는 {@code #RRGGBB}. 운영자가 고른 값 그대로(게시판 항목은 화면이 게시판 색을 먼저 쓴다)
 */
public record MenuItemNodeView(String id, String kind, String type, String key, String label, String nameEn, String path, boolean matchPrefix,
                               boolean newTab, boolean mobileTab, MenuBoardView board, Map<String, Object> extra, String divider,
                               boolean shortcut, String textColor, boolean bold, String badge, MenuNameArt nameArt, Integer logoOrder, String dotColor, String icon)
        implements MenuNodeView {
}
