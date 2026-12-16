package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 주식 채팅 지수 카드를 올린 기록({@code stock_chat_index_posts}, shared V357) — 종류 키 · 한국 날짜마다 한 줄. 쓰기는 {@code INSERT … ON CONFLICT DO NOTHING}
 * ({@code StockChatStore#claimIndexPost}), 엔티티는 읽기용.
 */
@Entity
@Table(name = "stock_chat_index_posts")
@IdClass(StockChatIndexPostEntity.Key.class)
public class StockChatIndexPostEntity {

    @Id
    private String eventKey;

    @Id
    private LocalDate tradeDate;

    private long messageId;
    private String title;
    private Instant createdAt;

    protected StockChatIndexPostEntity() {
    }

    public String getEventKey() {
        return eventKey;
    }

    public LocalDate getTradeDate() {
        return tradeDate;
    }

    public long getMessageId() {
        return messageId;
    }

    public String getTitle() {
        return title;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** 복합 키(종류 키 + 날짜) */
    public static class Key implements Serializable {

        private String eventKey;
        private LocalDate tradeDate;

        protected Key() {
        }

        public Key(String eventKey, LocalDate tradeDate) {
            this.eventKey = eventKey;
            this.tradeDate = tradeDate;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(eventKey, k.eventKey) && Objects.equals(tradeDate, k.tradeDate);
        }

        @Override
        public int hashCode() {
            return Objects.hash(eventKey, tradeDate);
        }
    }
}
