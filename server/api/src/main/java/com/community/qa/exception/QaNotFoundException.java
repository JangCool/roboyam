package com.community.qa.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 질문·답변 글이 아니다 — 「질문·답변 쓰기」가 꺼진 게시판 · 소모임 글(404 — ai-robot-lab-contract 「질문·답변」) */
public class QaNotFoundException extends CommonException {

    public QaNotFoundException() {
        super(HttpStatus.NOT_FOUND, "QA_NOT_FOUND", new MessageRef("error.QA_NOT_FOUND"));
    }
}
