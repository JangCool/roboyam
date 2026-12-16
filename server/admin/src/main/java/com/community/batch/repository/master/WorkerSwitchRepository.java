package com.community.batch.repository.master;

import com.community.batch.entity.WorkerSwitchEntity;
import com.community.zconfiguration.jpa.IrobitRepository;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;

public interface WorkerSwitchRepository extends IrobitRepository<WorkerSwitchEntity, String> {

    /** 행을 쓰기 잠금으로 읽는다 — 같은 작업을 동시에 켜고 끄는 요청을 줄 세울 때. 트랜잭션 안에서만 의미가 있다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<WorkerSwitchEntity> findWithLockByWorkerKey(String workerKey);
}
