package com.community.group.dto.response;

/** {@code POST /api/admin/groups/images} → 201 — 회원 쪽 {@code POST /api/groups/images} 와 같은 모양 */
public record GroupAdminImageView(String fileId, String url, int width, int height) {
}
