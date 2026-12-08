package com.community.stock.dto.response;

import java.util.List;

/**
 * {@code GET /api/stock/chat/stocks?q=}(user-web {@code StockChatStockOptions}) — 채팅 「/」 종목 고르기 후보, 최대 12개.
 * 시세 항목(시세 목록 차례) 먼저, 그다음 국내 상장사(이름이 글자로 시작 → 이름에 글자 포함 → 종목코드가 글자로 시작, 묶음 안은 이름 짧은 차례).
 */
public record StockChatStockOptionsView(List<Item> items) {

    /**
     * @param key    종목 키 — 시세 항목 키 또는 {@code kr:종목코드}
     * @param code   종목코드·심볼(예 005930 · NVDA) — 시세 항목에 코드가 없으면 null
     * @param quoted 시세 항목이면 true
     */
    public record Item(String key, String name, String nameEn, String code, boolean quoted) {
    }
}
