package com.community.user.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 전설이 된(탈퇴한) 개척자의 박제 닉네임이라 쓸 수 없다(409 — pioneer-history-contract 규칙 6). 문구에 닉네임을 싣지 않는다 */
public class NicknameLegendException extends CommonException {

    public NicknameLegendException() {
        super(HttpStatus.CONFLICT, "NICKNAME_LEGEND", new MessageRef("error.NICKNAME_LEGEND"));
    }
}
