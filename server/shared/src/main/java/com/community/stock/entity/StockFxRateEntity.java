package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * ECB 기준환율에서 교차 환산한 원/달러 하루 값({@code stock_fx_rates}, shared V300 — 키 없음). 쓰기는 하루 배치의 네이티브 UPSERT, 엔티티는 읽기용.
 */
@Entity
@Table(name = "stock_fx_rates")
public class StockFxRateEntity {

    @Id
    private LocalDate rateDate;

    private BigDecimal usdKrw;

    protected StockFxRateEntity() {
    }

    public LocalDate getRateDate() {
        return rateDate;
    }

    public BigDecimal getUsdKrw() {
        return usdKrw;
    }
}
