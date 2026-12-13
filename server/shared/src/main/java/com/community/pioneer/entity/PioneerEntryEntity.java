package com.community.pioneer.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 개척자 줄 — {@code pioneer_entries}(V342). 줄 순서 = (queued_at, id). 순위({@code rank})는 살아 있는 줄(PENDING·CONFIRMED·DEAD)만 갖고, 순위 다시 세기는 그 게시판의 어드바이저리 잠금 아래에서
 * ({@code PioneerQueueService}) 한다. 상태 전이: PENDING → CONFIRMED · VOID · STEPPED_DOWN · DISQUALIFIED / CONFIRMED → STEPPED_DOWN · DISQUALIFIED · DEAD. 끝난 줄은 되돌리지 않는다.
 */
@Entity
@Table(name = "pioneer_entries")
public class PioneerEntryEntity {

    @Id
    private Long id;
    private Long boardId;
    private Long userId;
    private Long postId;
    private Instant queuedAt;
    @Enumerated(EnumType.STRING)
    private PioneerStatus status;
    @Column(name = "rank")
    private Integer rank;
    private Instant confirmedAt;
    private Instant endedAt;
    private String endReason;
    private Long endedBy;
    private String nicknameSnapshot;
    private String boardNameSnapshot;
    private Instant createdAt;

    protected PioneerEntryEntity() {
    }

    /** 새 줄 — 확정 대기. 순위는 넣은 뒤 다시 세기가 정한다(임시로 큰 값) */
    public static PioneerEntryEntity queue(long id, long boardId, long userId, long postId, Instant queuedAt, String boardName, Instant now) {
        PioneerEntryEntity e = new PioneerEntryEntity();
        e.id = id;
        e.boardId = boardId;
        e.userId = userId;
        e.postId = postId;
        e.queuedAt = queuedAt;
        e.status = PioneerStatus.PENDING;
        e.rank = Integer.MAX_VALUE;
        e.boardNameSnapshot = cut(boardName, 100);
        e.createdAt = now;
        return e;
    }

    public void changeRank(Integer rank) {
        this.rank = rank;
    }

    public void confirm(Instant now) {
        this.status = PioneerStatus.CONFIRMED;
        this.confirmedAt = now;
    }

    /** 끝냄 — VOID · STEPPED_DOWN · DISQUALIFIED(순위를 비운다) */
    public void end(PioneerStatus to, String reason, Long operatorId, Instant now) {
        this.status = to;
        this.rank = null;
        this.endedAt = now;
        this.endReason = cut(reason, 500);
        this.endedBy = operatorId;
    }

    /** 사망 — 자리(순위)를 그대로 두고 닉네임을 박제 */
    public void die(String nickname, Instant now) {
        this.status = PioneerStatus.DEAD;
        this.endedAt = now;
        this.endReason = "WITHDRAWN";
        if (nickname != null && !nickname.isBlank()) {
            this.nicknameSnapshot = cut(nickname, 40);
        }
    }

    public void renameBoard(String name) {
        this.boardNameSnapshot = cut(name, 100);
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }

    public Long getId() {
        return id;
    }

    public Long getBoardId() {
        return boardId;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getPostId() {
        return postId;
    }

    public Instant getQueuedAt() {
        return queuedAt;
    }

    public PioneerStatus getStatus() {
        return status;
    }

    public Integer getRank() {
        return rank;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public String getEndReason() {
        return endReason;
    }

    public Long getEndedBy() {
        return endedBy;
    }

    public String getNicknameSnapshot() {
        return nicknameSnapshot;
    }

    public String getBoardNameSnapshot() {
        return boardNameSnapshot;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
