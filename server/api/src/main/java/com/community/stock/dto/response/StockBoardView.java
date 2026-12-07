package com.community.stock.dto.response;

import java.util.List;

/**
 * {@code GET /api/stock/board} · {@code GET /api/stock/universe} — 시세 묶음 목록. 모양은 user-web {@code useStockApi.types.ts} {@code StockBoard} 그대로다.
 */
public record StockBoardView(List<Group> groups) {

    /**
     * 묶음 하나.
     *
     * @param kind             늘 {@code LIVE}(키 없는 공개 API 로 받는 실시간 묶음만 있다)
     * @param asOf             기준일 — 실시간 묶음뿐이라 늘 null
     * @param estimateErrorPct 해외 추정가 묶음의 지난 추정 오차(%) — 아직 계산하지 않아 늘 null
     * @param session          해외 추정가 묶음만 — 기초 시장 정규장 {@code OPEN}·{@code CLOSED}, 다른 묶음은 null
     */
    public record Group(String key, String kind, String asOf, Double estimateErrorPct, String session, List<Quote> items) {
    }

    /**
     * 시세 한 줄. 가격 튐을 거른 항목({@code checking})은 값·등락을 null 로 보낸다(화면은 「확인 중」).
     *
     * @param value     값 — 확인 중이면 null
     * @param changePct 등락(%) — 확인 중이거나 기준 스냅샷(국내 15:30 · 미국 16:00 뉴욕 · 코인 09:00 한국)이 아직 없으면 null
     * @param spark 최근 30칸 종가(오래된 차례)
     */
    public record Quote(String key, String type, String name, String nameEn, String code, String market, String extCode, String source, boolean estimate,
                        boolean checking, Double value, Double changePct, String unit, int decimals, List<Double> spark) {
    }
}
