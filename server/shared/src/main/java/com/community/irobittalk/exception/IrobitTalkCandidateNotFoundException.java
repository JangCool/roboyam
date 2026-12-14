package com.community.irobittalk.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** 질문 후보가 없다(404 IROBIT_TALK_CANDIDATE_NOT_FOUND) */
public class IrobitTalkCandidateNotFoundException extends CommonException {

    public IrobitTalkCandidateNotFoundException() {
        super(HttpStatus.NOT_FOUND, "IROBIT_TALK_CANDIDATE_NOT_FOUND", new MessageRef("error.IROBIT_TALK_CANDIDATE_NOT_FOUND"), Map.of(), null);
    }
}
