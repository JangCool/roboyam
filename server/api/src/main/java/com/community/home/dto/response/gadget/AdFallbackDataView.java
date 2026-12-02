package com.community.home.dto.response.gadget;

/**
 * {@code AD} 가젯의 data — 광고가 없을 때 화면이 할 일(ad-gadget-fallback-contract). 광고 자체는 화면이 {@code GET /api/ads} 로 채우고, 광고가 걸리면 광고가 먼저다.
 *
 * @param whenEmpty {@code HIDE} 숨김 · {@code KEEP} 자리 비워 두기 · {@code FALLBACK} 대신 보일 내용. 설정이 FALLBACK 이어도 그려 줄 것이 없으면(글이 없음 · 설정이 틀림) {@code HIDE}
 * @param fallback  {@code whenEmpty} 가 FALLBACK 일 때만 — 그 밖에는 null
 */
public record AdFallbackDataView(String whenEmpty, AdFallbackView fallback) {
}
