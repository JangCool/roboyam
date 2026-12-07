package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * 시세 항목 한 줄({@code stock_items}, shared V300) — 묶음·차례·이름·출처와 실시간 항목의 거래소 심볼·배수. 묶음·종류·출처·단위는 화면 계약의 글자 그대로다
 * ({@code useStockApi.types.ts} {@code StockGroupKey}·{@code StockItemType}·{@code StockSource}·{@code StockUnit}). 관리자는 켜기/끄기·심볼·배수만 바꾼다({@link #configure}).
 */
@Entity
@Table(name = "stock_items")
public class StockItemEntity {

    @Id
    private String itemKey;

    private String groupKey;
    private int sortOrder;
    private String itemType;
    private String name;
    private String nameEn;
    private String code;
    private String market;
    private String extCode;
    private String source;
    private String unit;
    private short decimals;
    private boolean estimate;
    private boolean enabled;
    private String hlSymbol;
    private BigDecimal multiplier;
    private boolean krw;
    private Long updatedBy;
    private Instant updatedAt;

    protected StockItemEntity() {
    }

    /** 관리자가 바꾸는 칸 — 켜기/끄기 · 하이퍼리퀴드 심볼 · 배수 */
    public void configure(boolean enabled, String hlSymbol, BigDecimal multiplier, long operatorId, Instant now) {
        this.enabled = enabled;
        this.hlSymbol = hlSymbol;
        this.multiplier = multiplier;
        this.updatedBy = operatorId;
        this.updatedAt = now;
    }

    public String getItemKey() {
        return itemKey;
    }

    public String getGroupKey() {
        return groupKey;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public String getItemType() {
        return itemType;
    }

    public String getName() {
        return name;
    }

    public String getNameEn() {
        return nameEn;
    }

    public String getCode() {
        return code;
    }

    public String getMarket() {
        return market;
    }

    public String getExtCode() {
        return extCode;
    }

    public String getSource() {
        return source;
    }

    public String getUnit() {
        return unit;
    }

    public short getDecimals() {
        return decimals;
    }

    public boolean isEstimate() {
        return estimate;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String getHlSymbol() {
        return hlSymbol;
    }

    public BigDecimal getMultiplier() {
        return multiplier;
    }

    public boolean isKrw() {
        return krw;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
