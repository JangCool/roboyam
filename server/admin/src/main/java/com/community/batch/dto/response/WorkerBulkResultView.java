package com.community.batch.dto.response;

import java.util.List;

/**
 * {@code POST /api/admin/worker-jobs/bulk-toggle} — 작업마다 따로 처리한 결과(요청 차례, 같은 키는 한 번만)와 처리 뒤의 목록 전체(배치 {@code bulk-toggle} 과 같은 모양).
 *
 * @param done   처리한 작업 키(이미 그 상태였던 것도 포함)
 * @param failed 못 한 작업 키와 까닭 코드(예: {@code WORKER_JOB_NOT_FOUND})
 * @param jobs   처리 뒤의 상시 작업 목록 전체({@code GET /worker-jobs} 와 같은 모양)
 */
public record WorkerBulkResultView(List<String> done, List<Failure> failed, List<WorkerJobView> jobs) {

    public record Failure(String key, String code) {
    }
}
