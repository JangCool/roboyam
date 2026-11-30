package com.community.group.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 운영자가 회원 개설 신청을 껐다(403 — V275 「회원 개설 신청 받기」) — 코드 {@code GROUP_REQUESTS_CLOSED}. 운영자 직접 개설은 막지 않는다 */
public class GroupRequestsClosedException extends CommonException {

    public GroupRequestsClosedException() {
        super(HttpStatus.FORBIDDEN, "GROUP_REQUESTS_CLOSED", new MessageRef("error.GROUP_REQUESTS_CLOSED"));
    }
}
