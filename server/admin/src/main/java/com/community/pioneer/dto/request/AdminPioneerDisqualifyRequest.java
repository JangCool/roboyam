package com.community.pioneer.dto.request;

/** {@code POST /api/admin/pioneers/entries/{entryId}/disqualify} — 사유 2~300자 */
public record AdminPioneerDisqualifyRequest(String reason) {
}
