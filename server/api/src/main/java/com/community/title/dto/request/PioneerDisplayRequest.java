package com.community.title.dto.request;

/** 개척자 표시 바꾸기({@code PUT /api/me/titles/pioneer-display}) — PIONEER_ONLY · BOTH · TITLE_ONLY */
public record PioneerDisplayRequest(String display) {
}
