package com.community.stock.dto.response;

import java.util.List;
import java.util.Map;

/**
 * {@code GET /api/stock/chat?before=ID} · {@code ?after=ID}(user-web {@code StockChatPage}) — 둘 다 오래된 차례.
 *
 * @param hasMore   {@code before}: 더 이전이 있다 · {@code after}: 한 번에 줄 수(50)보다 많거나 기준 메시지를 모른다(화면은 첫 조회를 다시 한다)
 * @param hiddenIds {@code after} 일 때만 — 기준 메시지 시각 − 10초 뒤에 가려진(운영자가 가림 · 지움) 메시지 ID. {@code before} 는 빈 목록
 * @param hiddenBy  {@code hiddenIds} 의 ID → 가린 쪽({@code AUTHOR} 쓴 사람이 지움 · {@code STAFF} 운영자 — stock-page-contract 「채팅 메시지 삭제」). {@code before} 는 빈 값
 */
public record StockChatPageView(List<StockChatMessageView> items, boolean hasMore, List<String> hiddenIds, Map<String, String> hiddenBy) {

    /** 가린 구분 없는 쪽({@code before} · 빈 쪽) */
    public StockChatPageView(List<StockChatMessageView> items, boolean hasMore, List<String> hiddenIds) {
        this(items, hasMore, hiddenIds, Map.of());
    }
}
