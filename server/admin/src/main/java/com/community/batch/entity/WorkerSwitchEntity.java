package com.community.batch.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 상시 작업 하나의 켜짐 여부 — shared V356 의 {@code worker_switches}(docs/features/batch-workers-contract.md). 작업의 정의(이름·묶음·주기 설정 키)는 코드
 * ({@code WorkerCatalog})가 원천이고 이 행은 켜짐·마지막으로 바꾼 사람·까닭만 든다. <b>행이 없으면 켜짐</b>이다(지금의 13개는 마이그레이션이 켜진 채로 넣어 둔다).
 * 바꾸는 일은 행을 쓰기 잠금으로 읽은 트랜잭션 안에서 {@link #change} 로만 한다(변경 감지).
 */
@Entity
@Table(name = "worker_switches")
public class WorkerSwitchEntity {

    @Id
    private String workerKey;

    private boolean enabled;

    /** 끈 까닭(꺼져 있을 때만 — 켜면 지운다) */
    private String reason;

    /** 마지막으로 켜거나 끈 운영자. 마이그레이션이 넣은 행은 null */
    private Long updatedBy;

    private Instant updatedAt;

    protected WorkerSwitchEntity() {
    }

    /** 행이 없던 작업을 처음 켜거나 끈다 */
    public static WorkerSwitchEntity create(String workerKey, boolean enabled, String reason, long operatorId, Instant now) {
        WorkerSwitchEntity row = new WorkerSwitchEntity();
        row.workerKey = workerKey;
        row.change(enabled, reason, operatorId, now);
        return row;
    }

    /** 켜거나 끈다 — 켤 때는 까닭을 지운다 */
    public void change(boolean enabled, String reason, long operatorId, Instant now) {
        this.enabled = enabled;
        this.reason = enabled ? null : reason;
        this.updatedBy = operatorId;
        this.updatedAt = now;
    }

    public String getWorkerKey() {
        return workerKey;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String getReason() {
        return reason;
    }

    public Long getUpdatedBy() {
        return updatedBy;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
