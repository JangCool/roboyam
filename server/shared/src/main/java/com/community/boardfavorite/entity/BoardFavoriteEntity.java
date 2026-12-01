package com.community.boardfavorite.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 즐겨찾기 줄 — V277 {@code board_favorites}. (회원, 게시판) 유일, {@code sortOrder} 가 작을수록 앞(0 = 즐겨찾기 줄 맨 앞).
 * 차례 바꾸기는 회원의 줄을 모두 지우고 새로 넣는다({@code BoardFavoriteWriter#replace}). 게시판을 지우면 DB 가 줄을 지운다(CASCADE).
 */
@Entity
@Table(name = "board_favorites")
public class BoardFavoriteEntity {

    @Id
    private Long id;
    private Long userId;
    private Long boardId;
    private short sortOrder;
    private Instant createdAt;

    protected BoardFavoriteEntity() {
    }

    public static BoardFavoriteEntity create(long id, long userId, long boardId, int sortOrder, Instant now) {
        BoardFavoriteEntity row = new BoardFavoriteEntity();
        row.id = id;
        row.userId = userId;
        row.boardId = boardId;
        row.sortOrder = (short) sortOrder;
        row.createdAt = now;
        return row;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getBoardId() {
        return boardId;
    }

    public short getSortOrder() {
        return sortOrder;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
