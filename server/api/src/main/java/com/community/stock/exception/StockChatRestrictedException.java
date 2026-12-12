package com.community.stock.exception;

import com.community.stock.dto.response.StockChatRestrictionView;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * 강퇴 · 영구 차단으로 채팅 쓰기가 막혔다 — 403 {@code CHAT_RESTRICTED}. 오류 본문 최상위 {@code chatRestriction} = {@code {kind, until}}(영구 차단이면 {@code until} null).
 */
public class StockChatRestrictedException extends CommonException {

    public static final String CODE = "CHAT_RESTRICTED";

    public StockChatRestrictedException(StockChatRestrictionView restriction) {
        super(HttpStatus.FORBIDDEN, CODE, new MessageRef("error." + CODE));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("kind", restriction.kind());
        body.put("until", restriction.until() == null ? null : restriction.until().toString());
        extra("chatRestriction", body);
    }
}
