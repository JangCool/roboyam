package com.community.pioneer.dto.response;

import java.time.Instant;

/** {@code POST /api/posts/{id}/pioneer-highlight} — 강조를 켰다 */
public record PioneerHighlightStartedView(Instant endsAt) {
}
