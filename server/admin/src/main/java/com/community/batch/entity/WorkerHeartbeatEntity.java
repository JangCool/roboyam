package com.community.batch.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/**
 * 짧은 주기 워커의 기록 — shared V61 의 {@code worker_heartbeats}, <b>읽기 전용</b>(상시 작업 목록 화면이 읽는다). 쓰기는 shared {@code WorkerHeartbeats} 가
 * 업무 트랜잭션 밖에서 upsert 로 한다(워커마다 한 줄 — 관리자 서버가 여러 대면 마지막에 쓴 서버의 기록이 남는다).
 */
@Entity
@Immutable
@Table(name = "worker_heartbeats")
public class WorkerHeartbeatEntity {

    @Id
    private String workerKey;

    private Integer nodeId;

    private Instant lastSuccessAt;

    private Long lastCount;

    /** 가린 오류 한 줄(BatchErrorText) */
    private String lastError;

    private Instant lastErrorAt;

    private Instant updatedAt;

    protected WorkerHeartbeatEntity() {
    }

    public String getWorkerKey() {
        return workerKey;
    }

    public Integer getNodeId() {
        return nodeId;
    }

    public Instant getLastSuccessAt() {
        return lastSuccessAt;
    }

    public Long getLastCount() {
        return lastCount;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getLastErrorAt() {
        return lastErrorAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
