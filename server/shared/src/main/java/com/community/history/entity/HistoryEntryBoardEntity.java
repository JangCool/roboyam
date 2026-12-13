package com.community.history.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;

/** 역사관 기록에 걸린 게시판 — {@code history_entry_boards}(V342). 게시판 걸러 보기·게시판 연혁 카드의 기록 수 */
@Entity
@Table(name = "history_entry_boards")
@IdClass(HistoryEntryBoardEntity.Key.class)
public class HistoryEntryBoardEntity {

    @Id
    private Long entryId;
    @Id
    private Long boardId;

    protected HistoryEntryBoardEntity() {
    }

    public static HistoryEntryBoardEntity of(long entryId, long boardId) {
        HistoryEntryBoardEntity e = new HistoryEntryBoardEntity();
        e.entryId = entryId;
        e.boardId = boardId;
        return e;
    }

    public Long getEntryId() {
        return entryId;
    }

    public Long getBoardId() {
        return boardId;
    }

    /** 복합 키 */
    public static class Key implements Serializable {

        private Long entryId;
        private Long boardId;

        public Key() {
        }

        public Key(Long entryId, Long boardId) {
            this.entryId = entryId;
            this.boardId = boardId;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(entryId, k.entryId) && Objects.equals(boardId, k.boardId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(entryId, boardId);
        }
    }
}
