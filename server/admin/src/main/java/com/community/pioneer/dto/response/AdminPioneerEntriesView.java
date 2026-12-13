package com.community.pioneer.dto.response;

import java.util.List;

/** {@code GET /api/admin/pioneers/boards/{boardId}/entries} */
public record AdminPioneerEntriesView(List<AdminPioneerEntryView> items) {
}
