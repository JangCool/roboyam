package com.community.irobittalk.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * IROBIT 한 줄 토크 질문 글의 아바타 줄 — shared V358 의 {@code irobit_talk_question_avatars}(docs/features/irobit-talk-contract.md).
 * 값은 묶음(단계) 목록 {@code [["<아바타 ID>", ...], ...]} JSON — 읽고 쓰기는 {@link com.community.irobittalk.service.IrobitTalk#avatarGroupsOf} ·
 * {@link com.community.irobittalk.service.IrobitTalk#avatarGroupsJson}. 행이 없으면 아바타 줄 없음.
 */
@Entity
@Table(name = "irobit_talk_question_avatars")
public class IrobitTalkQuestionAvatarsEntity {

    @Id
    private Long postId;

    @JdbcTypeCode(SqlTypes.JSON)
    private String avatarGroups;
    private Instant updatedAt;
    /** 마지막으로 저장한 운영자 */
    private Long updatedBy;

    protected IrobitTalkQuestionAvatarsEntity() {
    }

    public static IrobitTalkQuestionAvatarsEntity create(long postId, String avatarGroupsJson, Long operatorId, Instant now) {
        IrobitTalkQuestionAvatarsEntity e = new IrobitTalkQuestionAvatarsEntity();
        e.postId = postId;
        e.avatarGroups = avatarGroupsJson;
        e.updatedBy = operatorId;
        e.updatedAt = now;
        return e;
    }

    /** 아바타 줄을 바꾼다 */
    public void change(String avatarGroupsJson, Long operatorId, Instant now) {
        this.avatarGroups = avatarGroupsJson;
        this.updatedBy = operatorId;
        this.updatedAt = now;
    }

    public Long getPostId() {
        return postId;
    }

    public String getAvatarGroups() {
        return avatarGroups;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getUpdatedBy() {
        return updatedBy;
    }
}
