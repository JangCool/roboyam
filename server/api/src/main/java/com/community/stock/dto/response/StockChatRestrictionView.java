package com.community.stock.dto.response;

import java.time.Instant;

/**
 * 채팅 쓰기 제한 한 건(user-web {@code StockChatRestriction}) — 첫 조회 {@code me.restriction} · SSE {@code restriction} 이벤트 · 보내기 403 {@code CHAT_RESTRICTED} 의
 * {@code chatRestriction} 이 같은 모양이다.
 *
 * @param kind  {@code KICK}(기간 쓰기 금지) · {@code BAN}(영구 차단)
 * @param until 풀리는 시각 — 영구 차단이면 null
 */
public record StockChatRestrictionView(String kind, Instant until) {
}
