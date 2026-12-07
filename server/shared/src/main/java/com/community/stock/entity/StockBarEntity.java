package com.community.stock.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/** 일봉 한 칸({@code stock_bars}, shared V300). 쓰기는 수집기의 네이티브 UPSERT, 엔티티는 읽기 전용 */
@Entity
@Table(name = "stock_bars")
@IdClass(StockBarEntity.Key.class)
public class StockBarEntity {

    @Id
    private String itemKey;

    @Id
    private LocalDate barDate;

    @Column(name = "open")
    private BigDecimal open;
    @Column(name = "high")
    private BigDecimal high;
    @Column(name = "low")
    private BigDecimal low;
    @Column(name = "close")
    private BigDecimal close;
    private Long volume;
    private BigDecimal changePct;

    protected StockBarEntity() {
    }

    public String getItemKey() {
        return itemKey;
    }

    public LocalDate getBarDate() {
        return barDate;
    }

    public BigDecimal getOpen() {
        return open;
    }

    public BigDecimal getHigh() {
        return high;
    }

    public BigDecimal getLow() {
        return low;
    }

    public BigDecimal getClose() {
        return close;
    }

    public Long getVolume() {
        return volume;
    }

    public BigDecimal getChangePct() {
        return changePct;
    }

    /** 복합 키(항목 + 날짜) */
    public static class Key implements Serializable {

        private String itemKey;
        private LocalDate barDate;

        protected Key() {
        }

        public Key(String itemKey, LocalDate barDate) {
            this.itemKey = itemKey;
            this.barDate = barDate;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key that && Objects.equals(itemKey, that.itemKey) && Objects.equals(barDate, that.barDate);
        }

        @Override
        public int hashCode() {
            return Objects.hash(itemKey, barDate);
        }
    }
}
