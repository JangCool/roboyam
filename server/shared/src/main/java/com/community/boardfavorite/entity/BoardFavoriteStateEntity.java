package com.community.boardfavorite.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 즐겨찾기를 채운 적 있는 회원 — V277 {@code board_favorite_states}(행 있음 = 채워짐). 행이 있는데 줄이 없으면 회원이 모두 뺀 것이다.
 * 행은 네이티브 upsert 로만 만든다({@code BoardFavoriteRepositoryQDSL} — 동시 요청에도 하나만 생기게).
 */
@Entity
@Table(name = "board_favorite_states")
public class BoardFavoriteStateEntity {

    @Id
    private Long userId;
    private Instant createdAt;
    private Instant updatedAt;

    protected BoardFavoriteStateEntity() {
    }

    public Long getUserId() {
        return userId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
