package com.community.irobittalk.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** 질문 제안의 하루 한도(한국 시각 하루)에 닿았다(429) — 인자는 한도 */
public class IrobitTalkSuggestionLimitException extends CommonException {

    public IrobitTalkSuggestionLimitException(int limit) {
        super(HttpStatus.TOO_MANY_REQUESTS, "IROBIT_TALK_SUGGESTION_LIMIT", new MessageRef("error.IROBIT_TALK_SUGGESTION_LIMIT", limit), Map.of(), null);
    }
}
