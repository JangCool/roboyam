package com.community.stock.client;

import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 시세 출처 HTTP 한 번 — 본문을 글자로 받아 돌려준다. 실패는 {@link StockFetchException}(출처 이름 + 사유만 — 주소의 쿼리(키)는 싣지 않는다).
 */
public class StockHttp {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final RestClient client;

    public StockHttp(RestClient client) {
        this.client = client;
    }

    public String get(String source, URI uri) {
        try {
            return client.get().uri(uri).accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_XML, MediaType.TEXT_XML, MediaType.ALL).retrieve().body(String.class);
        } catch (RuntimeException e) {
            throw StockFetchException.of(source, e);
        }
    }

    public JsonNode getJson(String source, URI uri) {
        return parse(source, get(source, uri));
    }

    public JsonNode postJson(String source, URI uri, String body) {
        String text;
        try {
            text = client.post().uri(uri).contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON).body(body).retrieve().body(String.class);
        } catch (RuntimeException e) {
            throw StockFetchException.of(source, e);
        }
        return parse(source, text);
    }

    static JsonNode parse(String source, String body) {
        if (body == null || body.isBlank()) {
            throw new StockFetchException(source, "EMPTY");
        }
        try {
            return JSON.readTree(body);
        } catch (JacksonException e) {
            throw new StockFetchException(source, "NOT_JSON");
        }
    }
}
