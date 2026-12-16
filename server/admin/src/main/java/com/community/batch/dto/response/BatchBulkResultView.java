package com.community.batch.dto.response;

import java.util.List;

/**
 * {@code POST /api/admin/batch-jobs/bulk-toggle} — 배치마다 따로 처리한 결과(요청 차례, 같은 키는 한 번만)와 처리 뒤의 목록 전체.
 *
 * @param done   처리한 배치 키(이미 그 상태였던 것도 포함)
 * @param failed 못 한 배치 키와 까닭 코드(예: {@code BATCH_NOT_FOUND} · {@code BATCH_UNAVAILABLE})
 * @param jobs   처리 뒤의 배치 목록 전체({@code GET /batch-jobs} 와 같은 모양)
 */
public record BatchBulkResultView(List<String> done, List<Failure> failed, List<BatchJobView> jobs) {

    public record Failure(String jobName, String code) {
    }
}
