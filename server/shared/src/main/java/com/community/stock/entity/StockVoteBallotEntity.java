package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/** 회원 한 사람의 투표({@code stock_vote_ballots}, shared V300 — 투표 + 회원 한 줄). 넣기는 네이티브 {@code ON CONFLICT DO NOTHING}, 판정은 대량 갱신 */
@Entity
@Table(name = "stock_vote_ballots")
@IdClass(StockVoteBallotEntity.Key.class)
public class StockVoteBallotEntity {

    @Id
    private Long voteId;

    @Id
    private Long userId;

    @Enumerated(EnumType.STRING)
    private StockVoteChoice choice;

    private Boolean hit;
    private Instant createdAt;

    protected StockVoteBallotEntity() {
    }

    public Long getVoteId() {
        return voteId;
    }

    public Long getUserId() {
        return userId;
    }

    public StockVoteChoice getChoice() {
        return choice;
    }

    public Boolean getHit() {
        return hit;
    }

    /** 복합 키(투표 + 회원) */
    public static class Key implements Serializable {

        private Long voteId;
        private Long userId;

        protected Key() {
        }

        public Key(Long voteId, Long userId) {
            this.voteId = voteId;
            this.userId = userId;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key that && Objects.equals(voteId, that.voteId) && Objects.equals(userId, that.userId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(voteId, userId);
        }
    }
}
