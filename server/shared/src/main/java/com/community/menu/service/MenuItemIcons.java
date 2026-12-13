package com.community.menu.service;

import java.util.List;
import java.util.Set;

/**
 * 메뉴 항목 아이콘(V306 {@code menu_nodes.icon}) — 고를 수 있는 Tabler 선 아이콘 이름. 화면은 이 이름으로 그리고, 색은 항목의 점 색(게시판 항목은 게시판 표시색 ·
 * 그 밖은 {@code dotColor})으로 칠한다. 목록 밖 값은 저장 검사({@code MenuTreeValidator})가 400 {@code icon} 으로 거절한다. 항목 · 폴더(V339 — 그룹 이름 앞).
 */
public final class MenuItemIcons {

    /** 고를 수 있는 아이콘(화면에 보일 차례) */
    public static final List<String> ALL = List.of("cloud-rain", "droplet", "umbrella", "flame", "star", "heart", "heartbeat", "bolt", "sparkles", "gift", "crown",
            "trophy", "leaf", "trending-up", "presentation-analytics", "speakerphone",
            // 게시판 메뉴 아이콘(사용자 2026-12-13 「게시판 점 대신 게시판 색 아이콘」 — shared V333 · V334)
            "video", "messages", "mood-xd", "home", "device-tv", "car", "paw", "layout-board-split", "cpu", "plug", "device-gamepad-2", "ball-football", "hearts",
            "briefcase", "news", "barbell", "mask", "brain", "robot", "help-circle", "users-group", "bulb", "school", "rosette-discount", "building-store",
            // 아이로빗 AI 로봇(사용자 2026-12-13 직접 그린 색 아이콘 — 상단 그룹 「AI·로봇」 앞, 화면은 선 아이콘이 아니라 색 그림으로 그린다)
            "ai-robot",
            // AI 칩 — 칩 안 「AI」 글자(사용자 2026-12-13 「AI 게시판 뇌 아이콘 이질감 — 컴퓨터 AI 느낌으로」, shared V340)
            "ai-chip");

    private static final Set<String> SET = Set.copyOf(ALL);

    private MenuItemIcons() {
    }

    /** 앞뒤 공백을 떼고 소문자로 — 비면 null(아이콘 없음) */
    public static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String v = value.strip().toLowerCase(java.util.Locale.ROOT);
        return v.isEmpty() ? null : v;
    }

    /** 정리한 값이 null 이거나 목록 안이면 true */
    public static boolean allowed(String normalized) {
        return normalized == null || SET.contains(normalized);
    }
}
