package com.community.highlight.dto.response;

import java.util.List;

/**
 * {@code POST /api/admin/highlights/bulk} — 하이라이트마다 따로 처리한 결과(요청 차례, 같은 ID 는 한 번만).
 *
 * @param done   처리한 ID(이미 그 상태였던 것도 포함)
 * @param failed 못 한 ID 와 까닭 코드(예: {@code HIGHLIGHT_NOT_FOUND} — 그사이 지워졌다)
 */
public record HighlightBulkResultView(List<String> done, List<Failure> failed) {

    public record Failure(String id, String code) {
    }
}
