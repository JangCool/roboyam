package com.community.stock.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * SSE {@code GET /api/stock/chat/stream} 의 이벤트 한 개(user-web {@code StockChatEvent}) — {@code data:} 한 줄 JSON, 이벤트 이름 없음(화면 {@code onmessage}).
 * {@code {type:'message', message}} · {@code {type:'hidden', id}} · {@code {type:'online', online}} — 해당 칸만 나간다.
 * 붙자마자 오는 첫 {@code online} 에만 {@code connection}(이 연결 번호 — 화면이 떠날 때 {@code POST /api/stock/chat/leave} 로 돌려보내 접속 수에서 바로 빠진다)이 붙는다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StockChatEventView(String type, StockChatMessageView message, String id, Integer online, String connection) {

    public static StockChatEventView message(StockChatMessageView message) {
        return new StockChatEventView("message", message, null, null, null);
    }

    public static StockChatEventView hidden(long id) {
        return new StockChatEventView("hidden", null, Long.toString(id), null, null);
    }

    public static StockChatEventView online(int online) {
        return new StockChatEventView("online", null, null, online, null);
    }

    /** 붙자마자 보내는 첫 이벤트 — 접속 수 + 이 연결 번호 */
    public static StockChatEventView welcome(int online, String connection) {
        return new StockChatEventView("online", null, null, online, connection);
    }
}
