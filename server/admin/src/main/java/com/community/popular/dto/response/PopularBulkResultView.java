package com.community.popular.dto.response;

import java.util.List;

/**
 * {@code POST /api/admin/popular-posts/exclusions/bulk} — 글마다 따로 처리한 결과(요청 차례, 같은 ID 는 한 번만).
 *
 * @param done   처리한 글 ID(이미 그 상태였던 것도 포함)
 * @param failed 못 한 글 ID 와 까닭 코드(예: {@code POST_NOT_FOUND} — 그사이 지워진 글)
 */
public record PopularBulkResultView(List<String> done, List<Failure> failed) {

    public record Failure(String id, String code) {
    }
}
