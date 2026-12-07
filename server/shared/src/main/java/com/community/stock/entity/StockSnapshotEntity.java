package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 정규장 마감 스냅샷 한 줄({@code stock_snapshots}, shared V300 — 국내 항목 업무일 15:30 한국 · 미국 항목 평일 16:00 뉴욕 때의 값). 등락 기준 · 야간 카드 주간 종가 · 투표 판정이 읽는다.
 * 쓰기는 수집기의 네이티브 {@code INSERT … ON CONFLICT DO NOTHING}(먼저 찍힌 값을 지킨다), 엔티티는 읽기용.
 */
@Entity
@Table(name = "stock_snapshots")
@IdClass(StockSnapshotEntity.Key.class)
public class StockSnapshotEntity {

    @Id
    private String itemKey;

    @Id
    private LocalDate snapDate;

    private BigDecimal value;
    private String origin;

    protected StockSnapshotEntity() {
    }

    public String getItemKey() {
        return itemKey;
    }

    public LocalDate getSnapDate() {
        return snapDate;
    }

    public BigDecimal getValue() {
        return value;
    }

    public String getOrigin() {
        return origin;
    }

    /** 복합 키(항목 + 날짜) */
    public static class Key implements Serializable {

        private String itemKey;
        private LocalDate snapDate;

        protected Key() {
        }

        public Key(String itemKey, LocalDate snapDate) {
            this.itemKey = itemKey;
            this.snapDate = snapDate;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key that && Objects.equals(itemKey, that.itemKey) && Objects.equals(snapDate, that.snapDate);
        }

        @Override
        public int hashCode() {
            return Objects.hash(itemKey, snapDate);
        }
    }
}
