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

    /** 파일 한 번 받기의 최대 크기(DART 회사 목록 zip 은 수 MB) — 넘으면 {@code TOO_LARGE} */
    static final int MAX_FILE_BYTES = 64 * 1024 * 1024;

    private final RestClient client;
    /** 파일 받기용(읽기를 길게 기다린다) */
    private final RestClient files;

    public StockHttp(RestClient client) {
        this(client, client);
    }

    public StockHttp(RestClient client, RestClient files) {
        this.client = client;
        this.files = files;
    }

    public String get(String source, URI uri) {
        try {
            return client.get().uri(uri).accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_XML, MediaType.TEXT_XML, MediaType.ALL).retrieve().body(String.class);
        } catch (RuntimeException e) {
            throw StockFetchException.of(source, e);
        }
    }

    /** 파일(바이너리) 한 번 — 본문 바이트 그대로. 비었으면 {@code EMPTY}, {@link #MAX_FILE_BYTES} 를 넘으면 {@code TOO_LARGE} */
    public byte[] getBytes(String source, URI uri) {
        byte[] body;
        try {
            body = files.get().uri(uri).accept(MediaType.APPLICATION_OCTET_STREAM, MediaType.ALL).retrieve().body(byte[].class);
        } catch (RuntimeException e) {
            throw StockFetchException.of(source, e);
        }
        if (body == null || body.length == 0) {
            throw new StockFetchException(source, "EMPTY");
        }
        if (body.length > MAX_FILE_BYTES) {
            throw new StockFetchException(source, "TOO_LARGE");
        }
        return body;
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
