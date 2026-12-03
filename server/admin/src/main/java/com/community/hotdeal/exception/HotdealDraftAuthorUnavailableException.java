package com.community.hotdeal.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** 글쓴이(핫딜 설정 › 주소로 핫딜 쓰기의 운영자 회원 계정)가 없거나 힘이 멈췄다 — 게시할 수 없다(409) */
public class HotdealDraftAuthorUnavailableException extends CommonException {

    public HotdealDraftAuthorUnavailableException() {
        super(HttpStatus.CONFLICT, "HOTDEAL_DRAFT_AUTHOR_UNAVAILABLE", new MessageRef("error.HOTDEAL_DRAFT_AUTHOR_UNAVAILABLE"), Map.of(), null);
    }
}
