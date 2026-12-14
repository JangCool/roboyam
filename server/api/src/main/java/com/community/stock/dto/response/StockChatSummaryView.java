package com.community.stock.dto.response;

import java.time.Instant;

/**
 * {@code GET /api/stock/chat/summary[?after=ID]}(user-web {@code StockChatSummary}) — 모바일 하단 「채팅」 탭의 참여자 수 · 새 메시지 수. 서버 메모리 값(5초까지 늦을 수 있다).
 *
 * @param online        지금 채팅 참여자 수 — SSE {@code online} 이벤트와 같은 값(채팅 창을 보고 있는 사람 수, 최근 60초)
 * @param lastMessageId 가리지 않은 마지막 메시지 ID(메시지가 없으면 null)
 * @param lastMessageAt 그 마지막 메시지가 올라온 시각(ID 의 시각, 메시지가 없으면 null) — 홈 「지금 채팅 중」 가젯(irobit-talk-contract)
 * @param newCount      {@code after} 뒤에 올라온 가리지 않은 메시지 수(0~100, 100 = 100개 이상) — {@code after} 를 안 줬거나 꼴이 틀리면 null
 */
public record StockChatSummaryView(int online, String lastMessageId, Integer newCount, Instant lastMessageAt) {
}
