package com.community.menu.dto.request;

import com.community.menu.dto.MenuNameArt;
import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * 트리 저장·미리보기 요청의 노드 — admin-web {@code MenuFolderDto}·{@code MenuItemDto} 를 한 모양으로 받는다({@code kind} 로 가른다). 검사는 {@code MenuTreeValidator}.
 *
 * @param id       지금 그룹에 있는 노드 ID(문자열). 새 노드는 null — 그룹에 없는 ID 도 새 노드로 본다
 * @param kind     {@code FOLDER} · {@code ITEM}
 * @param settings 유형별 설정(모르는 유형은 받은 그대로 보존하려고 JSON 그대로 받는다)
 * @param divider  {@code NONE}(빠지면 이것) · {@code BEFORE} · {@code AFTER}
 * @param targetType  항목의 연결 유형. 폴더는 선택 연결(null·빈 값 = 연결 없음 — 나머지 연결 칸과 {@code linkClick} 은 버린다)
 * @param linkClick   연결이 있는 폴더의 상단 탭 동작 {@code NAVIGATE_OPEN}(빠지면 이것) · {@code NAVIGATE}. 항목·연결 없는 폴더는 무시한다
 * @param shortcut    바로가기({@code BOARD} 항목만, 빠지면 false — menu-shortcut-contract). 폴더는 무시한다
 * @param textColor   글자 색 — null·빈 값 = 기본, 12색 키({@code BoardFields.COLORS}) 또는 {@code #RRGGBB}(소문자는 대문자로 정리). 그 밖 400 {@code textColor}
 * @param bold        굵게(빠지면 false)
 * @param badge       이름 옆 배지 글자 — 앞뒤 공백 정리, 빈 값 = 없음, 4자 초과·제어 문자 400 {@code badge}
 * @param nameStyle   이름 모양(V258, 항목만) {@code TEXT}(빠지면 이것) · {@code LOGO}. 목록 밖 400 {@code nameStyle}. 폴더는 무시한다
 * @param nameArt     이름 그림 {@code {d, w, h, em, sw}} — {@code LOGO} 면 필수(400 {@code nameArt}·{@code nameArt.d} 등), {@code TEXT} 면 버린다
 * @param logoOrder   로고 옆 메뉴 순서(V291) — null·빠짐 = 로고 옆 아님, 1 이상 = 로고 옆. 최상위 항목만(폴더·폴더 안 항목은 400 {@code logoOrder}), 묶음당
 *                    5개까지(넘으면 400 {@code nodes}). 빈 번호·같은 번호도 받아 (logoOrder, 트리 차례)로 1..n 으로 다시 매겨 저장한다
 * @param icon        아이콘(V306, 항목만) — null·빈 값 = 없음, {@code MenuItemIcons.ALL} 의 이름(대소문자 무관). 그 밖 400 {@code icon}. 폴더는 무시한다
 * @param dotColor    점 색(V303, 항목만) — null·빈 값 = 없음, 값 규칙은 {@code textColor} 와 같다(소문자는 대문자로). 그 밖 400 {@code dotColor}. 폴더는 무시한다
 */
public record MenuNodeRequest(String id, String kind, String label, String nameEn, Boolean visible, String audience, String minGrade, Boolean collapsible,
                              Boolean collapsed, Boolean autoAdd, List<MenuNodeRequest> children, String targetType, String targetId, String targetKey,
                              JsonNode settings, Boolean mobileTab, String divider, String linkClick, Boolean shortcut,
                              String textColor, Boolean bold, String badge, String nameStyle, MenuNameArt nameArt, Integer logoOrder, String dotColor, String icon) {
}
