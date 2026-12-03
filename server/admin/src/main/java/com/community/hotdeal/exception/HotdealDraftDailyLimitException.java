package com.community.hotdeal.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** 주소로 핫딜 쓰기의 하루 게시 상한(한국 시각 하루)에 닿았다(429) — 인자는 상한 */
public class HotdealDraftDailyLimitException extends CommonException {

    public HotdealDraftDailyLimitException(int limit) {
        super(HttpStatus.TOO_MANY_REQUESTS, "HOTDEAL_DRAFT_DAILY_LIMIT", new MessageRef("error.HOTDEAL_DRAFT_DAILY_LIMIT", limit), Map.of(), null);
    }
}
