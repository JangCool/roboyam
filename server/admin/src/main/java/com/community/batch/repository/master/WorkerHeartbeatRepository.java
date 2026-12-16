package com.community.batch.repository.master;

import com.community.batch.entity.WorkerHeartbeatEntity;
import com.community.zconfiguration.jpa.IrobitRepository;

/** 워커 기록 읽기 — 쓰기는 shared {@code WorkerHeartbeats}(upsert)만 한다 */
public interface WorkerHeartbeatRepository extends IrobitRepository<WorkerHeartbeatEntity, String> {
}
