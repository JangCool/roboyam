package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

/** 경제 일정 한 줄({@code stock_events}, shared V300 — 운영자 입력 표). 제목은 운영자 문구 그대로 */
@Entity
@Table(name = "stock_events")
public class StockEventEntity {

    @Id
    private Long id;

    private LocalDate eventDate;
    private Instant eventAt;
    private String title;
    private String country;

    @Enumerated(EnumType.STRING)
    private StockEventImportance importance;

    private Long createdBy;
    private Instant createdAt;
    private Instant updatedAt;

    protected StockEventEntity() {
    }

    public static StockEventEntity create(long id, LocalDate date, Instant at, String title, String country, StockEventImportance importance, Long createdBy, Instant now) {
        StockEventEntity row = new StockEventEntity();
        row.id = id;
        row.createdBy = createdBy;
        row.createdAt = now;
        row.change(date, at, title, country, importance, now);
        return row;
    }

    public void change(LocalDate date, Instant at, String title, String country, StockEventImportance importance, Instant now) {
        this.eventDate = date;
        this.eventAt = at;
        this.title = title;
        this.country = country;
        this.importance = importance;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public LocalDate getEventDate() {
        return eventDate;
    }

    public Instant getEventAt() {
        return eventAt;
    }

    public String getTitle() {
        return title;
    }

    public String getCountry() {
        return country;
    }

    public StockEventImportance getImportance() {
        return importance;
    }
}
