package com.community.qa.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 내 댓글은 채택할 수 없다(409) */
public class QaPickOwnException extends CommonException {

    public QaPickOwnException() {
        super(HttpStatus.CONFLICT, "QA_PICK_OWN", new MessageRef("error.QA_PICK_OWN"));
    }
}
