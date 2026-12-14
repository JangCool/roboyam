package com.community.irobittalk.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** AI 초안 — 제공사 호출이 실패했거나 쓸 만한 질문이 나오지 않았다(503 IROBIT_TALK_AI_FAILED). 후보는 넣지 않는다 */
public class IrobitTalkAiFailedException extends CommonException {

    public IrobitTalkAiFailedException() {
        super(HttpStatus.SERVICE_UNAVAILABLE, "IROBIT_TALK_AI_FAILED", new MessageRef("error.IROBIT_TALK_AI_FAILED"), Map.of(), null);
    }
}
