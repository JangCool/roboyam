package com.community.stock.dto.response;

import java.math.BigDecimal;

/**
 * 채팅 종목 태그(user-web {@code StockChatStock}) — 이름은 운영자 표의 {@code name}·{@code nameEn} 그대로.
 *
 * @param changePct 지금 등락률(추정가 종목은 추정 등락) — 값이 없거나 확인 중이면 null
 * @param estimate  추정가 항목이면 true(칩에 「추정」)
 */
public record StockChatStockView(String key, String name, String nameEn, BigDecimal changePct, boolean estimate) {
}
