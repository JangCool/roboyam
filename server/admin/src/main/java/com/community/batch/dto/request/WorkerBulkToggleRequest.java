package com.community.batch.dto.request;

import java.util.List;

/**
 * {@code POST /api/admin/worker-jobs/bulk-toggle} — 고른 상시 작업을 한 번에 켜거나 끈다.
 *
 * @param keys    작업 키 1~100개(같은 키는 한 번만)
 * @param enabled 켜기 true · 끄기 false(없으면 {@code 400 fields.enabled})
 * @param reason  끄는 까닭 — 고른 것 중 업무·배치 기반 작업이 하나라도 있으면 필수({@code 400 fields.reason}), 200자까지. 켤 때는 받지 않는다
 */
public record WorkerBulkToggleRequest(List<String> keys, Boolean enabled, String reason) {
}
