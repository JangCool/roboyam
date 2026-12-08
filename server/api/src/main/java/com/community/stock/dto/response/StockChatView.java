package com.community.stock.dto.response;

import java.time.Instant;
import java.util.List;

/**
 * {@code GET /api/stock/chat} 첫 조회(user-web {@code StockChat}) — 메시지는 오래된 차례.
 *
 * @param online  지금 접속 수(api 서버들의 SSE 연결 수 합 — 최근 60초)
 * @param stocks  최근 24시간에 태그된 종목(없으면 빈 목록)
 * @param hasMore 더 이전 메시지가 있다({@code before} 로 이어 받기)
 */
public record StockChatView(int online, List<StockChatStockView> stocks, List<StockChatMessageView> items, boolean hasMore, Settings settings) {

    /**
     * 채팅 설정(관리자 설정 + 보는 사람 기준 값).
     *
     * @param guestVerifiedUntil 이 브라우저(비회원)의 자동입력 방지 통과 끝 시각(세션) — 없거나 지났으면 null
     * @param imageUsedAt        내가 한도 시간 안에 올린 이미지 시각(오래된 차례) — 회원만, 비회원은 빈 목록
     */
    public record Settings(boolean guestWriteEnabled, Instant guestVerifiedUntil, ImageLimit imageLimit, List<Instant> imageUsedAt) {
    }

    /** 이미지 한도 — 회원당 {@code windowMinutes} 분에 {@code count} 번 */
    public record ImageLimit(boolean enabled, int windowMinutes, int count) {
    }
}
