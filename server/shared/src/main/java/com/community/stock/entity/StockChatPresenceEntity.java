package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 주식 채팅 접속 수 한 줄({@code stock_chat_presence}, shared V309) — api 서버(프로세스)마다 자기 SSE 연결 수를 15초마다 덮어쓴다(UPSERT 는 {@code StockChatStore#writePresence}).
 * 접속 수 = 최근 60초 안에 적힌 줄의 합.
 */
@Entity
@Table(name = "stock_chat_presence")
public class StockChatPresenceEntity {

    @Id
    private String instanceId;

    private int connections;
    private Instant updatedAt;

    protected StockChatPresenceEntity() {
    }

    public String getInstanceId() {
        return instanceId;
    }

    public int getConnections() {
        return connections;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
