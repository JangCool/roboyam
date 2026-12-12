package com.community.qa.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 취소할 채택이 없다(409) */
public class QaNotPickedException extends CommonException {

    public QaNotPickedException() {
        super(HttpStatus.CONFLICT, "QA_NOT_PICKED", new MessageRef("error.QA_NOT_PICKED"));
    }
}
