package com.community.stock.dto.response;

import java.util.List;

/**
 * {@code GET /api/stock/sentiment} — 공포·탐욕 · 변동성. 지금은 코인 공포·탐욕만(alternative.me, 키 없음) — 국내 공포·탐욕·VIX·VKOSPI 는 키 없는 출처가 없어 내지 않는다.
 *
 * @param fearGreed  공포·탐욕 — 코인({@code COIN}) 하나. 오늘·어제·일주일 전 값이 다 모이지 않았으면 빈 목록
 * @param volatility 변동성 지수 — 늘 빈 목록
 */
public record StockSentimentView(List<FearGreed> fearGreed, List<Volatility> volatility) {

    /** @param value 0~100(가장 최근 날) · {@code yesterday} 그 하루 전 · {@code weekAgo} 7일 전 */
    public record FearGreed(String target, int value, int yesterday, int weekAgo) {
    }

    public record Volatility(String key, double value, double change) {
    }
}
