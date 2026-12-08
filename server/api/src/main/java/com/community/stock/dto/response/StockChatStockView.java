package com.community.stock.dto.response;

import java.math.BigDecimal;

/**
 * 채팅 종목 태그(user-web {@code StockChatStock}) — 시세 항목이면 운영자 표의 {@code name}·{@code nameEn} 그대로, 국내 상장사({@code kr:종목코드})면 DART 회사 이름.
 *
 * @param changePct 지금 등락률(추정가 종목은 추정 등락) — 값이 없거나 확인 중이면 null, 상장사는 늘 null(시세가 없다)
 * @param estimate  추정가 항목이면 true(칩에 「추정」)
 * @param quoted    시세 항목이면 true(칩을 누르면 그 차트), 국내 상장사면 false
 */
public record StockChatStockView(String key, String name, String nameEn, BigDecimal changePct, boolean estimate, boolean quoted) {
}
