package com.community.qa.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 채택이 고정됐다 — 처음 채택 + 24시간이 지났거나 한 번의 취소·바꾸기를 이미 썼다(409) */
public class QaPickLockedException extends CommonException {

    public QaPickLockedException() {
        super(HttpStatus.CONFLICT, "QA_PICK_LOCKED", new MessageRef("error.QA_PICK_LOCKED"));
    }
}
