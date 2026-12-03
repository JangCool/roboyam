package com.community.hotdeal.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** AI 다시 쓰기 — 쓸 수 있는 AI 제공사·기본 모델이 없거나 제공사가 실패했다(503) */
public class HotdealDraftAiUnavailableException extends CommonException {

    public HotdealDraftAiUnavailableException() {
        super(HttpStatus.SERVICE_UNAVAILABLE, "HOTDEAL_DRAFT_AI_UNAVAILABLE", new MessageRef("error.HOTDEAL_DRAFT_AI_UNAVAILABLE"), Map.of(), null);
    }
}
