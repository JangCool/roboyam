package com.community.stock.dto.response;

import java.time.Instant;

/**
 * 채팅 한 줄(user-web {@code StockChatMessage}).
 *
 * @param nickname  회원 닉네임 — 비회원이면 빈 글자(화면이 {@code guestCode} 로 「손님-xxxx」)
 * @param level     회원 레벨 — 비회원이면 null
 * @param grade     회원 등급 키(`SEEDLING` · `GRADE_n` … — 화면이 사이트 등급 목록에서 도트 · 이름을 찾는다, 사용자 2026-12-12 「레벨보다 등급」) — 비회원이면 null
 * @param avatarUrl 회원 프로필 아바타 그림 주소 — 글 · 댓글 작성자({@code PostAuthorView.avatarUrl})와 같은 규칙({@code AvatarLooks}: 카탈로그 · 내가 올린 아바타 · 움직이는 아바타,
 *                  고르지 않았거나 풀 수 없으면 {@code basic-default}). 읽을 때의 지금 값(메시지에 저장하지 않는다). 비회원 · 가린 메시지는 null
 * @param avatarStillUrl 움직이는 아바타(카탈로그 움직이는 것 · 움직이는 GIF 를 올린 것)의 정지 그림 — {@code PostAuthorView.avatarStillUrl} 과 같다. 정지 아바타 · 비회원 · 가린 메시지는 null
 * @param guestCode 비회원 4자 — 회원이면 null
 * @param guestIp   비회원 IP 앞자리(V325 — 게시판 비회원 글과 같은 123.45.*.*) — 회원 · 예전 메시지는 null
 * @param stock     종목 태그 — 없으면 null
 * @param html      서버가 정화한 내용 HTML(허용: {@code strong} · {@code span style="color:팔레트값"}, 로보티콘은 토큰 글자) — 가렸으면 빈 글자
 * @param text      태그를 뗀 내용 — 가렸으면 빈 글자
 * @param image     붙은 이미지 — 없거나 가렸으면 null
 * @param mine      받는 사람이 보낸 것(회원 ID · 비회원 브라우저 ID 기준)
 * @param hidden    운영자가 가렸다
 * @param quote     인용(글 · 공시 — 「채팅에 인용」) — 없거나 가렸으면 null
 * @param hiddenBy  가린 쪽(stock-page-contract 「채팅 메시지 삭제」) — {@code AUTHOR} 쓴 사람이 지움(「삭제된 메시지」) · {@code STAFF} 운영자가 가림 · 운영진이 지움(「운영자가 가린 메시지」). 가리지 않았으면 null
 * @param sticker   스티커(stock-chat-sticker-contract) — 스티커 메시지만, 그 밖 · 가렸으면 null. 스티커 메시지의 {@code html} · {@code text} 는 「🎁 상품명 x3 한 마디」(스티커를 모르는 화면용)
 */
public record StockChatMessageView(String id, String nickname, Integer level, String grade, String avatarUrl, String avatarStillUrl, String guestCode, String guestIp, StockChatStockView stock, String html, String text, Image image,
                                   Instant createdAt, boolean mine, boolean hidden, Quote quote, String hiddenBy, Sticker sticker) {

    /** 스티커 없는 줄(예전 모양 — 시험 · 다른 부르는 곳) */
    public StockChatMessageView(String id, String nickname, Integer level, String grade, String avatarUrl, String avatarStillUrl, String guestCode, String guestIp, StockChatStockView stock,
                                String html, String text, Image image, Instant createdAt, boolean mine, boolean hidden, Quote quote, String hiddenBy) {
        this(id, nickname, level, grade, avatarUrl, avatarStillUrl, guestCode, guestIp, stock, html, text, image, createdAt, mine, hidden, quote, hiddenBy, null);
    }

    /**
     * 스티커 — 보낸 때의 상품 스냅숏.
     *
     * @param id          상품 ID(문자열 — 상품이 지워졌으면 null)
     * @param name        상품명(가격을 덧붙이지 않는다)
     * @param imageUrl    그림 주소
     * @param qty         수량(1 · 3 · 5 · 10)
     * @param points      가격 × 수량(지금은 0)
     * @param message     함께 보낸 한 마디(없으면 null)
     * @param pinnedUntil 위 띠에 머무는 끝 시각
     */
    public record Sticker(String id, String name, String imageUrl, int qty, int points, String message, Instant pinnedUntil) {
    }

    /** 붙은 이미지 — 서버가 올린 그림 주소와 크기 */
    public record Image(String url, int width, int height) {
    }

    /**
     * 인용 카드 — 보낼 때 서버가 확인해 적어 둔 값.
     *
     * @param kind   {@code POST} 글 · {@code DISCLOSURE} 공시
     * @param ref    글 ID · 접수번호
     * @param source 출처(게시판 이름 · 회사 이름)
     * @param url    글 주소({@code /posts/{id}}) · DART 원문 주소
     */
    public record Quote(String kind, String ref, String title, String source, String url, String tone, Chart chart) {
    }

    /**
     * 인용 카드 작은 차트(V319 — 보낼 때의 값).
     *
     * @param type   {@code LINE} 선(코스피200 주간 · 야간 추정 · 시세) · {@code GAUGE} 반원 계기판(공포 · 탐욕)
     * @param points 선의 값(오래된 차례, 최대 60개) — GAUGE 는 null
     * @param base   선의 기준선(전일 · 주간 종가) — 없으면 null
     * @param value  계기판 값 0~100 — LINE 은 null
     */
    public record Chart(String type, java.util.List<Double> points, Double base, Integer value) {
    }

    public StockChatMessageView withMine(boolean value) {
        return value == mine ? this : new StockChatMessageView(id, nickname, level, grade, avatarUrl, avatarStillUrl, guestCode, guestIp, stock, html, text, image, createdAt, value, hidden, quote, hiddenBy, sticker);
    }
}
