package com.community.qa.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/**
 * 질문·답변 AI 첫 답의 「해 봤더니」 한 표 — {@code qa_votes}(shared V329, 글 · 회원마다 하나). 쓰기는 질문 줄({@link QaPostEntity})을 잠근 채로 해서 수({@code worked_count}·
 * {@code failed_count})와 같이 바뀐다.
 */
@Entity
@Table(name = "qa_votes")
@IdClass(QaVoteEntity.Key.class)
public class QaVoteEntity {

    /** 됐어요 */
    public static final String WORKED = "WORKED";
    /** 안 됐어요 */
    public static final String FAILED = "FAILED";

    @Id
    private Long postId;
    @Id
    private Long userId;

    private String value;
    private Instant createdAt;
    private Instant updatedAt;

    protected QaVoteEntity() {
    }

    /** 새 표 — 값은 부르는 쪽이 검사한 WORKED · FAILED */
    public static QaVoteEntity create(long postId, long userId, String value, Instant now) {
        QaVoteEntity e = new QaVoteEntity();
        e.postId = postId;
        e.userId = userId;
        e.value = value;
        e.createdAt = now;
        e.updatedAt = now;
        return e;
    }

    /** 표를 바꾼다 */
    public void change(String value, Instant now) {
        this.value = value;
        this.updatedAt = now;
    }

    /** 복합 키(글 · 회원) */
    public static class Key implements Serializable {

        private Long postId;
        private Long userId;

        protected Key() {
        }

        public Key(Long postId, Long userId) {
            this.postId = postId;
            this.userId = userId;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(postId, k.postId) && Objects.equals(userId, k.userId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(postId, userId);
        }
    }

    public Long getPostId() {
        return postId;
    }

    public Long getUserId() {
        return userId;
    }

    public String getValue() {
        return value;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
