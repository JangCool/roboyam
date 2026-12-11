package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 주식 채팅 접속자 한 사람({@code stock_chat_presence}, shared V324 — V309 의 서버별 연결 수를 사람별 줄로 바꿈).
 * {@code viewerKey} = 회원 {@code m:회원ID} · 비회원 {@code g:브라우저ID} · 둘 다 없으면 {@code c:연결ID}. api 서버가 15초마다 덮어쓴다(UPSERT 는
 * {@code StockChatStore#writePresence}). 접속 수 = 최근 60초 안에 적힌 줄 수.
 */
@Entity
@Table(name = "stock_chat_presence")
public class StockChatPresenceEntity {

    @Id
    private String viewerKey;

    private String instanceId;
    private Instant seenAt;

    protected StockChatPresenceEntity() {
    }

    public String getViewerKey() {
        return viewerKey;
    }

    public String getInstanceId() {
        return instanceId;
    }

    public Instant getSeenAt() {
        return seenAt;
    }
}
