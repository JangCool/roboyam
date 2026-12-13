package com.community.history.entity;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** 역사관 기록 종류(V342 {@code ck_history_entries_kind}) */
public enum HistoryKind {
    BOARD_OPEN,
    FIRST_POST,
    PIONEER_CONFIRMED,
    PIONEER_PASSED,
    PIONEER_DEAD,
    MILESTONE,
    OPS;

    /**
     * 걸러 보기 값 → 종류들. 종류 이름 그대로이거나 묶음 별칭({@code PIONEER} 개척자 3종 · {@code BOARD} 게시판 열림·첫 글 · {@code MILESTONE} · {@code OPS}), 쉼표로 여럿.
     * 비었거나 {@code ALL} 이면 빈 집합(= 전체). 모르는 값은 빈 Optional.
     */
    public static Optional<Set<HistoryKind>> filter(String raw) {
        Set<HistoryKind> out = EnumSet.noneOf(HistoryKind.class);
        if (raw == null || raw.isBlank()) {
            return Optional.of(out);
        }
        for (String part : raw.split(",")) {
            String v = part.strip().toUpperCase(Locale.ROOT);
            if (v.isEmpty() || v.equals("ALL")) {
                continue;
            }
            switch (v) {
                case "PIONEER" -> out.addAll(EnumSet.of(PIONEER_CONFIRMED, PIONEER_PASSED, PIONEER_DEAD));
                case "BOARD" -> out.addAll(EnumSet.of(BOARD_OPEN, FIRST_POST));
                default -> {
                    Optional<HistoryKind> one = Arrays.stream(values()).filter(k -> k.name().equals(v)).findFirst();
                    if (one.isEmpty()) {
                        return Optional.empty();
                    }
                    out.add(one.get());
                }
            }
        }
        return Optional.of(out);
    }
}
