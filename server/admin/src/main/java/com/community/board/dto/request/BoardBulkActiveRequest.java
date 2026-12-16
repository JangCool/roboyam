package com.community.board.dto.request;

import java.util.List;

/**
 * {@code POST /api/admin/boards/bulk-active} — 고른 게시판을 한 번에 켜거나 끈다.
 *
 * @param ids    게시판 ID 1~100개(같은 ID 는 한 번만)
 * @param active 켜기 true · 끄기 false(없으면 {@code 400 fields.active})
 */
public record BoardBulkActiveRequest(List<String> ids, Boolean active) {
}
