package com.community.history.dto.request;

/** {@code PUT /api/admin/history/{id}/hidden} — 숨길 때 사유 2~300자(드러낼 때는 무시) */
public record AdminHistoryHiddenRequest(Boolean hidden, String reason) {
}
