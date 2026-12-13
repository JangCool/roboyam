package com.community.history.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** 역사관 정정 — {@code history_corrections}(V342). 덧붙임만 — 고치거나 지우지 않는다 */
@Entity
@Table(name = "history_corrections")
public class HistoryCorrectionEntity {

    @Id
    private Long id;
    private Long entryId;
    private String body;
    private Long createdBy;
    private Instant createdAt;

    protected HistoryCorrectionEntity() {
    }

    public static HistoryCorrectionEntity create(long id, long entryId, String body, Long operatorId, Instant now) {
        HistoryCorrectionEntity e = new HistoryCorrectionEntity();
        e.id = id;
        e.entryId = entryId;
        e.body = HistoryEntryEntity.cut(body, 1000);
        e.createdBy = operatorId;
        e.createdAt = now;
        return e;
    }

    public Long getId() {
        return id;
    }

    public Long getEntryId() {
        return entryId;
    }

    public String getBody() {
        return body;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
