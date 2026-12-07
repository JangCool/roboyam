package com.community.stock.dto.response;

import java.util.List;

/** {@code GET /api/stock/vote/result} — 지난 투표 결과 · 이번 주 적중왕 · 내 기록(비회원 null) */
public record StockVoteResultView(Yesterday yesterday, List<Leader> leaders, Mine me) {

    /**
     * @param actualChangePct 판정 등락(%, 코스피200 추정 15:30 스냅샷 기준) — 비교할 스냅샷이 없어 무효로 끝났으면 null
     * @param hit             다수(더 많이 고른 쪽) 예측이 맞았나 — 무효·동률이면 false
     */
    public record Yesterday(String date, int upPct, int downPct, int total, Double actualChangePct, boolean hit) {
    }

    public record Leader(String memberId, String nickname, long hits, long total) {
    }

    public record Mine(long hits, long total, int streak) {
    }
}
