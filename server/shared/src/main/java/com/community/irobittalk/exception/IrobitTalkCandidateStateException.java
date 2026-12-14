package com.community.irobittalk.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** 질문 후보 상태가 그 일을 할 수 없다(409 IROBIT_TALK_CANDIDATE_STATE — 올린 후보 숨기기 · 검토 대기 되살리기 · 숨긴 후보 올리기 등) */
public class IrobitTalkCandidateStateException extends CommonException {

    public IrobitTalkCandidateStateException() {
        super(HttpStatus.CONFLICT, "IROBIT_TALK_CANDIDATE_STATE", new MessageRef("error.IROBIT_TALK_CANDIDATE_STATE"), Map.of(), null);
    }
}
