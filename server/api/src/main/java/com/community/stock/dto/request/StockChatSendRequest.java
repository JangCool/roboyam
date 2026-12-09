package com.community.stock.dto.request;

/**
 * {@code POST /api/stock/chat} 본문(user-web {@code StockChatSendRequest}) — 검사는 서비스가 차례대로 한다(화면 오류 코드가 계약).
 *
 * @param html         정리한 HTML(허용: {@code strong} · {@code span style="color:팔레트값"}) — 서버가 같은 허용 목록으로 다시 정화한다
 * @param stockKey     종목 태그(켜진 시세 항목 키) — 없으면 null
 * @param imageId      올린 이미지 ID(회원만) — 없으면 null
 * @param guestId      비회원 브라우저 ID(영숫자 12자, 앞 4자가 「손님-xxxx」) — 회원이면 무시
 * @param captchaToken 비회원 자동입력 방지 토큰 — 통과 기록(세션, 1시간)이 없을 때만
 * @param quote        인용 참조({@code post:글ID} · {@code dart:접수번호}) — 없으면 null. 인용이 있으면 글이 비어도 보낼 수 있다
 */
public record StockChatSendRequest(String html, String stockKey, String imageId, String guestId, String captchaToken, String quote) {

    /** 인용 없는 요청(예전 모양 — 시험 · 다른 부르는 곳) */
    public StockChatSendRequest(String html, String stockKey, String imageId, String guestId, String captchaToken) {
        this(html, stockKey, imageId, guestId, captchaToken, null);
    }

    @Override
    public String toString() {
        return "StockChatSendRequest[stockKey=" + stockKey + ", imageId=" + imageId + ", quote=" + quote + ", captchaToken=" + (captchaToken == null ? "null" : "(감춤)") + "]";
    }
}
