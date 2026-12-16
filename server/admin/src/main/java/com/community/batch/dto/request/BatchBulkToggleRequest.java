package com.community.batch.dto.request;

import java.util.List;

/**
 * {@code POST /api/admin/batch-jobs/bulk-toggle} — 고른 배치를 한 번에 켜거나 끈다.
 *
 * @param jobNames 배치 키 1~100개(같은 키는 한 번만)
 * @param enabled  켜기 true · 끄기 false(없으면 {@code 400 fields.enabled})
 */
public record BatchBulkToggleRequest(List<String> jobNames, Boolean enabled) {
}
