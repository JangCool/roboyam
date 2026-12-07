package com.community.stock.dto.response;

import java.time.Instant;
import java.util.List;

/**
 * {@code GET /api/stock/night} — 코스피200 야간 추정(하이퍼리퀴드 기반 자체 추정, 한국거래소 야간선물 시세가 아니다). 값이 없으면 응답 {@code data} 가 null.
 *
 * @param state       {@code LIVE} 진행 중(18:00~06:00) · {@code CLOSED} 마감(지난밤) · {@code WAITING} 오늘 주간 종가가 나왔고 다음 야간 시작 전(업무일 15:30~18:00 —
 *                    {@code from}·{@code to} 는 다음 야간, {@code value} 는 지금 값, {@code dayClose} 는 오늘 15:30 스냅샷, {@code points} 는 빈 목록)
 * @param dayClose    주간 종가 = 코스피200 추정의 국내 15:30 마감 스냅샷 — 아직 없으면 null(그때 {@code change}·{@code changePct} 도 null, {@code ranges} 는 빈 목록)
 * @param realizedVol 실현 변동성(연율 %, 최근 20거래일 코스피200 추정 15:30 스냅샷) — 스냅샷이 15개 미만이면 null(그때 {@code ranges} 는 빈 목록)
 */
public record StockNightView(String key, String state, Instant from, Instant to, Instant updatedAt, Double dayClose, double value, Double change, Double changePct,
                             double open, double high, double low, Double realizedVol, List<Range> ranges, Instant nextOpenAt, List<Point> points) {

    public record Range(int step, double up, double down) {
    }

    public record Point(Instant t, double v) {
    }
}
