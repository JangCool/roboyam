package com.community.title.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 회원 대표 칭호 — {@code member_title_prefs}(V240). 칭호 없음 + 숨김 아님 = 기본(가진 작가 칭호 중 가장 높은 것) · 숨김 = 「안 보이기」.
 */
@Entity
@Table(name = "member_title_prefs")
public class MemberTitlePrefEntity {

    public static final String PIONEER_ONLY = "PIONEER_ONLY";
    public static final String BOTH = "BOTH";
    public static final String TITLE_ONLY = "TITLE_ONLY";
    public static final java.util.List<String> PIONEER_DISPLAYS = java.util.List.of(PIONEER_ONLY, BOTH, TITLE_ONLY);

    @Id
    private Long userId;
    private Long representativeTitleId;
    private boolean hidden;
    /** 개척자 표시(V342 — PIONEER_ONLY 기본 · BOTH · TITLE_ONLY, pioneer-history-contract 규칙 12) */
    private String pioneerDisplay = PIONEER_ONLY;
    private Instant updatedAt;

    protected MemberTitlePrefEntity() {
    }

    public static MemberTitlePrefEntity create(long userId, Long titleId, boolean hidden, Instant now) {
        MemberTitlePrefEntity e = new MemberTitlePrefEntity();
        e.userId = userId;
        e.change(titleId, hidden, now);
        return e;
    }

    public void change(Long titleId, boolean hidden, Instant now) {
        this.representativeTitleId = hidden ? null : titleId;
        this.hidden = hidden;
        this.updatedAt = now;
    }

    /** 개척자 표시 바꾸기(대표 칭호는 그대로) */
    public void changePioneerDisplay(String display, Instant now) {
        this.pioneerDisplay = display;
        this.updatedAt = now;
    }

    public String getPioneerDisplay() {
        return pioneerDisplay == null ? PIONEER_ONLY : pioneerDisplay;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getRepresentativeTitleId() {
        return representativeTitleId;
    }

    public boolean isHidden() {
        return hidden;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
