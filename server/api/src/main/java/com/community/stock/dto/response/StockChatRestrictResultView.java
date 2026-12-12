package com.community.stock.dto.response;

import java.time.Instant;

/**
 * {@code POST /api/stock/chat/{messageId}/restrict} 결과.
 *
 * @param id      제한 ID(관리자 해제에 쓰는 값)
 * @param kind    지금 걸린 종류 — {@code KICK} · {@code BAN}(이미 더 긴 제한이 있었으면 그 값)
 * @param until   풀리는 시각 — 영구 차단이면 null
 * @param changed 이번 요청으로 바뀌었나(새로 막음 · 더 길게 고침 = true, 이미 같거나 더 길게 막혀 있었으면 false)
 */
public record StockChatRestrictResultView(String id, String kind, Instant until, boolean changed) {
}
