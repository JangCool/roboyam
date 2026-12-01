package com.community.linkpreview.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** 링크 미리보기를 회원이 1분에 너무 많이 불렀다(429 — 분당 30회, editor-quick-insert-contract) */
public class LinkPreviewTooManyException extends CommonException {

    public LinkPreviewTooManyException(long retryAfterSeconds) {
        super(HttpStatus.TOO_MANY_REQUESTS, "LINK_PREVIEW_TOO_MANY", new MessageRef("error.LINK_PREVIEW_TOO_MANY"), Map.of(), retryAfterSeconds);
    }
}
