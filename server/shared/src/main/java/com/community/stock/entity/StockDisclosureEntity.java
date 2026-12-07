package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 공시 소식 한 줄({@code stock_disclosures}, shared V300) — DART 공시검색에서 「주요」로 나눈 유가증권·코스닥 공시. 쓰기는 공시 배치의 네이티브
 * {@code INSERT … ON CONFLICT DO NOTHING}(처음 본 시각을 지킨다), 엔티티는 읽기·정리용.
 */
@Entity
@Table(name = "stock_disclosures")
public class StockDisclosureEntity {

    @Id
    private String rcpNo;

    private String corpName;
    private String stockCode;
    private String reportNm;
    private String kind;
    private String pblntfTy;
    private String corpCls;
    private LocalDate rceptDt;
    private Instant receivedAt;

    protected StockDisclosureEntity() {
    }

    public String getRcpNo() {
        return rcpNo;
    }

    public String getCorpName() {
        return corpName;
    }

    public String getStockCode() {
        return stockCode;
    }

    public String getReportNm() {
        return reportNm;
    }

    public String getKind() {
        return kind;
    }

    public String getPblntfTy() {
        return pblntfTy;
    }

    public String getCorpCls() {
        return corpCls;
    }

    public LocalDate getRceptDt() {
        return rceptDt;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }
}
