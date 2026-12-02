package com.community.site.dto.request;

/**
 * {@code PUT /api/admin/site/logo-library/mobile-text-only} — 「모바일 상단에서 로고 캐릭터 숨기기」(V292 {@code site_settings.logo_mobile_text_only}, menu-logo-side-contract).
 *
 * @param enabled 켜면 모바일 상단 바의 로고만 글자 부분({@code #wordmark})으로 보인다 — 없으면 {@code fields.enabled}
 */
public record SiteLogoMobileTextOnlyRequest(Boolean enabled) {
}
