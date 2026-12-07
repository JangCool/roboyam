package com.community.stock.service;

import com.community.stock.dto.response.StockSentimentView;
import com.community.stock.repository.master.StockMarketStore;
import com.community.stock.repository.master.StockMarketStore.FearGreedRow;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * 공포·탐욕({@code GET /api/stock/sentiment}) — 관리자 배치 {@code stock-daily} 가 받아 둔 코인 공포·탐욕(alternative.me)을 읽기만 한다.
 * 가장 최근 날의 값과 그 하루 전 · 7일 전 값이 다 있어야 싣는다(하나라도 없으면 빈 목록 — 값을 채워 넣지 않는다).
 */
@Service
public class StockSentimentService {

    static final String COIN = "COIN";

    private final StockMarketStore store;

    public StockSentimentService(StockMarketStore store) {
        this.store = store;
    }

    public StockSentimentView sentiment() {
        List<FearGreedRow> rows = store.fearGreed(COIN, 8);
        if (rows.isEmpty()) {
            return new StockSentimentView(List.of(), List.of());
        }
        Map<LocalDate, Integer> byDate = rows.stream().collect(Collectors.toMap(FearGreedRow::date, FearGreedRow::value));
        LocalDate latest = rows.getFirst().date();
        Integer yesterday = byDate.get(latest.minusDays(1));
        Integer weekAgo = byDate.get(latest.minusDays(7));
        if (yesterday == null || weekAgo == null) {
            return new StockSentimentView(List.of(), List.of());
        }
        return new StockSentimentView(List.of(new StockSentimentView.FearGreed(COIN, rows.getFirst().value(), yesterday, weekAgo)), List.of());
    }
}
