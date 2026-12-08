package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 코스피 공포·탐욕 자체 지수 한 시점({@code stock_kospi_fgi}, shared V308) — 국내 업무일의 정규장 마감({@code DAY}) · 그날 밤 야간 끝({@code NIGHT}).
 * 쓰기는 관리자 배치의 네이티브 UPSERT({@code StockKospiFgiStore}), 엔티티는 읽기용.
 */
@Entity
@Table(name = "stock_kospi_fgi")
@IdClass(StockKospiFgiEntity.Key.class)
public class StockKospiFgiEntity {

    @Id
    private LocalDate sessionDate;

    @Id
    private String session;

    private BigDecimal price;
    private BigDecimal funding;
    private BigDecimal value;
    private Short momentumScore;
    private Short volatilityScore;
    private Short strengthScore;
    private Short fundingScore;
    private Short fxScore;
    private Instant computedAt;

    protected StockKospiFgiEntity() {
    }

    public LocalDate getSessionDate() {
        return sessionDate;
    }

    public String getSession() {
        return session;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public BigDecimal getFunding() {
        return funding;
    }

    public BigDecimal getValue() {
        return value;
    }

    public Short getMomentumScore() {
        return momentumScore;
    }

    public Short getVolatilityScore() {
        return volatilityScore;
    }

    public Short getStrengthScore() {
        return strengthScore;
    }

    public Short getFundingScore() {
        return fundingScore;
    }

    public Short getFxScore() {
        return fxScore;
    }

    public Instant getComputedAt() {
        return computedAt;
    }

    /** 복합 키(업무일 + 시점) */
    public static class Key implements Serializable {

        private LocalDate sessionDate;
        private String session;

        protected Key() {
        }

        public Key(LocalDate sessionDate, String session) {
            this.sessionDate = sessionDate;
            this.session = session;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key that && Objects.equals(sessionDate, that.sessionDate) && Objects.equals(session, that.session);
        }

        @Override
        public int hashCode() {
            return Objects.hash(sessionDate, session);
        }
    }
}
