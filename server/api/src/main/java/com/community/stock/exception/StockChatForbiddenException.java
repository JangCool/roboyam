package com.community.stock.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 주식 채팅에서 이 사람은 이 일을 할 수 없다(403) — {@code CHAT_GUEST_DISABLED}(비회원 쓰기 꺼짐) · {@code CHAT_IMAGE_MEMBER_ONLY}(비회원 이미지) */
public class StockChatForbiddenException extends CommonException {

    public static final String GUEST_DISABLED = "CHAT_GUEST_DISABLED";
    public static final String IMAGE_MEMBER_ONLY = "CHAT_IMAGE_MEMBER_ONLY";

    public StockChatForbiddenException(String code) {
        super(HttpStatus.FORBIDDEN, code, new MessageRef("error." + code));
    }
}
