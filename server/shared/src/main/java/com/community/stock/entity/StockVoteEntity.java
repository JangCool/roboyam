package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 오늘의 투표 하루 1행({@code stock_votes}, shared V300). 공개 사이트가 그날 처음 읽을 때 만든다(같은 날 동시에 만들어도 한 줄 — {@code vote_date} 유일, 네이티브 {@code ON CONFLICT}).
 * 수는 조건부 증가 문장이, 판정은 관리자 배치({@link #settle})가 바꾼다.
 */
@Entity
@Table(name = "stock_votes")
public class StockVoteEntity {

    @Id
    private Long id;

    private LocalDate voteDate;
    private LocalDate targetDate;
    private String question;
    private int upCount;
    private int downCount;

    @Enumerated(EnumType.STRING)
    private StockVoteChoice result;

    private BigDecimal actualChangePct;
    private Instant settledAt;
    private Instant createdAt;

    protected StockVoteEntity() {
    }

    /** 판정 — 코스피 등락률의 부호(0 이면 {@code VOID}) */
    /** 비교할 마감 스냅샷을 끝내 얻지 못한 투표 — 등락 없이 무효 */
    public void settleVoid(Instant now) {
        this.actualChangePct = null;
        this.result = StockVoteChoice.VOID;
        this.settledAt = now;
    }

    public void settle(BigDecimal changePct, Instant now) {
        this.actualChangePct = changePct;
        this.result = changePct.signum() > 0 ? StockVoteChoice.UP : changePct.signum() < 0 ? StockVoteChoice.DOWN : StockVoteChoice.VOID;
        this.settledAt = now;
    }

    public Long getId() {
        return id;
    }

    public LocalDate getVoteDate() {
        return voteDate;
    }

    public LocalDate getTargetDate() {
        return targetDate;
    }

    public String getQuestion() {
        return question;
    }

    public int getUpCount() {
        return upCount;
    }

    public int getDownCount() {
        return downCount;
    }

    public StockVoteChoice getResult() {
        return result;
    }

    public BigDecimal getActualChangePct() {
        return actualChangePct;
    }

    public Instant getSettledAt() {
        return settledAt;
    }
}
