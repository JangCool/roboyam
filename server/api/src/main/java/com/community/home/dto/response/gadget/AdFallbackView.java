package com.community.home.dto.response.gadget;

/**
 * 광고 가젯의 대신 보일 내용 하나(ad-gadget-fallback-contract) — 종류별로 쓰는 칸만 차 있고 나머지는 null.
 *
 * @param kind     {@code ABOUT} 사이트 소개 배너(화면이 사이트 설정으로 그린다 — 다른 칸 없음) · {@code QUIET} 차분한 자리 채움 배너(화면이 그린다 — 다른 칸 없음) · {@code IMAGE} · {@code TEXT} · {@code POST}
 * @param imageUrl IMAGE 의 그림 공개 주소
 * @param href     IMAGE·TEXT 의 누르면 갈 곳(사이트 안 주소 {@code /…} 또는 {@code https://} — null 이면 누를 수 없음) · POST 는 글 주소({@code post.href} 와 같다)
 * @param text     TEXT 의 안내 문구(1~40자)
 * @param post     POST 의 고른 글
 */
public record AdFallbackView(String kind, String imageUrl, String href, String text, AdFallbackPostView post) {
}
