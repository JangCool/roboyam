package com.community.stock.dto.response;

import java.time.Instant;

/** {@code POST /api/stock/chat} 응답(user-web {@code StockChatSent}) — 보낸 메시지({@code mine} true) + 비회원이면 자동입력 방지 통과 끝 시각(회원은 null) */
public record StockChatSentView(StockChatMessageView message, Instant guestVerifiedUntil) {
}
