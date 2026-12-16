package com.community.batch.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 상시 작업 카탈로그({@code WorkerCatalog})에 없는 작업이다(404). */
public class WorkerJobNotFoundException extends CommonException {

    public WorkerJobNotFoundException() {
        super(HttpStatus.NOT_FOUND, "WORKER_JOB_NOT_FOUND", new MessageRef("error.WORKER_JOB_NOT_FOUND"));
    }
}
