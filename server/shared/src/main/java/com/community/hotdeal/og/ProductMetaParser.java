package com.community.hotdeal.og;

import com.community.hotdeal.og.DealPageFetcher.ProductMeta;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 상품 페이지 본문에서 가격과 「상품 페이지 표시」를 뽑는다(주소로 핫딜 쓰기 — hotdeal-url-draft-contract 「필드·검증」). HTML 해석기를 들이지 않는다({@link OgParser} 와 같은 정규식).
 *
 * <ul>
 *   <li><b>가격</b>: 메타 {@code product:price:amount} → {@code og:price:amount}(통화 메타 {@code product:price:currency}·{@code og:price:currency} 가 있으면 KRW 일 때만) →
 *       JSON-LD({@code <script type="application/ld+json">}) 의 {@code @type Product} 의 {@code offers.price}(없으면 {@code lowPrice}, {@code priceCurrency} 가 있으면 KRW 만,
 *       {@code @graph}·배열 안도 본다). 1원 이상 100억 원 미만 정수(소수는 반올림)만. 못 읽으면 null — 실패가 아니라 운영자가 적는다.</li>
 *   <li><b>상품 페이지 표시</b>: {@code og:type} 에 product 가 들었거나 · 가격 메타가 있거나 · JSON-LD Product 가 있다.</li>
 * </ul>
 * 뽑은 값은 운영자가 검수하는 초안의 미리 채움이다(그대로 게시되지 않는다).
 */
public final class ProductMetaParser {

    private static final Pattern META = Pattern.compile("<meta\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern LD_JSON = Pattern.compile("<script\\b[^>]*type\\s*=\\s*[\"']?application/ld\\+json[\"']?[^>]*>(.*?)</script>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final long PRICE_MAX = 10_000_000_000L;
    /** JSON-LD 블록 수·한 블록 글자 수 한도(큰 페이지에서 오래 붙잡지 않는다) */
    private static final int LD_BLOCKS_MAX = 20;
    private static final int LD_CHARS_MAX = 200_000;
    private static final int DEPTH_MAX = 8;

    private ProductMetaParser() {
    }

    public static ProductMeta parse(byte[] body, String headerCharset) {
        if (body == null || body.length == 0) {
            return ProductMeta.NONE;
        }
        String html = new String(body, OgParser.charset(body, headerCharset));
        Map<String, String> meta = new HashMap<>();
        Matcher m = META.matcher(html);
        while (m.find()) {
            Map<String, String> attrs = OgParser.attrs(m.group());
            String key = attrs.containsKey("property") ? attrs.get("property") : attrs.get("name");
            String content = attrs.get("content");
            if (key != null && content != null) {
                meta.putIfAbsent(key.toLowerCase(Locale.ROOT), content.strip());
            }
        }
        boolean product = meta.getOrDefault("og:type", "").toLowerCase(Locale.ROOT).contains("product");
        Long price = metaPrice(meta, "product:price:amount", "product:price:currency");
        if (price == null) {
            price = metaPrice(meta, "og:price:amount", "og:price:currency");
        }
        if (price != null || meta.containsKey("product:price:amount") || meta.containsKey("og:price:amount")) {
            product = true;
        }
        Matcher ld = LD_JSON.matcher(html);
        int blocks = 0;
        while (ld.find() && blocks++ < LD_BLOCKS_MAX) {
            String text = ld.group(1).strip();
            if (text.isEmpty() || text.length() > LD_CHARS_MAX) {
                continue;
            }
            JsonNode root;
            try {
                root = JSON.readTree(text);
            } catch (JacksonException | IllegalArgumentException e) {
                continue; // 깨진 JSON-LD — 다음 블록
            }
            LdResult found = walk(root, 0);
            if (found.product()) {
                product = true;
            }
            if (price == null && found.price() != null) {
                price = found.price();
            }
            if (product && price != null) {
                break;
            }
        }
        return new ProductMeta(price, product);
    }

    private record LdResult(boolean product, Long price) {

        static final LdResult NONE = new LdResult(false, null);
    }

    private static LdResult walk(JsonNode node, int depth) {
        if (node == null || depth > DEPTH_MAX) {
            return LdResult.NONE;
        }
        if (node.isArray()) {
            boolean product = false;
            for (JsonNode child : node) {
                LdResult r = walk(child, depth + 1);
                if (r.price() != null) {
                    return r;
                }
                product |= r.product();
            }
            return new LdResult(product, null);
        }
        if (!node.isObject()) {
            return LdResult.NONE;
        }
        if (node.has("@graph")) {
            return walk(node.get("@graph"), depth + 1);
        }
        if (!isProduct(node.get("@type"))) {
            return LdResult.NONE;
        }
        return new LdResult(true, offerPrice(node.get("offers"), depth + 1));
    }

    private static boolean isProduct(JsonNode type) {
        if (type == null) {
            return false;
        }
        if (type.isArray()) {
            for (JsonNode t : type) {
                if (isProduct(t)) {
                    return true;
                }
            }
            return false;
        }
        String t = type.isString() ? type.asString() : "";
        return "Product".equalsIgnoreCase(t) || "ProductGroup".equalsIgnoreCase(t) || t.endsWith("/Product");
    }

    private static Long offerPrice(JsonNode offers, int depth) {
        if (offers == null || depth > DEPTH_MAX) {
            return null;
        }
        if (offers.isArray()) {
            for (JsonNode o : offers) {
                Long p = offerPrice(o, depth + 1);
                if (p != null) {
                    return p;
                }
            }
            return null;
        }
        if (!offers.isObject()) {
            return null;
        }
        JsonNode currency = offers.get("priceCurrency");
        if (currency != null && currency.isString() && !currency.asString().isBlank() && !"KRW".equalsIgnoreCase(currency.asString().strip())) {
            return null;
        }
        Long price = number(offers.get("price"));
        if (price == null) {
            price = number(offers.get("lowPrice"));
        }
        if (price == null && offers.has("priceSpecification")) {
            return offerPrice(offers.get("priceSpecification"), depth + 1);
        }
        return price;
    }

    private static Long metaPrice(Map<String, String> meta, String amountKey, String currencyKey) {
        String currency = meta.get(currencyKey);
        if (currency != null && !currency.isBlank() && !"KRW".equalsIgnoreCase(currency.strip())) {
            return null;
        }
        return amount(meta.get(amountKey));
    }

    private static Long number(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            return bounded(node.decimalValue());
        }
        return node.isString() ? amount(node.asString()) : null;
    }

    /** {@code "12,900"}·{@code "12900.00"}·{@code "₩12,900"} → 12900. 숫자가 아니면 null */
    static Long amount(String raw) {
        if (raw == null) {
            return null;
        }
        String t = OgParser.unescape(raw).replaceAll("[\\s,₩원]", "");
        if (t.isEmpty() || !t.matches("\\d{1,13}(\\.\\d{1,4})?")) {
            return null;
        }
        try {
            return bounded(new BigDecimal(t));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Long bounded(BigDecimal value) {
        if (value == null) {
            return null;
        }
        BigDecimal rounded = value.setScale(0, RoundingMode.HALF_UP);
        if (rounded.signum() <= 0 || rounded.compareTo(BigDecimal.valueOf(PRICE_MAX)) >= 0) {
            return null;
        }
        return rounded.longValueExact();
    }
}
