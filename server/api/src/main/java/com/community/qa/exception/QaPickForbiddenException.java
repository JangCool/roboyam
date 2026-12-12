package com.community.qa.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 질문을 쓴 사람이 아니다 — 채택·채택 취소는 글쓴이만(403) */
public class QaPickForbiddenException extends CommonException {

    public QaPickForbiddenException() {
        super(HttpStatus.FORBIDDEN, "QA_PICK_FORBIDDEN", new MessageRef("error.QA_PICK_FORBIDDEN"));
    }
}
