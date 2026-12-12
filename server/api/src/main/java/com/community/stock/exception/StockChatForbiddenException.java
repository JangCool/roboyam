package com.community.stock.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/**
 * 주식 채팅에서 이 사람은 이 일을 할 수 없다(403) — {@code CHAT_GUEST_DISABLED}(비회원 쓰기 꺼짐) · {@code CHAT_IMAGE_MEMBER_ONLY}(비회원 이미지) ·
 * {@code CHAT_DELETE_EXPIRED}(본인 메시지지만 보낸 지 1시간이 지나 지울 수 없음)
 */
public class StockChatForbiddenException extends CommonException {

    public static final String GUEST_DISABLED = "CHAT_GUEST_DISABLED";
    public static final String IMAGE_MEMBER_ONLY = "CHAT_IMAGE_MEMBER_ONLY";
    public static final String DELETE_EXPIRED = "CHAT_DELETE_EXPIRED";

    public StockChatForbiddenException(String code) {
        super(HttpStatus.FORBIDDEN, code, new MessageRef("error." + code));
    }
}
