package com.community.qa.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 질문·답변 질문 하나 — {@code qa_posts}(shared V329, 글 1:1 — ai-robot-lab-contract 「질문·답변」). 줄은 관리자 서버 실행기({@code QaRunner})가 새 질문을 판정할 때나
 * 글쓴이가 처음 채택할 때({@code QaRowStore#ensure} — 한 문장 upsert) 생긴다. AI 첫 답 차례 · 「해 봤더니」 수 · 채택을 든다. AI 답 자체는 그 글의 댓글(작성자 = 도우미 AI 회원)이다.
 *
 * <p>채택 규칙(사용자 2026-12-12): 처음 채택한 시각부터 {@code 24시간} 안에 <b>한 번만</b> 취소하거나 다른 답으로 바꿀 수 있다. 취소한 뒤 다시 고르는 것은 그 한 번에 든다(다시 고른 뒤 고정).
 * 시각·한 번 판정은 부르는 쪽({@code QaRules})이 하고 이 엔티티는 상태만 바꾼다.
 */
@Entity
@Table(name = "qa_posts")
public class QaPostEntity {

    /** 달지 않는 까닭 — 위험 낱말(상담소와 같은 낱말 목록) */
    public static final String SKIP_RISK = "RISK";
    /** 회원 하루 상한 */
    public static final String SKIP_MEMBER_LIMIT = "MEMBER_LIMIT";
    /** 사이트 하루 상한 */
    public static final String SKIP_SITE_LIMIT = "SITE_LIMIT";
    /** 몇 번 만들어 봤지만 끝내 못 만들었다(시한 지남 포함) */
    public static final String SKIP_FAILED = "FAILED";
    /** 검수 대기함에서 운영자가 버렸다 */
    public static final String SKIP_REJECTED = "REJECTED";
    /** 글이 지워졌거나 숨겨졌거나 비밀글로 바뀌었다 */
    public static final String SKIP_UNAVAILABLE = "UNAVAILABLE";
    /** 답할 도우미가 없어졌다 */
    public static final String SKIP_OFF = "OFF";

    @Id
    private Long postId;

    private Long boardId;
    private Long authorId;

    @Enumerated(EnumType.STRING)
    private QaAiState aiState;

    private String skipReason;
    private Long helperId;
    private Long helperUserId;
    private Instant queuedAt;
    private int workedCount;
    private int failedCount;
    private Long pickedCommentId;
    private Instant pickedAt;
    private Instant firstPickedAt;
    private boolean pickChanged;
    private Instant postCreatedAt;
    private Instant createdAt;
    private Instant updatedAt;

    protected QaPostEntity() {
    }

    // ── AI 첫 답 차례(실행기) ────────────────────────────────────────────────

    /** 판정 — 답 차례에 든다(하루 상한의 셈에 들어간다) */
    public void queue(long helperId, long helperUserId, Instant now) {
        this.aiState = QaAiState.WAITING;
        this.skipReason = null;
        this.helperId = helperId;
        this.helperUserId = helperUserId;
        this.queuedAt = now;
        this.updatedAt = now;
    }

    /** 달지 않는다 — 까닭은 {@code SKIP_*}. 판정 때 정한 도우미는 남긴다(이미 단 답이 있으면 그 답은 그대로 보인다) */
    public void skip(String reason, Instant now) {
        this.aiState = QaAiState.SKIPPED;
        this.skipReason = reason;
        this.updatedAt = now;
    }

    /** 답을 검수 대기함에 넣었다 */
    public void review(Instant now) {
        this.aiState = QaAiState.REVIEW;
        this.skipReason = null;
        this.updatedAt = now;
    }

    /** 답을 달았다 */
    public void answered(Instant now) {
        this.aiState = QaAiState.ANSWERED;
        this.skipReason = null;
        this.updatedAt = now;
    }

    // ── 「해 봤더니」 수(질문 줄 잠금 아래) ─────────────────────────────────────

    /** 한 표 바꾸기 — {@code from}·{@code to} 는 WORKED · FAILED · null(표 없음) */
    public void moveVote(String from, String to, Instant now) {
        if (QaVoteEntity.WORKED.equals(from)) {
            workedCount = Math.max(0, workedCount - 1);
        } else if (QaVoteEntity.FAILED.equals(from)) {
            failedCount = Math.max(0, failedCount - 1);
        }
        if (QaVoteEntity.WORKED.equals(to)) {
            workedCount++;
        } else if (QaVoteEntity.FAILED.equals(to)) {
            failedCount++;
        }
        this.updatedAt = now;
    }

    // ── 채택(질문 줄 잠금 아래 — 규칙 판정은 부르는 쪽) ─────────────────────────────

    /** 채택한다 — 처음이면 처음 시각을 적고, 이미 고른 적이 있으면(바꾸기 · 취소 뒤 다시 고르기) 그 한 번을 쓴 것으로 적는다 */
    public void pick(long commentId, Instant now) {
        if (firstPickedAt == null) {
            this.firstPickedAt = now;
        } else {
            this.pickChanged = true;
        }
        this.pickedCommentId = commentId;
        this.pickedAt = now;
        this.updatedAt = now;
    }

    /** 채택을 취소한다 — 그 한 번을 쓴 것으로 적는다(다시 미해결) */
    public void unpick(Instant now) {
        this.pickedCommentId = null;
        this.pickedAt = null;
        this.pickChanged = true;
        this.updatedAt = now;
    }

    public Long getPostId() {
        return postId;
    }

    public Long getBoardId() {
        return boardId;
    }

    public Long getAuthorId() {
        return authorId;
    }

    /** AI 첫 답 차례 — null 이면 아직 판정 전 */
    public QaAiState getAiState() {
        return aiState;
    }

    public String getSkipReason() {
        return skipReason;
    }

    public Long getHelperId() {
        return helperId;
    }

    public Long getHelperUserId() {
        return helperUserId;
    }

    public Instant getQueuedAt() {
        return queuedAt;
    }

    public int getWorkedCount() {
        return workedCount;
    }

    public int getFailedCount() {
        return failedCount;
    }

    public Long getPickedCommentId() {
        return pickedCommentId;
    }

    public Instant getPickedAt() {
        return pickedAt;
    }

    public Instant getFirstPickedAt() {
        return firstPickedAt;
    }

    public boolean isPickChanged() {
        return pickChanged;
    }

    public Instant getPostCreatedAt() {
        return postCreatedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
