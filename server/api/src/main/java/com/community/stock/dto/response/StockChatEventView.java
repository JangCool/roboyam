package com.community.stock.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * SSE {@code GET /api/stock/chat/stream} 의 이벤트 한 개(user-web {@code StockChatEvent}) — {@code data:} 한 줄 JSON, 이벤트 이름 없음(화면 {@code onmessage}).
 * {@code {type:'message', message}} · {@code {type:'hidden', id, hiddenBy}} · {@code {type:'online', online}} — 해당 칸만 나간다.
 * {@code hidden} 의 {@code hiddenBy}(stock-page-contract 「채팅 메시지 삭제」) = {@code AUTHOR}(쓴 사람이 지움) · {@code STAFF}(운영자가 가림 · 운영진이 지움).
 * 붙자마자 오는 첫 {@code online} 에만 {@code connection}(이 연결 번호 — 화면이 떠날 때 {@code POST /api/stock/chat/leave} 로 돌려보내 접속 수에서 바로 빠진다)이 붙는다.
 * 속보(모든 연결): {@code {type:'breaking', id}} — 뉴스 게시판에 「속보」·「외신」 글이 올라왔다(글 ID).
 * 강퇴 · 차단(대상 연결에만): {@code {type:'restricted', restriction:{kind, until}}} · 관리자가 풀면 {@code {type:'unrestricted'}}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StockChatEventView(String type, StockChatMessageView message, String id, Integer online, String connection, StockChatRestrictionView restriction, String hiddenBy) {

    public static StockChatEventView message(StockChatMessageView message) {
        return new StockChatEventView("message", message, null, null, null, null, null);
    }

    /** @param hiddenBy {@code AUTHOR} · {@code STAFF} */
    public static StockChatEventView hidden(long id, String hiddenBy) {
        return new StockChatEventView("hidden", null, Long.toString(id), null, null, null, hiddenBy);
    }

    public static StockChatEventView online(int online) {
        return new StockChatEventView("online", null, null, online, null, null, null);
    }

    /** 붙자마자 보내는 첫 이벤트 — 접속 수 + 이 연결 번호 */
    public static StockChatEventView welcome(int online, String connection) {
        return new StockChatEventView("online", null, null, online, connection, null, null);
    }

    /** 내 채팅 쓰기가 막혔다(강퇴 · 영구 차단 — 새로 막음 · 늘림) */
    public static StockChatEventView restricted(StockChatRestrictionView restriction) {
        return new StockChatEventView("restricted", null, null, null, null, restriction, null);
    }

    /** 뉴스 게시판에 속보·외신 글이 막 올라왔다(모든 연결 — 화면이 속보 목록을 바로 다시 받는다) */
    public static StockChatEventView breaking(long postId) {
        return new StockChatEventView("breaking", null, Long.toString(postId), null, null, null, null);
    }

    /** 내 채팅 쓰기 제한이 풀렸다(관리자 해제) */
    public static StockChatEventView unrestricted() {
        return new StockChatEventView("unrestricted", null, null, null, null, null, null);
    }
}
