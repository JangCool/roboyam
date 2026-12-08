package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 주식 채팅 이미지 한 장({@code stock_chat_images}, shared V309) — 회원이 올리고 보내기에서 메시지가 붙는다({@code messageId}). 한도(n분에 m번)는 올린 시각으로 센다.
 * 붙이기는 조건부 UPDATE({@code StockChatStore#attachImage})로 한다.
 */
@Entity
@Table(name = "stock_chat_images")
public class StockChatImageEntity {

    @Id
    private Long id;

    private Long userId;
    private String storageKey;
    private String contentType;
    private int bytes;
    private int width;
    private int height;
    private Long messageId;
    private Instant createdAt;

    protected StockChatImageEntity() {
    }

    public static StockChatImageEntity create(long id, long userId, String storageKey, String contentType, int bytes, int width, int height, Instant now) {
        StockChatImageEntity row = new StockChatImageEntity();
        row.id = id;
        row.userId = userId;
        row.storageKey = storageKey;
        row.contentType = contentType;
        row.bytes = bytes;
        row.width = width;
        row.height = height;
        row.createdAt = now;
        return row;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public String getContentType() {
        return contentType;
    }

    public int getBytes() {
        return bytes;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public Long getMessageId() {
        return messageId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
