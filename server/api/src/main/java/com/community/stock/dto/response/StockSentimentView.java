package com.community.stock.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * {@code GET /api/stock/sentiment} — 공포·탐욕 · 변동성. 코인 공포·탐욕(alternative.me, 키 없음)과 코스피 공포·탐욕 자체 지수(shared V308 — 하이퍼리퀴드 코스피200 선물 ·
 * ECB 원/달러로 아이로빗이 계산, 공식 지수 아님). VIX·VKOSPI 는 무료 + 상업적 재게시 허용 출처가 없어 내지 않는다.
 *
 * @param fearGreed  공포·탐욕 — 코인({@code COIN}) 하나. 오늘·어제·일주일 전 값이 다 모이지 않았으면 빈 목록
 * @param volatility 변동성 지수 — 늘 빈 목록
 * @param kospi      코스피 공포·탐욕 자체 지수 — 계산된 값이 없거나 7일 넘게 묵었으면 null
 */
public record StockSentimentView(List<FearGreed> fearGreed, List<Volatility> volatility, Kospi kospi) {

    /** @param value 0~100(가장 최근 날) · {@code yesterday} 그 하루 전 · {@code weekAgo} 7일 전 */
    public record FearGreed(String target, int value, int yesterday, int weekAgo) {
    }

    public record Volatility(String key, double value, double change) {
    }

    /**
     * 코스피 공포·탐욕 자체 지수의 가장 최근 시점.
     *
     * @param session  {@code DAY}(국내 정규장 마감 15:30 기준) · {@code NIGHT}(그날 밤 야간 끝 — 다음 날 06:00 기준)
     * @param date     그 시점의 국내 업무일(야간이면 야간이 시작된 날)
     * @param asOf     기준 순간(DAY = 그날 15:30 한국 · NIGHT = 다음 날 06:00 한국)
     * @param value    0~100(소수 한 자리) — 0~24 극단적 공포 · 25~44 공포 · 45~55 중립 · 56~75 탐욕 · 76~100 극단적 탐욕(구간 이름은 화면이 정한다)
     * @param previous 바로 앞 정규장 마감 값(DAY 면 전 업무일, NIGHT 면 그날 마감) — 없으면 null
     * @param weekAgo  7일 전 또는 그 앞 가장 가까운 정규장 마감 값 — 없으면 null
     * @param factors  지표 점수(차례 고정: momentum · volatility · strength · funding · fx) — 점수가 없는 지표는 {@code score} null
     */
    public record Kospi(String session, LocalDate date, Instant asOf, double value, Double previous, Double weekAgo, List<Factor> factors) {
    }

    /**
     * 지표 하나의 점수(0~100, 높을수록 탐욕).
     *
     * @param key {@code momentum}(코스피200 vs 125일 평균) · {@code volatility}(실현 변동성 vs 평소 — VKOSPI 대신) · {@code strength}(52주 범위 속 위치 — 신고가·신저가 대신) ·
     *            {@code funding}(선물 펀딩비 5일 평균 — 롱·숏 쏠림, 풋/콜 대신) · {@code fx}(원/달러 — 높을수록 공포)
     */
    public record Factor(String key, Integer score) {
    }
}
