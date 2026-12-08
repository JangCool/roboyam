package com.community.stock.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/**
 * 주식 채팅 내용을 받을 수 없다(400) — {@code CHAT_LINK}(링크) · {@code CHAT_BLOCKED_WORD}(운영자가 정한 홍보 낱말) ·
 * {@code CAPTCHA_REQUIRED}(비회원 자동입력 방지 통과 기록이 없는데 토큰도 없다). 칸 오류({@code VALIDATION})와 달리 화면이 코드로 갈라 안내한다.
 */
public class StockChatRejectedException extends CommonException {

    public static final String LINK = "CHAT_LINK";
    public static final String BLOCKED_WORD = "CHAT_BLOCKED_WORD";
    public static final String CAPTCHA_REQUIRED = "CAPTCHA_REQUIRED";

    public StockChatRejectedException(String code) {
        super(HttpStatus.BAD_REQUEST, code, new MessageRef("error." + code));
    }
}
