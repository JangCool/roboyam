package com.community.pioneer.dto;

import com.community.pioneer.entity.PioneerSettingEntity;
import java.time.Instant;

/**
 * 개척자 설정 값(pioneer-history-contract 규칙 16) — {@code pioneer_settings} 한 줄.
 *
 * @param goLiveAt 이 시각 뒤에 쓴 글만 줄을 선다(처음 켤 때 비어 있으면 그 시각)
 */
public record PioneerSettings(boolean enabled, Instant goLiveAt, int slots, int holdDays, int minBodyChars, int highlightPerMonth, int highlightDays,
                              int maxBoardsPerMember, int pointMultiplier, Instant updatedAt) {

    /** 행이 없을 때(마이그레이션 전 시험 DB 등) — 꺼짐 + 기본값 */
    public static final PioneerSettings DEFAULTS = new PioneerSettings(false, null, 3, 7, 100, 2, 3, 3, 3, null);

    public static PioneerSettings of(PioneerSettingEntity e) {
        return new PioneerSettings(e.isEnabled(), e.getGoLiveAt(), e.getSlots(), e.getHoldDays(), e.getMinBodyChars(), e.getHighlightPerMonth(), e.getHighlightDays(),
                e.getMaxBoardsPerMember(), e.getPointMultiplier(), e.getUpdatedAt());
    }

    /** 지금 줄을 세우는가 — 켜져 있고 시작일이 지났다 */
    public boolean live(Instant now) {
        return enabled && goLiveAt != null && !now.isBefore(goLiveAt);
    }
}
