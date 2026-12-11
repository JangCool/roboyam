package com.community.boardfavorite.entity;

import com.community.boardfavorite.dto.BoardFavoriteTarget;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 즐겨찾기 줄 — V277 {@code board_favorites}. 게시판({@code boardId}) 또는 메뉴 링크 항목({@code menuNodeId}, V327) 하나를 가리킨다(둘 중 하나만).
 * (회원, 게시판)·(회원, 메뉴 항목) 유일, {@code sortOrder} 가 작을수록 앞(0 = 즐겨찾기 줄 맨 앞 — 게시판과 링크 항목이 한 차례).
 * 차례 바꾸기는 회원의 줄을 모두 지우고 새로 넣는다({@code BoardFavoriteWriter#replace}). 게시판을 지우면 DB 가 줄을 지운다(CASCADE).
 * 메뉴 항목에는 FK 가 없다 — 지워진 항목의 줄은 조회에서 빠지고 다음 저장 때 정리된다(V327 주석).
 */
@Entity
@Table(name = "board_favorites")
public class BoardFavoriteEntity {

    @Id
    private Long id;
    private Long userId;
    private Long boardId;
    private Long menuNodeId;
    private short sortOrder;
    private Instant createdAt;

    protected BoardFavoriteEntity() {
    }

    public static BoardFavoriteEntity create(long id, long userId, BoardFavoriteTarget target, int sortOrder, Instant now) {
        BoardFavoriteEntity row = new BoardFavoriteEntity();
        row.id = id;
        row.userId = userId;
        row.boardId = target.boardId();
        row.menuNodeId = target.menuNodeId();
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

    /** 게시판 ID — 링크 항목 줄이면 null */
    public Long getBoardId() {
        return boardId;
    }

    /** 메뉴 링크 항목 ID({@code menu_nodes.id}) — 게시판 줄이면 null */
    public Long getMenuNodeId() {
        return menuNodeId;
    }

    public short getSortOrder() {
        return sortOrder;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
