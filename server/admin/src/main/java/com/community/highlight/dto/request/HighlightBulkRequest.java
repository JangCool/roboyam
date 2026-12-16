package com.community.highlight.dto.request;

import java.util.List;

/**
 * {@code POST /api/admin/highlights/bulk} — 고른 하이라이트를 한 번에 처리한다.
 *
 * @param action {@code HIDE}(노출 끄기 = 내리기) · {@code SHOW}(노출 켜기) · {@code DELETE}(지우기, 글은 그대로)
 * @param ids    하이라이트 ID 1~100개(같은 ID 는 한 번만, 곳이 섞여도 된다)
 */
public record HighlightBulkRequest(String action, List<String> ids) {
}
