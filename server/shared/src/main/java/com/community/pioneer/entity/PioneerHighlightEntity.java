package com.community.pioneer.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 개척자 강조 — {@code pioneer_highlights}(V342). 확정 자리 주인이 자기가 개척자인 게시판의 자기 글 하나를 목록에서 색으로 강조한다. 끝 까닭: OFF · EXPIRED · HIDDEN · ENDED.
 */
@Entity
@Table(name = "pioneer_highlights")
public class PioneerHighlightEntity {

    public static final String OFF = "OFF";
    public static final String EXPIRED = "EXPIRED";
    public static final String HIDDEN = "HIDDEN";
    public static final String ENDED = "ENDED";

    @Id
    private Long id;
    private Long entryId;
    private Long userId;
    private Long boardId;
    private Long postId;
    private Instant startedAt;
    private Instant endsAt;
    private Instant endedAt;
    private String endReason;

    protected PioneerHighlightEntity() {
    }

    public static PioneerHighlightEntity start(long id, long entryId, long userId, long boardId, long postId, Instant now, Instant endsAt) {
        PioneerHighlightEntity e = new PioneerHighlightEntity();
        e.id = id;
        e.entryId = entryId;
        e.userId = userId;
        e.boardId = boardId;
        e.postId = postId;
        e.startedAt = now;
        e.endsAt = endsAt;
        return e;
    }

    public void end(String reason, Instant at) {
        this.endReason = reason;
        this.endedAt = at;
    }

    public boolean activeAt(Instant now) {
        return endedAt == null && endsAt.isAfter(now);
    }

    public Long getId() {
        return id;
    }

    public Long getEntryId() {
        return entryId;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getBoardId() {
        return boardId;
    }

    public Long getPostId() {
        return postId;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public String getEndReason() {
        return endReason;
    }
}
