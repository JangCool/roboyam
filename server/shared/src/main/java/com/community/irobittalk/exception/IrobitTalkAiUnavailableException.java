package com.community.irobittalk.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** AI 초안 — 쓸 수 있는 제공사 키·켜진 기본 모델이 없다(400 IROBIT_TALK_AI_UNAVAILABLE) */
public class IrobitTalkAiUnavailableException extends CommonException {

    public IrobitTalkAiUnavailableException() {
        super(HttpStatus.BAD_REQUEST, "IROBIT_TALK_AI_UNAVAILABLE", new MessageRef("error.IROBIT_TALK_AI_UNAVAILABLE"), Map.of(), null);
    }
}
