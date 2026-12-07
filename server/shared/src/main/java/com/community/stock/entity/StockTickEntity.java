package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/** 5분 흐름 한 칸({@code stock_ticks}, shared V300 — 칸 시작 시각, 그 칸의 마지막 값). 쓰기는 수집기의 네이티브 UPSERT, 엔티티는 읽기·정리용 */
@Entity
@Table(name = "stock_ticks")
@IdClass(StockTickEntity.Key.class)
public class StockTickEntity {

    @Id
    private String itemKey;

    @Id
    private Instant tickAt;

    private BigDecimal value;

    protected StockTickEntity() {
    }

    public String getItemKey() {
        return itemKey;
    }

    public Instant getTickAt() {
        return tickAt;
    }

    public BigDecimal getValue() {
        return value;
    }

    /** 복합 키(항목 + 칸 시각) */
    public static class Key implements Serializable {

        private String itemKey;
        private Instant tickAt;

        protected Key() {
        }

        public Key(String itemKey, Instant tickAt) {
            this.itemKey = itemKey;
            this.tickAt = tickAt;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key that && Objects.equals(itemKey, that.itemKey) && Objects.equals(tickAt, that.tickAt);
        }

        @Override
        public int hashCode() {
            return Objects.hash(itemKey, tickAt);
        }
    }
}
