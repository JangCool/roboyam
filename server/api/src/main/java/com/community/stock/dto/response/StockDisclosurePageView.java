package com.community.stock.dto.response;

import java.util.List;

/**
 * {@code GET /api/stock/disclosures/list} — 공시 전체 목록 한 쪽(최신순). 줄 모양은 {@code GET /api/stock/disclosures} 와 같다.
 *
 * @param configured 공시 수집이 켜져 있는가({@link StockDisclosureListView#configured()} 와 같다) — false 면 늘 빈 목록
 * @param items      공시(처음 본 시각 · 접수번호 내림차순)
 * @param nextBefore 다음 쪽이 있으면 이 쪽 마지막 줄의 접수번호 — 다음 요청의 {@code before} 로 그대로 넘긴다. 없으면 null
 */
public record StockDisclosurePageView(boolean configured, List<StockDisclosureListView.Item> items, String nextBefore) {
}
