package com.community.stock.client;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * 하루 단위 출처(키 없음) — 하루 배치 {@code stock-daily} 가 부른다.
 *
 * <ul>
 *   <li>원/달러 — ECB 기준환율(영업일 하루 한 번 고시 · 유로 기준). 원/달러 = (1유로당 원) ÷ (1유로당 달러). 최근 90일 파일을 늘 받고, 지난 흐름 환산에 더 오래된 날이 필요할 때만 전체 기록 파일을 받는다.</li>
 *   <li>코인 공포·탐욕 — alternative.me Crypto Fear &amp; Greed {@code GET https://api.alternative.me/fng/?limit=8} → {@code {"data":[{"value":"6","timestamp":"1796601600"}, …]}}(UTC 하루마다 한 값, 최근 차례).</li>
 * </ul>
 * 던지는 것은 {@link StockFetchException} 뿐이다.
 */
@Component
public class StockDailySources {

    public static final String ECB = "ECB";
    public static final String ALTERNATIVE_ME = "ALTERNATIVE_ME";
    static final URI FEAR_GREED = URI.create("https://api.alternative.me/fng/?limit=8");

    static final URI ECB_90D = URI.create("https://www.ecb.europa.eu/stats/eurofxref/eurofxref-hist-90d.xml");
    static final URI ECB_ALL = URI.create("https://www.ecb.europa.eu/stats/eurofxref/eurofxref-hist.xml");
    private static final Pattern ECB_DAY = Pattern.compile("<Cube\\s+time=['\"](\\d{4}-\\d{2}-\\d{2})['\"]\\s*>(.*?)</Cube>", Pattern.DOTALL);
    private static final Pattern ECB_RATE = Pattern.compile("<Cube\\s+currency=['\"]([A-Z]{3})['\"]\\s+rate=['\"]([0-9.]+)['\"]\\s*/>");

    private final StockHttp http;

    public StockDailySources(StockHttp http) {
        this.http = http;
    }

    /** ECB 고시일 → 원/달러({@code all} = 전체 기록, 아니면 최근 90일). 원·달러가 둘 다 있는 날만 */
    public NavigableMap<LocalDate, Double> ecbUsdKrw(boolean all) {
        String xml = http.getRetrying(ECB, all ? ECB_ALL : ECB_90D);
        NavigableMap<LocalDate, Double> out = new TreeMap<>();
        Matcher day = ECB_DAY.matcher(xml == null ? "" : xml);
        while (day.find()) {
            Map<String, Double> rates = new HashMap<>();
            Matcher rate = ECB_RATE.matcher(day.group(2));
            while (rate.find()) {
                rates.put(rate.group(1), Double.parseDouble(rate.group(2)));
            }
            Double krw = rates.get("KRW");
            Double usd = rates.get("USD");
            if (krw != null && usd != null && krw > 0 && usd > 0) {
                out.put(LocalDate.parse(day.group(1)), krw / usd);
            }
        }
        if (out.isEmpty()) {
            throw new StockFetchException(ECB, "SHAPE");
        }
        return out;
    }

    /** 코인 공포·탐욕 최근 8일 — UTC 날짜 → 0~100 */
    public NavigableMap<LocalDate, Integer> cryptoFearGreed() {
        JsonNode data = http.getJson(ALTERNATIVE_ME, FEAR_GREED).path("data");
        NavigableMap<LocalDate, Integer> out = new TreeMap<>();
        for (JsonNode n : data) {
            long ts = (long) StockLiveSources.number(n.path("timestamp"));
            double v = StockLiveSources.number(n.path("value"));
            if (ts > 0 && v >= 0 && v <= 100 && !n.path("value").isMissingNode()) {
                out.put(Instant.ofEpochSecond(ts).atZone(ZoneOffset.UTC).toLocalDate(), (int) Math.round(v));
            }
        }
        if (out.isEmpty()) {
            throw new StockFetchException(ALTERNATIVE_ME, "SHAPE");
        }
        return out;
    }
}
