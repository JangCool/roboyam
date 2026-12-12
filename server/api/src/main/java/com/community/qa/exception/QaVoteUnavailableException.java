package com.community.qa.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 「해 봤더니」를 누를 AI 답이 없다 — 아직 없음 · 지움 · 숨김(409) */
public class QaVoteUnavailableException extends CommonException {

    public QaVoteUnavailableException() {
        super(HttpStatus.CONFLICT, "QA_VOTE_UNAVAILABLE", new MessageRef("error.QA_VOTE_UNAVAILABLE"));
    }
}
