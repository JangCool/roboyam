package com.community.irobittalk.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** 로그인한 운영자에게 힘이 살아 있는 운영자 회원 계정이 없다(연결 없음 · 멈춤 — 400 IROBIT_TALK_WRITER_NOT_LINKED). 질문 올리기 */
public class IrobitTalkWriterNotLinkedException extends CommonException {

    public IrobitTalkWriterNotLinkedException() {
        super(HttpStatus.BAD_REQUEST, "IROBIT_TALK_WRITER_NOT_LINKED", new MessageRef("error.IROBIT_TALK_WRITER_NOT_LINKED"), Map.of(), null);
    }
}
