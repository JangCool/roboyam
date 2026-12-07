package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/** 회원 관심 항목 한 줄({@code stock_watchlist}, shared V300). 담은 차례 = {@code createdAt} */
@Entity
@Table(name = "stock_watchlist")
@IdClass(StockWatchEntity.Key.class)
public class StockWatchEntity {

    @Id
    private Long userId;

    @Id
    private String itemKey;

    private Instant createdAt;

    protected StockWatchEntity() {
    }

    public static StockWatchEntity create(long userId, String itemKey, Instant now) {
        StockWatchEntity row = new StockWatchEntity();
        row.userId = userId;
        row.itemKey = itemKey;
        row.createdAt = now;
        return row;
    }

    public String getItemKey() {
        return itemKey;
    }

    /** 복합 키(회원 + 항목) */
    public static class Key implements Serializable {

        private Long userId;
        private String itemKey;

        protected Key() {
        }

        public Key(Long userId, String itemKey) {
            this.userId = userId;
            this.itemKey = itemKey;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key that && Objects.equals(userId, that.userId) && Objects.equals(itemKey, that.itemKey);
        }

        @Override
        public int hashCode() {
            return Objects.hash(userId, itemKey);
        }
    }
}
