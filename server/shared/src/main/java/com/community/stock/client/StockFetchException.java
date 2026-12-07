package com.community.stock.client;

import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

/** 시세 출처 받기 실패 — 메시지는 출처 이름과 사유 코드뿐이다(키·주소 쿼리·응답 본문을 싣지 않는다) */
public class StockFetchException extends RuntimeException {

    private final String source;
    private final String reason;

    public StockFetchException(String source, String reason) {
        super(source + " " + reason);
        this.source = source;
        this.reason = reason;
    }

    static StockFetchException of(String source, RuntimeException e) {
        if (e instanceof ResourceAccessException) {
            return new StockFetchException(source, "TIMEOUT");
        }
        if (e instanceof RestClientResponseException http) {
            return new StockFetchException(source, "HTTP_" + http.getStatusCode().value());
        }
        return new StockFetchException(source, e.getClass().getSimpleName());
    }

    public String source() {
        return source;
    }

    public String reason() {
        return reason;
    }
}
