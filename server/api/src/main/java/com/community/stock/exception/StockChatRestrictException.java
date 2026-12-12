package com.community.stock.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/**
 * 강퇴 · 차단을 걸 수 없다 — 403 {@code CHAT_RESTRICT_PROTECTED}(대상이 운영진 · 주식 게시판 스텝) · 409 {@code CHAT_RESTRICT_NO_IP}(손님 메시지에 IP 해시가 없음) ·
 * 404 {@code STOCK_CHAT_NOT_FOUND}(메시지 없음).
 */
public class StockChatRestrictException extends CommonException {

    public static final String PROTECTED = "CHAT_RESTRICT_PROTECTED";
    public static final String NO_IP = "CHAT_RESTRICT_NO_IP";
    public static final String NOT_FOUND = "STOCK_CHAT_NOT_FOUND";

    private StockChatRestrictException(HttpStatus status, String code) {
        super(status, code, new MessageRef("error." + code));
    }

    public static StockChatRestrictException protectedTarget() {
        return new StockChatRestrictException(HttpStatus.FORBIDDEN, PROTECTED);
    }

    public static StockChatRestrictException noIp() {
        return new StockChatRestrictException(HttpStatus.CONFLICT, NO_IP);
    }

    public static StockChatRestrictException messageNotFound() {
        return new StockChatRestrictException(HttpStatus.NOT_FOUND, NOT_FOUND);
    }
}
