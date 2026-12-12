package com.community.qa.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 이 답은 채택할 수 없다 — 지우거나 숨긴 댓글 · 답글 · 도우미가 아닌 AI 회원의 댓글(409) */
public class QaPickUnavailableException extends CommonException {

    public QaPickUnavailableException() {
        super(HttpStatus.CONFLICT, "QA_PICK_UNAVAILABLE", new MessageRef("error.QA_PICK_UNAVAILABLE"));
    }
}
