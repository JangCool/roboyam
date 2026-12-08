package com.community.stock.dto.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * {@code GET /api/stock/buzz}(user-web {@code StockBuzz}) — 커뮤니티 화제 종목: 최근 24시간 가려지지 않은 채팅 메시지의 종목 태그 수 상위 10개
 * (많은 차례, 같으면 마지막 언급이 최근인 차례).
 */
public record StockBuzzView(List<Item> items) {

    /**
     * @param mentions  최근 24시간 그 종목이 붙은 메시지 수
     * @param changePct 시세 항목의 지금 등락률(채팅 칩과 같은 값 — 없거나 확인 중이면 null), 상장사는 늘 null
     * @param quoted    시세 항목이면 true
     */
    public record Item(String key, String name, String nameEn, long mentions, BigDecimal changePct, boolean quoted) {
    }
}
