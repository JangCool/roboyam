package com.community.history.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 역사관 기록 — {@code history_entries}(V342). 실록 원칙: 지우지 않는다(정정은 {@code history_corrections} 에 덧붙임), 숨김은 운영자만. 문장({@code title})에는 회원 이름을 넣지 않는다 —
 * 회원은 {@code data.members} 로 두고 읽을 때 비공개·탈퇴를 가린다.
 */
@Entity
@Table(name = "history_entries")
public class HistoryEntryEntity {

    @Id
    private Long id;
    @Enumerated(EnumType.STRING)
    private HistoryKind kind;
    private Instant occurredAt;
    private Long boardId;
    private String boardNameSnapshot;
    private String title;
    private String titleEn;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String data;
    private String milestoneKey;
    private boolean hidden;
    private String hiddenReason;
    private Instant hiddenAt;
    private Long hiddenBy;
    private Long createdBy;
    private Instant createdAt;

    protected HistoryEntryEntity() {
    }

    public static HistoryEntryEntity create(long id, HistoryKind kind, Instant occurredAt, Long boardId, String boardName, String title, String titleEn, String data,
                                            String milestoneKey, Long createdBy, Instant now) {
        HistoryEntryEntity e = new HistoryEntryEntity();
        e.id = id;
        e.kind = kind;
        e.occurredAt = occurredAt;
        e.boardId = boardId;
        e.boardNameSnapshot = cut(boardName, 100);
        e.title = cut(title, 500);
        e.titleEn = cut(titleEn, 500);
        e.data = data == null ? "{}" : data;
        e.milestoneKey = milestoneKey;
        e.createdBy = createdBy;
        e.createdAt = now;
        return e;
    }

    /** 게시판 열림 한 줄에 게시판이 더해졌다 — 문장·덧붙임을 새로 */
    public void regroup(String title, String titleEn, String data) {
        this.title = cut(title, 500);
        this.titleEn = cut(titleEn, 500);
        this.data = data;
    }

    public void changeHidden(boolean hidden, String reason, Long operatorId, Instant now) {
        this.hidden = hidden;
        this.hiddenReason = hidden ? reason : null;
        this.hiddenAt = hidden ? now : null;
        this.hiddenBy = hidden ? operatorId : null;
    }

    static String cut(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }

    public Long getId() {
        return id;
    }

    public HistoryKind getKind() {
        return kind;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Long getBoardId() {
        return boardId;
    }

    public String getBoardNameSnapshot() {
        return boardNameSnapshot;
    }

    public String getTitle() {
        return title;
    }

    public String getTitleEn() {
        return titleEn;
    }

    public String getData() {
        return data;
    }

    public String getMilestoneKey() {
        return milestoneKey;
    }

    public boolean isHidden() {
        return hidden;
    }

    public String getHiddenReason() {
        return hiddenReason;
    }

    public Instant getHiddenAt() {
        return hiddenAt;
    }

    public Long getHiddenBy() {
        return hiddenBy;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
