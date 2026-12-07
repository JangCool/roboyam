package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 공포·탐욕 지수 하루 값({@code stock_fear_greed}, shared V300 — 지금은 코인만, alternative.me). 쓰기는 하루 배치의 네이티브 UPSERT, 엔티티는 읽기용.
 */
@Entity
@Table(name = "stock_fear_greed")
@IdClass(StockFearGreedEntity.Key.class)
public class StockFearGreedEntity {

    @Id
    private String target;

    @Id
    private LocalDate indexDate;

    private short value;

    protected StockFearGreedEntity() {
    }

    public String getTarget() {
        return target;
    }

    public LocalDate getIndexDate() {
        return indexDate;
    }

    public short getValue() {
        return value;
    }

    /** 복합 키(대상 + 날짜) */
    public static class Key implements Serializable {

        private String target;
        private LocalDate indexDate;

        protected Key() {
        }

        public Key(String target, LocalDate indexDate) {
            this.target = target;
            this.indexDate = indexDate;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key that && Objects.equals(target, that.target) && Objects.equals(indexDate, that.indexDate);
        }

        @Override
        public int hashCode() {
            return Objects.hash(target, indexDate);
        }
    }
}
