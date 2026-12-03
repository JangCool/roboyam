package com.community.zconfiguration.security;

/**
 * 핫딜 구매하기 클릭 집계 주소 — 보안 설정(로그인 없이 · <b>CSRF 검사 없이</b> 받기)과 컨트롤러가 같은 값을 쓴다. 화면이 구매하기를 제휴 링크로 바로 열면서
 * {@code navigator.sendBeacon} 으로 보내는데 sendBeacon 은 머리글({@code X-XSRF-TOKEN})을 붙일 수 없어서다(공개 광고 클릭 {@link PublicAdPaths} 와 같은 이유, 2026-12-03).
 * 남이 대신 보내도 셈만 늘고(하루 같은 방문자·같은 글 1번) 상태를 바꾸지 않는다.
 */
public final class PublicDealPaths {

    public static final String CLICKS = "/api/deals/*/clicks";

    private PublicDealPaths() {
    }
}
