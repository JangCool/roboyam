package com.community.stock.service;

import com.community.stock.dto.response.StockDisclosureListView;
import com.community.stock.dto.response.StockDisclosurePageView;
import com.community.stock.entity.StockDisclosureEntity;
import com.community.stock.entity.StockItemEntity;
import com.community.stock.repository.master.StockDisclosureStore;
import com.community.stock.repository.master.StockMarketStore;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공시 소식({@code GET /api/stock/disclosures}) · 공시 전체 목록({@code GET /api/stock/disclosures/list}) — 관리자 배치 {@code stock-disclosure} 가 받아 둔 표를 읽기만 한다(DART 를 부르지 않는다).
 * {@code configured} = 한 번이라도 수집에 성공했는가({@code stock_settings.disclosure_collected_at}). 관리자가 DART 키를 지우면 이 시각도 지워져 false 가 된다.
 */
@Service
public class StockDisclosureService {

    static final int DEFAULT_SIZE = 6;
    static final int MAX_SIZE = 20;
    static final int DEFAULT_PAGE_SIZE = 20;
    static final int MAX_PAGE_SIZE = 50;
    private static final Set<String> KINDS = Set.of(StockDisclosureKinds.EARNINGS, StockDisclosureKinds.ISSUE, StockDisclosureKinds.BUYBACK,
            StockDisclosureKinds.CONTRACT, StockDisclosureKinds.ETC);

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
        return new StockDisclosureListView(true, items(store.recent(limit)));
    }

    /**
     * 공시 전체 목록({@code GET /api/stock/disclosures/list}) — 받아 둔 공시(보관 {@code stock-disclosure} 배치 기준 7일치) 최신순 커서 쪽.
     * {@code kind} 는 {@link StockDisclosureKinds} 의 다섯 값(대소문자 무관, 비면 전체 · 그 밖 400 {@code fields.kind}),
     * {@code before} 는 앞 쪽의 {@code nextBefore}(접수번호 14자리 · 그 밖 400 {@code fields.before}), {@code size} 는 1~{@value #MAX_PAGE_SIZE}(없거나 틀리면 {@value #DEFAULT_PAGE_SIZE}).
     * 수집이 꺼져 있으면 {@code configured: false} · 빈 목록(검사는 그래도 한다).
     */
    @Transactional(readOnly = true)
    public StockDisclosurePageView list(String kind, String before, Integer size) {
        String k = kind == null || kind.isBlank() ? null : kind.strip().toUpperCase(Locale.ROOT);
        if (k != null && !KINDS.contains(k)) {
            throw ValidationException.of("kind", new MessageRef("stock.disclosure.kind.invalid"));
        }
        String b = before == null || before.isBlank() ? null : before.strip();
        if (b != null && !b.matches("\\d{14}")) {
            throw ValidationException.of("before", new MessageRef("stock.disclosure.before.invalid"));
        }
        if (store.collectedAt().isEmpty()) {
            return new StockDisclosurePageView(false, List.of(), null);
        }
        int limit = size == null || size < 1 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        List<StockDisclosureEntity> rows = store.page(k, b, limit + 1);
        boolean more = rows.size() > limit;
        List<StockDisclosureEntity> page = more ? rows.subList(0, limit) : rows;
        return new StockDisclosurePageView(true, items(page), more ? page.get(page.size() - 1).getRcpNo() : null);
    }

    private List<StockDisclosureListView.Item> items(List<StockDisclosureEntity> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<String, String> keyByCode = new HashMap<>();
        for (StockItemEntity i : market.items(true)) {
            if ("KR".equals(i.getMarket()) && i.getCode() != null) {
                keyByCode.putIfAbsent(i.getCode(), i.getItemKey());
            }
        }
        return rows.stream()
                .map(d -> new StockDisclosureListView.Item(d.getRcpNo(), d.getReceivedAt(), d.getCorpName(),
                        d.getStockCode() == null ? null : keyByCode.get(d.getStockCode()), d.getReportNm(), d.getKind()))
                .toList();
    }
}
