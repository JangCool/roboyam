package com.community.stock.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 코스피 공포·탐욕 자체 지수 계산(값 계산만 — 상태 없음, shared V308 {@code stock_kospi_fgi}). CNN 공포·탐욕과 같은 틀이다 — 지표마다 그 값이 지난 기록 속에서
 * 몇 번째 수준인지(백분위)를 0~100 점으로 바꾸고, 점수의 평균이 지수다. 바탕 흐름은 국내 업무일 정규장 마감(DAY) 가격만 쓴다(국장 거래일 기준 — 주말·밤 움직임은
 * 다음 마감 값에 담긴다). 야간(NIGHT) 시점은 그날까지의 마감 흐름 끝에 야간 끝 가격을 붙여 같은 식으로 잰다.
 *
 * <ul>
 *   <li>모멘텀 — 지금 가격 ÷ 최근 {@value #MA_DAYS}개 마감 평균 − 1 (KOSPI vs 125일 평균선과 같은 뜻). 높을수록 탐욕.</li>
 *   <li>변동성 — 최근 {@value #VOL_DAYS}개 수익률의 실현 변동성 ÷ 그 값의 최근 {@value #VOL_MA_DAYS}개 평균 (V-KOSPI vs 50일 평균 대신). 높을수록 공포(점수를 뒤집는다).</li>
 *   <li>주가 강도 — 최근 {@value #RANGE_DAYS}개 마감 범위(52주) 속 지금 위치 0~1 (52주 신고가·신저가 대신). 높을수록 탐욕.</li>
 *   <li>롱·숏 쏠림 — 펀딩비(24시간 평균) 최근 {@value #FUNDING_DAYS}개 평균 (풋/콜 비율 5일 평균 대신 — 롱이 웃돈을 낼수록 탐욕).</li>
 *   <li>환율 — ECB 원/달러의 지난 10년 속 순위(높을수록 원화 약세 = 공포, 점수를 뒤집는다 — 다른 지표와 달리 장기 수준으로 잰다).</li>
 * </ul>
 *
 * <p>점수 = 이 지표의 지금 값이 지난 마감 시점들(최근 {@value #RANK_DAYS}개, 지금 포함)의 같은 지표 값 가운데 차지하는 순위 비율. 기록이 {@value #MIN_RANK}개보다 적으면 그 점수는
 * 내지 않는다. 지수 = 낸 점수의 평균(소수 한 자리) — 점수가 {@value #MIN_FACTORS}개보다 적으면 지수를 내지 않는다(값을 지어내지 않는다).
 */
public final class StockKospiFgiCalculator {

    static final int MA_DAYS = 125;
    static final int MIN_MA = 60;
    static final int VOL_DAYS = 20;
    static final int VOL_MA_DAYS = 50;
    static final int MIN_VOL_MA = 20;
    static final int RANGE_DAYS = 250;
    static final int MIN_RANGE = 60;
    static final int FUNDING_DAYS = 5;
    static final int MIN_FUNDING = 3;
    static final int RANK_DAYS = 250;
    static final int MIN_RANK = 40;
    static final int MIN_FACTORS = 4;
    static final double TRADING_DAYS_PER_YEAR = 252;

    /**
     * 한 시점(시간 차례로 넘긴다 — 같은 날이면 DAY 다음 NIGHT) · {@code funding} 은 없으면 null · {@code fxRank} = 그 순간 원/달러가 지난 10년 고시 속에서 차지하는
     * 순위 0~100({@link #rankIn}, 모르면 null — 환율은 마감 시점 몇 달이 아니라 장기 수준으로 잰다)
     */
    public record Point(boolean night, double price, Double funding, Integer fxRank) {
    }

    /** 시점의 결과 — 지수와 점수(0~100, 높을수록 탐욕), 모자라면 null */
    public record Result(Double value, Integer momentum, Integer volatility, Integer strength, Integer funding, Integer fx) {
    }

    private StockKospiFgiCalculator() {
    }

    /** 시점마다 결과(넘긴 차례 그대로) */
    public static List<Result> compute(List<Point> points) {
        int n = points.size();
        // 마감(DAY) 시점까지의 지표 값 — 백분위의 바탕
        List<Double> dayPrices = new ArrayList<>();
        List<Double> dayFunding = new ArrayList<>();
        List<Double> dayVols = new ArrayList<>();
        List<double[]> dayRaws = new ArrayList<>(); // [모멘텀, 변동성 비율, 강도, 펀딩, 환율] (NaN = 없음)
        List<Result> out = new ArrayList<>(n);
        for (Point p : points) {
            List<Double> prices = new ArrayList<>(dayPrices);
            prices.add(p.price());
            List<Double> fundings = new ArrayList<>(dayFunding);
            fundings.add(p.funding());
            Double vol = realizedVol(prices);
            List<Double> vols = new ArrayList<>(dayVols);
            vols.add(vol);

            double[] raw = {
                    nan(momentum(prices)),
                    nan(volRatio(vol, vols)),
                    nan(strength(prices)),
                    nan(p.funding() == null ? null : recentMean(fundings, FUNDING_DAYS, MIN_FUNDING)),
                    Double.NaN // 환율은 넘겨받은 장기 순위를 쓴다
            };
            List<double[]> history = new ArrayList<>(dayRaws);
            history.add(raw);
            Integer[] scores = new Integer[raw.length];
            for (int f = 0; f < raw.length; f++) {
                Integer s = f == 4 ? p.fxRank() : rank(history, f);
                scores[f] = s == null ? null : (f == 1 || f == 4 ? 100 - s : s); // 변동성 · 환율은 높을수록 공포
            }
            out.add(new Result(average(scores), scores[0], scores[1], scores[2], scores[3], scores[4]));

            if (!p.night()) {
                dayPrices.add(p.price());
                dayFunding.add(p.funding());
                dayVols.add(vol);
                dayRaws.add(raw);
            }
        }
        return out;
    }

    static Double momentum(List<Double> prices) {
        if (prices.size() < MIN_MA) {
            return null;
        }
        List<Double> w = tail(prices, MA_DAYS);
        double mean = w.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        return mean <= 0 ? null : prices.getLast() / mean - 1;
    }

    /** 최근 {@value #VOL_DAYS}개 로그 수익률의 연율 실현 변동성 */
    static Double realizedVol(List<Double> prices) {
        if (prices.size() < VOL_DAYS + 1) {
            return null;
        }
        List<Double> w = tail(prices, VOL_DAYS + 1);
        double sum = 0;
        for (int i = 1; i < w.size(); i++) {
            double r = Math.log(w.get(i) / w.get(i - 1));
            sum += r * r;
        }
        return Math.sqrt(sum / VOL_DAYS) * Math.sqrt(TRADING_DAYS_PER_YEAR);
    }

    static Double volRatio(Double vol, List<Double> vols) {
        if (vol == null) {
            return null;
        }
        Double mean = recentMean(vols, VOL_MA_DAYS, MIN_VOL_MA);
        return mean == null || mean <= 0 ? null : vol / mean;
    }

    static Double strength(List<Double> prices) {
        if (prices.size() < MIN_RANGE) {
            return null;
        }
        List<Double> w = tail(prices, RANGE_DAYS);
        double min = w.stream().mapToDouble(Double::doubleValue).min().orElse(0);
        double max = w.stream().mapToDouble(Double::doubleValue).max().orElse(0);
        return max <= min ? null : (prices.getLast() - min) / (max - min);
    }

    /** 끝에서 {@code size}개 중 null 이 아닌 값의 평균 — {@code min}개보다 적으면 null */
    static Double recentMean(List<Double> values, int size, int min) {
        double[] v = tail(values, size).stream().filter(x -> x != null && !x.isNaN()).mapToDouble(Double::doubleValue).toArray();
        return v.length < min ? null : Arrays.stream(v).average().orElse(0);
    }

    /** 마지막 줄의 {@code f} 지표가 최근 {@value #RANK_DAYS}줄 속에서 차지하는 순위 0~100(같은 값은 반씩) — 값이 없거나 기록이 모자라면 null */
    static Integer rank(List<double[]> rows, int f) {
        double v = rows.getLast()[f];
        if (Double.isNaN(v)) {
            return null;
        }
        double[] h = tail(rows, RANK_DAYS).stream().mapToDouble(r -> r[f]).filter(x -> !Double.isNaN(x)).toArray();
        if (h.length < MIN_RANK) {
            return null;
        }
        int less = 0;
        int equal = 0;
        for (double x : h) {
            if (x < v) {
                less++;
            } else if (x == v) {
                equal++;
            }
        }
        double pct = (less + (equal - 1) / 2.0) / (h.length - 1);
        return (int) Math.round(Math.max(0, Math.min(1, pct)) * 100);
    }

    /** {@code v} 가 {@code values} 속에서 차지하는 순위 0~100(같은 값은 반씩) — 값이 {@code min}개보다 적으면 null */
    public static Integer rankIn(double v, double[] values, int min) {
        if (values.length < min || values.length < 2) {
            return null;
        }
        int less = 0;
        int equal = 0;
        for (double x : values) {
            if (x < v) {
                less++;
            } else if (x == v) {
                equal++;
            }
        }
        double pct = (less + Math.max(0, equal - 1) / 2.0) / (values.length - 1);
        return (int) Math.round(Math.max(0, Math.min(1, pct)) * 100);
    }

    static Double average(Integer[] scores) {
        int count = 0;
        int sum = 0;
        for (Integer s : scores) {
            if (s != null) {
                count++;
                sum += s;
            }
        }
        return count < MIN_FACTORS ? null : Math.round(sum * 10.0 / count) / 10.0;
    }

    private static <T> List<T> tail(List<T> list, int size) {
        return list.subList(Math.max(0, list.size() - size), list.size());
    }

    private static double nan(Double v) {
        return v == null ? Double.NaN : v;
    }
}
