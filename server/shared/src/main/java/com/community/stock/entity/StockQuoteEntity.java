package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 항목의 최신 값({@code stock_quotes}, shared V300 — 항목마다 1행). 등락({@link #getChangePct})·기준({@link #getRefValue})은 마감 스냅샷이 아직 없으면 null 이다. 쓰기는 수집기의 몰아 쓰기({@code StockMarketStore} 네이티브 UPSERT)만 하고 엔티티는 읽기에 쓴다.
 */
@Entity
@Table(name = "stock_quotes")
public class StockQuoteEntity {

    @Id
    private String itemKey;

    private BigDecimal value;
    private BigDecimal changePct;
    private boolean checking;
    private String source;
    private BigDecimal refValue;
    private LocalDate refDate;
    private Instant updatedAt;

    protected StockQuoteEntity() {
    }

    public String getItemKey() {
        return itemKey;
    }

    public BigDecimal getValue() {
        return value;
    }

    public BigDecimal getChangePct() {
        return changePct;
    }

    public boolean isChecking() {
        return checking;
    }

    public String getSource() {
        return source;
    }

    public BigDecimal getRefValue() {
        return refValue;
    }

    public LocalDate getRefDate() {
        return refDate;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
