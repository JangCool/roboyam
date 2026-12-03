package com.community.hotdeal.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** 주소로 핫딜 쓰기 초안이 없다(404) */
public class HotdealDraftNotFoundException extends CommonException {

    public HotdealDraftNotFoundException() {
        super(HttpStatus.NOT_FOUND, "HOTDEAL_DRAFT_NOT_FOUND", new MessageRef("error.HOTDEAL_DRAFT_NOT_FOUND"), Map.of(), null);
    }
}
