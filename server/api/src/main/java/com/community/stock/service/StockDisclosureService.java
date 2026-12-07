package com.community.stock.service;

import com.community.stock.dto.response.StockDisclosureListView;
import com.community.stock.entity.StockItemEntity;
import com.community.stock.repository.master.StockDisclosureStore;
import com.community.stock.repository.master.StockMarketStore;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공시 소식({@code GET /api/stock/disclosures}) — 관리자 배치 {@code stock-disclosure} 가 받아 둔 표를 읽기만 한다(DART 를 부르지 않는다).
 * {@code configured} = 한 번이라도 수집에 성공했는가({@code stock_settings.disclosure_collected_at}). 관리자가 DART 키를 지우면 이 시각도 지워져 false 가 된다.
 */
@Service
public class StockDisclosureService {

    static final int DEFAULT_SIZE = 6;
    static final int MAX_SIZE = 20;

    private final StockDisclosureStore store;
    private final StockMarketStore market;

    public StockDisclosureService(StockDisclosureStore store, StockMarketStore market) {
        this.store = store;
        this.market = market;
    }

    /** {@code size} 는 1~{@value #MAX_SIZE} 로 맞춘다(없거나 틀리면 {@value #DEFAULT_SIZE}) */
    @Transactional(readOnly = true)
    public StockDisclosureListView disclosures(Integer size) {
        if (store.collectedAt().isEmpty()) {
            return new StockDisclosureListView(false, List.of());
        }
        int limit = size == null || size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        Map<String, String> keyByCode = new HashMap<>();
        for (StockItemEntity i : market.items(true)) {
            if ("KR".equals(i.getMarket()) && i.getCode() != null) {
                keyByCode.putIfAbsent(i.getCode(), i.getItemKey());
            }
        }
        List<StockDisclosureListView.Item> items = store.recent(limit).stream()
                .map(d -> new StockDisclosureListView.Item(d.getRcpNo(), d.getReceivedAt(), d.getCorpName(),
                        d.getStockCode() == null ? null : keyByCode.get(d.getStockCode()), d.getReportNm(), d.getKind()))
                .toList();
        return new StockDisclosureListView(true, items);
    }
}
