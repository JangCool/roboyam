package com.community.history.dto;

import java.util.List;

/** 역사관 연표 한 쪽 — 다음 쪽이 없으면 {@code nextCursor} null */
public record HistoryPageView(List<HistoryItemView> items, String nextCursor) {
}
