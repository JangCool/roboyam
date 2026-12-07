package com.community.stock.client;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * 지난 흐름 출처(키 없음 · 공개 캔들) — 하이퍼리퀴드 {@code candleSnapshot}. 하루 배치 {@code stock-daily} 가 부른다. 일봉은 UTC 하루(한국 09:00 시작) 기준이다.
 *
 * <p>{@code POST https://api.hyperliquid.xyz/info} {@code {"type":"candleSnapshot","req":{"coin":"xyz:KR200","interval":"1d","startTime":…,"endTime":…}}}
 * → {@code [{"t":열린 ms,"o","h","l","c","v"}, …]}(한 번에 최대 5000칸 — 5분봉이면 약 17일). 던지는 것은 {@link StockFetchException} 뿐이다.
 */
@Component
public class StockCandleSources {

    static final URI HYPERLIQUID_INFO = URI.create("https://api.hyperliquid.xyz/info");

    /** 캔들 한 칸(열린 순간 · 시고저종) */
    public record Candle(Instant openAt, double open, double high, double low, double close) {
    }

    private final StockHttp http;

    public StockCandleSources(StockHttp http) {
        this.http = http;
    }

    /** 하이퍼리퀴드 캔들({@code interval} = {@code 1d}·{@code 5m}) — 열린 순간 차례 */
    public List<Candle> hyperliquid(String coin, String interval, Instant from, Instant to) {
        String body = "{\"type\":\"candleSnapshot\",\"req\":{\"coin\":\"" + coin.replaceAll("[^A-Za-z0-9:_-]", "") + "\",\"interval\":\"" + interval.replaceAll("[^a-z0-9]", "")
                + "\",\"startTime\":" + from.toEpochMilli() + ",\"endTime\":" + to.toEpochMilli() + "}}";
        JsonNode root = http.postJson(StockLiveSources.HYPERLIQUID, HYPERLIQUID_INFO, body);
        if (!root.isArray()) {
            throw new StockFetchException(StockLiveSources.HYPERLIQUID, "SHAPE");
        }
        List<Candle> out = new ArrayList<>();
        for (JsonNode n : root) {
            long openMs = n.path("t").asLong(0);
            double o = StockLiveSources.number(n.path("o"));
            double h = StockLiveSources.number(n.path("h"));
            double l = StockLiveSources.number(n.path("l"));
            double c = StockLiveSources.number(n.path("c"));
            if (openMs > 0 && o > 0 && h > 0 && l > 0 && c > 0) {
                out.add(new Candle(Instant.ofEpochMilli(openMs), o, h, l, c));
            }
        }
        out.sort(Comparator.comparing(Candle::openAt));
        return out;
    }
}
