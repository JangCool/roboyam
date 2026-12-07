package com.community.stock.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 주식 페이지 서버 설정({@code irobit.stock.*}, irobit-shared.yml). 시세는 키 없는 공개 API 만 쓴다. 공시 소식의 DART 인증키는 설정 파일이 아니라
 * 관리자 화면에서 넣어 암호화해 DB 에 둔다({@code StockDartKeys}).
 *
 * @param livePollMillis 실시간 수집 간격(관리자 서버, 기본 5초)
 */
@ConfigurationProperties("irobit.stock")
public record StockProperties(long livePollMillis) {

    public StockProperties {
        livePollMillis = livePollMillis <= 0 ? 5000 : Math.max(1000, livePollMillis);
    }
}
