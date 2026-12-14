package com.community.irobittalk.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * IROBIT 한 줄 토크 질문 후보 — shared V348 의 {@code irobit_talk_candidates}(docs/features/irobit-talk-contract.md 「질문 후보」).
 * 출처 AI 초안({@link #AI}) · 회원 제안({@link #MEMBER}), 상태 검토 대기({@link #PENDING}) · 숨김({@link #HIDDEN}) · 올림({@link #PUBLISHED}).
 *
 * @see com.community.irobittalk.service.IrobitTalk
 */
@Entity
@Table(name = "irobit_talk_candidates")
public class IrobitTalkCandidateEntity {

    public static final String AI = "AI";
    public static final String MEMBER = "MEMBER";
    public static final String PENDING = "PENDING";
    public static final String HIDDEN = "HIDDEN";
    public static final String PUBLISHED = "PUBLISHED";

    @Id
    private Long id;

    private String source;
    /** 주제(COMMUNITY · AI_ROBOT · STOCK) — 회원 제안은 모를 수 있다(null) */
    private String topic;
    private String body;
    /** 올릴 게시판 — 모르면 null */
    private Long boardId;
    /** 근거 글 {@code [{postId, title, views}]}(AI 초안) — 없으면 빈 배열 */
    @JdbcTypeCode(SqlTypes.JSON)
    private String evidence;
    /** 제안한 회원(회원 제안) */
    private Long memberId;
    private String status;
    /** 올린 글(PUBLISHED) */
    private Long postId;
    private Instant createdAt;
    private Instant updatedAt;

    protected IrobitTalkCandidateEntity() {
    }

    /** AI 초안 */
    public static IrobitTalkCandidateEntity ai(long id, String topic, String body, Long boardId, String evidenceJson, Instant now) {
        IrobitTalkCandidateEntity c = base(id, AI, topic, body, boardId, now);
        c.evidence = evidenceJson == null ? "[]" : evidenceJson;
        return c;
    }

    /** 회원 제안 */
    public static IrobitTalkCandidateEntity member(long id, long memberId, String topic, String body, Long boardId, Instant now) {
        IrobitTalkCandidateEntity c = base(id, MEMBER, topic, body, boardId, now);
        c.memberId = memberId;
        c.evidence = "[]";
        return c;
    }

    private static IrobitTalkCandidateEntity base(long id, String source, String topic, String body, Long boardId, Instant now) {
        IrobitTalkCandidateEntity c = new IrobitTalkCandidateEntity();
        c.id = id;
        c.source = source;
        c.topic = topic;
        c.body = body;
        c.boardId = boardId;
        c.status = PENDING;
        c.createdAt = now;
        c.updatedAt = now;
        return c;
    }

    /** 숨긴다(검토 대기만 — 부르는 쪽이 확인) */
    public void hide(Instant now) {
        this.status = HIDDEN;
        this.updatedAt = now;
    }

    /** 다시 검토 대기로(숨김만 — 부르는 쪽이 확인) */
    public void unhide(Instant now) {
        this.status = PENDING;
        this.updatedAt = now;
    }

    /** 올렸다 — 올린 글자·게시판·글을 남긴다 */
    public void publish(String body, String topic, long boardId, long postId, Instant now) {
        this.body = body;
        this.topic = topic;
        this.boardId = boardId;
        this.postId = postId;
        this.status = PUBLISHED;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getSource() {
        return source;
    }

    public String getTopic() {
        return topic;
    }

    public String getBody() {
        return body;
    }

    public Long getBoardId() {
        return boardId;
    }

    public String getEvidence() {
        return evidence;
    }

    public Long getMemberId() {
        return memberId;
    }

    public String getStatus() {
        return status;
    }

    public Long getPostId() {
        return postId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
