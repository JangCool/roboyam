package com.community.stock.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * SSE {@code GET /api/stock/chat/stream} 의 이벤트 한 개(user-web {@code StockChatEvent}) — {@code data:} 한 줄 JSON, 이벤트 이름 없음(화면 {@code onmessage}).
 * {@code {type:'message', message}} · {@code {type:'hidden', id}} · {@code {type:'online', online}} — 해당 칸만 나간다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StockChatEventView(String type, StockChatMessageView message, String id, Integer online) {

    public static StockChatEventView message(StockChatMessageView message) {
        return new StockChatEventView("message", message, null, null);
    }

    public static StockChatEventView hidden(long id) {
        return new StockChatEventView("hidden", null, Long.toString(id), null);
    }

    public static StockChatEventView online(int online) {
        return new StockChatEventView("online", null, null, online);
    }
}
