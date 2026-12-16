package com.community.batch.dto.request;

/**
 * {@code PUT /api/admin/worker-jobs/{key}} — 상시 작업 하나를 켜거나 끈다.
 *
 * @param enabled 켜기 true · 끄기 false(없으면 {@code 400 fields.enabled})
 * @param reason  끄는 까닭 — 업무·배치 기반 작업을 끌 때 필수({@code 400 fields.reason}), 200자까지. 콘텐츠 작업은 골라 적는다. 켤 때는 받지 않는다(지운다)
 */
public record WorkerToggleRequest(Boolean enabled, String reason) {
}
