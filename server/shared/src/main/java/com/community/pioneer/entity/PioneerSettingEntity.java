package com.community.pioneer.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 개척자 설정 — {@code pioneer_settings}(V342, 행 하나 id = 1). 기능 꺼짐이 기본이다. 처음 켤 때 시작일({@code go_live_at})이 비어 있으면 그 시각으로 채운다.
 */
@Entity
@Table(name = "pioneer_settings")
public class PioneerSettingEntity {

    public static final int ID = 1;

    @Id
    private Integer id;
    private boolean enabled;
    private Instant goLiveAt;
    private int slots;
    private int holdDays;
    private int minBodyChars;
    private int highlightPerMonth;
    private int highlightDays;
    private int maxBoardsPerMember;
    private int pointMultiplier;
    /** 줄 서기 최소 레벨(V352) */
    private int minLevel;
    /** 줄 서기 최소 글 수 — 줄 서는 글 포함(V352) */
    private int minPosts;
    private Instant updatedAt;
    private Long updatedBy;

    protected PioneerSettingEntity() {
    }

    /** 설정 저장 — 처음 켜는데 시작일이 비어 있으면 지금으로 */
    public void change(boolean enabled, Instant goLiveAt, int slots, int holdDays, int minBodyChars, int highlightPerMonth, int highlightDays, int maxBoardsPerMember,
                       int pointMultiplier, int minLevel, int minPosts, Long operatorId, Instant now) {
        this.enabled = enabled;
        this.goLiveAt = goLiveAt != null ? goLiveAt : (enabled && this.goLiveAt == null ? now : this.goLiveAt);
        this.slots = slots;
        this.holdDays = holdDays;
        this.minBodyChars = minBodyChars;
        this.highlightPerMonth = highlightPerMonth;
        this.highlightDays = highlightDays;
        this.maxBoardsPerMember = maxBoardsPerMember;
        this.pointMultiplier = pointMultiplier;
        this.minLevel = minLevel;
        this.minPosts = minPosts;
        this.updatedBy = operatorId;
        this.updatedAt = now;
    }

    public Integer getId() {
        return id;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Instant getGoLiveAt() {
        return goLiveAt;
    }

    public int getSlots() {
        return slots;
    }

    public int getHoldDays() {
        return holdDays;
    }

    public int getMinBodyChars() {
        return minBodyChars;
    }

    public int getHighlightPerMonth() {
        return highlightPerMonth;
    }

    public int getHighlightDays() {
        return highlightDays;
    }

    public int getMaxBoardsPerMember() {
        return maxBoardsPerMember;
    }

    public int getPointMultiplier() {
        return pointMultiplier;
    }

    public int getMinLevel() {
        return minLevel;
    }

    public int getMinPosts() {
        return minPosts;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getUpdatedBy() {
        return updatedBy;
    }
}
