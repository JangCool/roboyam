package com.community.stock.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 주식 관리에서 고칠 줄이 없다 — 404 {@code STOCK_ITEM_NOT_FOUND}(항목) · {@code STOCK_EVENT_NOT_FOUND}(일정) · {@code STOCK_CHAT_NOT_FOUND}(채팅 메시지) · {@code STOCK_CHAT_RESTRICTION_NOT_FOUND}(채팅 강퇴 · 차단) · {@code STOCK_STICKER_NOT_FOUND}(채팅 스티커 상품) */
public class StockAdminNotFoundException extends CommonException {

    public static final String ITEM = "STOCK_ITEM_NOT_FOUND";
    public static final String EVENT = "STOCK_EVENT_NOT_FOUND";
    public static final String CHAT = "STOCK_CHAT_NOT_FOUND";
    public static final String CHAT_RESTRICTION = "STOCK_CHAT_RESTRICTION_NOT_FOUND";
    /** 채팅 스티커 상품(V354) */
    public static final String STICKER = "STOCK_STICKER_NOT_FOUND";

    public StockAdminNotFoundException(String code) {
        super(HttpStatus.NOT_FOUND, code, new MessageRef("error." + code));
    }
}
