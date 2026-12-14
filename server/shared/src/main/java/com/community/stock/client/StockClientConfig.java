package com.community.stock.client;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * 시세 출처 HTTP({@link StockHttp}) — 몇 초마다 부르는 실시간 출처가 있어 짧게 기다린다(연결 3초 · 읽기 8초). 다른 곳으로 넘기지 않는다(redirect 막음).
 * 관리자 서버의 수집기만 부른다(회원 요청 안이 아니다).
 */
@Configuration
public class StockClientConfig {

    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    static final Duration READ_TIMEOUT = Duration.ofSeconds(8);
    /**
     * 파일 받기({@link StockHttp#getBytes} — DART 회사 목록 zip 수 MB)의 읽기 기다림 — 본문을 다 받을 때까지 센다.
     * 운영 서버(시드니)에서 DART 는 초당 약 13KB 라 zip 받기에 4~5분 걸린다 — 60초면 늘 끊겨 10분으로 늘림(2026-12-14 상장사 목록 배치 실패).
     */
    static final Duration FILE_READ_TIMEOUT = Duration.ofMinutes(10);

    @Bean
    public StockHttp stockHttp() {
        return new StockHttp(client(READ_TIMEOUT), client(FILE_READ_TIMEOUT));
    }

    private static RestClient client(Duration readTimeout) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT).followRedirects(HttpClient.Redirect.NEVER).build());
        factory.setReadTimeout(readTimeout);
        return RestClient.builder().requestFactory(factory).defaultHeader("User-Agent", "irobit-stock/1.0").build();
    }
}
