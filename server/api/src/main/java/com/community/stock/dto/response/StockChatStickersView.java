package com.community.stock.dto.response;

import java.time.Instant;
import java.util.List;

/**
 * {@code GET /api/stock/chat/stickers} — 켠 상품(순서대로) + 설정.
 *
 * @param stickers        켠 상품
 * @param sendIntervalSec 회원마다 보내기 간격(초)
 * @param pinSec          위 띠에 머무는 시간(초)
 * @param nextSendAt      로그인 회원이 다음에 보낼 수 있는 시각(지금 보낼 수 있거나 손님이면 null)
 */
public record StockChatStickersView(List<Item> stickers, int sendIntervalSec, int pinSec, Instant nextSendAt) {

    /**
     * 상품 한 개.
     *
     * @param id          상품 ID(문자열)
     * @param name        상품명(가격을 덧붙이지 않는다 — 「5,000P」 같은 이름도 있다)
     * @param imageUrl    그림 주소
     * @param pricePoints 가격(포인트, 지금은 모두 0 — 화면은 「무료」)
     */
    public record Item(String id, String name, String imageUrl, int pricePoints) {
    }
}
