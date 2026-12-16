package com.community.stock.client;

import java.net.URI;
import java.time.Duration;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 시세 출처 HTTP 한 번 — 본문을 글자로 받아 돌려준다. 실패는 {@link StockFetchException}(출처 이름 + 사유만 — 주소의 쿼리(키)는 싣지 않는다).
 *
 * <p>관리자 배치가 부르는 받기는 {@link #getRetrying}·{@link #getJsonRetrying} 로 — 읽기를 더 오래 기다리고(배치용 클라이언트), 잠깐의 끊김(시간 초과·연결 오류·5xx·429·빈 응답)이면
 * {@link #RETRY_DELAY}·그 두 배 뒤 {@link #RETRIES}번 더 부른다(운영 2026-12-16~17 DART·ECB 시간 초과로 공시·하루 수집이 하루 열 번 넘게 실패했다).
 * 화면 요청이 기다리는 받기(실시간 시세 등)는 늦어지지 않게 한 번만 부른다.
 */
public class StockHttp {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** 파일 한 번 받기의 최대 크기(DART 회사 목록 zip 은 수 MB) — 넘으면 {@code TOO_LARGE} */
    static final int MAX_FILE_BYTES = 64 * 1024 * 1024;

    static final int RETRIES = 2;
    static final Duration RETRY_DELAY = Duration.ofSeconds(2);
    private static final RetryTemplate RETRY = new RetryTemplate(RetryPolicy.builder().maxRetries(RETRIES).delay(RETRY_DELAY).multiplier(2)
            .predicate(StockHttp::transientFailure).build());

    private final RestClient client;
    /** 배치 받기용(읽기를 길게 기다린다 — {@link #getRetrying}) */
    private final RestClient batch;
    /** 파일 받기용(읽기를 더 길게 기다린다) */
    private final RestClient files;

    public StockHttp(RestClient client) {
        this(client, client, client);
    }

    public StockHttp(RestClient client, RestClient batch, RestClient files) {
        this.client = client;
        this.batch = batch;
        this.files = files;
    }

    public String get(String source, URI uri) {
        return get(client, source, uri);
    }

    private static String get(RestClient client, String source, URI uri) {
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

    /** {@link #get} — 잠깐의 끊김이면 다시 부른다(배치용) */
    public String getRetrying(String source, URI uri) {
        return retrying(() -> get(batch, source, uri));
    }

    /** {@link #getBytes} — 잠깐의 끊김이면 다시 부른다(배치용) */
    public byte[] getBytesRetrying(String source, URI uri) {
        return retrying(() -> getBytes(source, uri));
    }

    /** {@link #getJson} — 잠깐의 끊김이면 다시 부른다(배치용). JSON 이 아니면 다시 부르지 않는다 */
    public JsonNode getJsonRetrying(String source, URI uri) {
        return parse(source, getRetrying(source, uri));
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

    /** 다시 불러 볼 만한 실패 — 시간 초과·연결 오류(TIMEOUT)·서버 오류(5xx)·요청 한도(429)·빈 응답·그 밖의 RestClient 오류. 4xx·JSON 아님은 다시 불러도 같다 */
    static boolean transientFailure(Throwable e) {
        if (!(e instanceof StockFetchException f)) {
            return false;
        }
        String reason = f.reason();
        return "TIMEOUT".equals(reason) || "EMPTY".equals(reason) || "HTTP_429".equals(reason) || reason.startsWith("HTTP_5") || reason.endsWith("Exception");
    }

    private static <T> T retrying(java.util.function.Supplier<T> call) {
        try {
            return RETRY.execute(call::get);
        } catch (RetryException e) {
            if (e.getLastException() instanceof RuntimeException last) {
                throw last;
            }
            throw new IllegalStateException(e.getLastException());
        }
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
