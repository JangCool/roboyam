package com.community.hotdeal.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** 그사이 다른 운영자가 초안을 처리했다 — 지금 상태에서는 할 수 없다(409) */
public class HotdealDraftStateChangedException extends CommonException {

    public HotdealDraftStateChangedException() {
        super(HttpStatus.CONFLICT, "HOTDEAL_DRAFT_STATE_CHANGED", new MessageRef("error.HOTDEAL_DRAFT_STATE_CHANGED"), Map.of(), null);
    }
}
