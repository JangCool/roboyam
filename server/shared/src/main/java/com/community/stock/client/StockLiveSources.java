package com.community.stock.client;

import java.net.URI;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * 실시간 출처(키 없음 · 공개 시세) — 하이퍼리퀴드 정보 API. 몇 초마다 관리자 서버의 수집기가 부른다.
 * 바이낸스·업비트는 쓰지 않는다(약관이 서면 허락 없는 상업적 재표시를 막는다 — stock-page-contract 「시세 출처」).
 *
 * <p>{@code POST https://api.hyperliquid.xyz/info} {@code {"type":"allMids","dex":"xyz"}} → {@code {"xyz:KR200":"807.05", …}}(중간 가격).
 * 심볼의 {@code :} 앞이 거래소(HIP-3 — trade.xyz 는 {@code xyz}), 없으면 기본 거래소({@code {"type":"allMids"}} → {@code {"BTC":"…","ETH":"…"}}).
 */
@Component
public class StockLiveSources {

    public static final String HYPERLIQUID = "HYPERLIQUID";

    static final URI HYPERLIQUID_INFO = URI.create("https://api.hyperliquid.xyz/info");

    private final StockHttp http;

    public StockLiveSources(StockHttp http) {
        this.http = http;
    }

    /** 하이퍼리퀴드 심볼 → 중간 가격(부른 심볼들의 거래소마다 한 번) */
    public Map<String, Double> hyperliquid(Collection<String> symbols) {
        Map<String, Double> out = new HashMap<>();
        for (String dex : symbols.stream().map(StockLiveSources::dexOf).collect(Collectors.toSet())) {
            String body = dex.isEmpty() ? "{\"type\":\"allMids\"}" : "{\"type\":\"allMids\",\"dex\":\"" + dex.replaceAll("[^A-Za-z0-9_-]", "") + "\"}";
            JsonNode root = http.postJson(HYPERLIQUID, HYPERLIQUID_INFO, body);
            root.properties().forEach(e -> {
                double v = number(e.getValue());
                if (v > 0) {
                    out.put(e.getKey(), v);
                }
            });
        }
        return out;
    }

    static String dexOf(String symbol) {
        int i = symbol.indexOf(':');
        return i < 0 ? "" : symbol.substring(0, i);
    }

    static double number(JsonNode n) {
        if (n == null || n.isMissingNode() || n.isNull()) {
            return 0;
        }
        if (n.isNumber()) {
            return n.asDouble();
        }
        try {
            return Double.parseDouble(n.asString("").replace(",", "").strip());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
