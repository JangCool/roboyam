package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 채팅 스티커 상품 한 줄({@code stock_chat_stickers}, shared V354 — stock-chat-sticker-contract). 관리자 서버가 만들고 바꾸며 공개 사이트 서버는 읽는다.
 * {@code imagePath} 는 화면 정적 경로(「/」로 시작) 또는 관리자가 올린 그림의 저장소 키 — 주소는 {@code StockStickerImages#url} 이 만든다.
 * {@code pricePoints} 는 지금 모두 0(유료 전환 때 연다 — 관리자 API 는 받지 않는다).
 */
@Entity
@Table(name = "stock_chat_stickers")
public class StockChatStickerEntity {

    /** 상품명 글자 수(코드 포인트) */
    public static final int NAME_MAX = 12;

    @Id
    private Long id;

    private String name;
    private String imagePath;
    private int pricePoints;
    private boolean enabled;
    private int sortOrder;
    private Instant createdAt;
    private Instant updatedAt;
    private Long updatedBy;

    protected StockChatStickerEntity() {
    }

    /** 새 상품(가격 0 — 검사는 서비스가 끝냈다) */
    public static StockChatStickerEntity create(long id, String name, String imagePath, boolean enabled, int sortOrder, long operatorId, Instant now) {
        StockChatStickerEntity row = new StockChatStickerEntity();
        row.id = id;
        row.name = name;
        row.imagePath = imagePath;
        row.pricePoints = 0;
        row.enabled = enabled;
        row.sortOrder = sortOrder;
        row.createdAt = now;
        row.updatedAt = now;
        row.updatedBy = operatorId;
        return row;
    }

    /** 이름 · 그림 · 켜기를 바꾼다(가격은 그대로) */
    public void change(String name, String imagePath, boolean enabled, long operatorId, Instant now) {
        this.name = name;
        this.imagePath = imagePath;
        this.enabled = enabled;
        touch(operatorId, now);
    }

    /** 끈다(보낸 적 있는 상품의 「지우기」) — 이미 꺼져 있으면 false */
    public boolean disable(long operatorId, Instant now) {
        if (!enabled) {
            return false;
        }
        this.enabled = false;
        touch(operatorId, now);
        return true;
    }

    /** 순서를 바꾼다 */
    public void moveTo(int sortOrder, long operatorId, Instant now) {
        this.sortOrder = sortOrder;
        touch(operatorId, now);
    }

    private void touch(long operatorId, Instant now) {
        this.updatedBy = operatorId;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getImagePath() {
        return imagePath;
    }

    public int getPricePoints() {
        return pricePoints;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getUpdatedBy() {
        return updatedBy;
    }
}
