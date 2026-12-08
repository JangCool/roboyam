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

    /** 펀딩비 한 번(순간 · 시간당 비율) */
    public record Funding(Instant at, double rate) {
    }

    /** 한 번에 받는 펀딩비 최대 줄 수(하이퍼리퀴드 {@code fundingHistory} 한도) — 이만큼 오면 다음 쪽을 더 받는다 */
    static final int FUNDING_PAGE = 500;
    /** 펀딩비 쪽 넘김 상한(시간당 한 번 × 500줄 × 20쪽 ≈ 416일) */
    static final int FUNDING_MAX_PAGES = 20;

    /**
     * 하이퍼리퀴드 펀딩비 기록({@code {"type":"fundingHistory","coin":…,"startTime":…}} → {@code [{"coin","fundingRate","premium","time"}, …]}) — {@code from} 이후 순간 차례.
     * 한 번에 {@value #FUNDING_PAGE}줄까지라 마지막 순간 다음부터 이어 받는다.
     */
    public List<Funding> hyperliquidFunding(String coin, Instant from) {
        String safe = coin.replaceAll("[^A-Za-z0-9:_-]", "");
        List<Funding> out = new ArrayList<>();
        long start = from.toEpochMilli();
        for (int page = 0; page < FUNDING_MAX_PAGES; page++) {
            JsonNode root = http.postJson(StockLiveSources.HYPERLIQUID, HYPERLIQUID_INFO, "{\"type\":\"fundingHistory\",\"coin\":\"" + safe + "\",\"startTime\":" + start + "}");
            if (!root.isArray()) {
                throw new StockFetchException(StockLiveSources.HYPERLIQUID, "SHAPE");
            }
            long last = -1;
            for (JsonNode n : root) {
                long at = n.path("time").asLong(0);
                String rate = n.path("fundingRate").asString("");
                if (at > 0 && !rate.isBlank()) {
                    try {
                        out.add(new Funding(Instant.ofEpochMilli(at), Double.parseDouble(rate)));
                    } catch (NumberFormatException ignored) {
                        // 모양이 틀린 줄은 버린다
                    }
                    last = Math.max(last, at);
                }
            }
            if (root.size() < FUNDING_PAGE || last < 0) {
                break;
            }
            start = last + 1;
        }
        out.sort(Comparator.comparing(Funding::at));
        return out;
    }
}
