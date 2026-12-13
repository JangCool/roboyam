package com.community.pioneer.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 개척자(pioneer-history-contract) 업무 오류 — 코드마다 정적 팩터리. 문구 키는 {@code error.<코드>} */
public class PioneerException extends CommonException {

    private PioneerException(HttpStatus status, String code) {
        super(status, code, new MessageRef("error." + code));
    }

    /** 404 — 없는 줄(남의 줄 포함) */
    public static PioneerException notFound() {
        return new PioneerException(HttpStatus.NOT_FOUND, "PIONEER_NOT_FOUND");
    }

    /** 404 — 없는 게시판 */
    public static PioneerException boardNotFound() {
        return new PioneerException(HttpStatus.NOT_FOUND, "PIONEER_BOARD_NOT_FOUND");
    }

    /** 409 — 이미 끝난 줄이라 내려놓거나 박탈할 수 없다(대기·확정 줄만) */
    public static PioneerException stateInvalid() {
        return new PioneerException(HttpStatus.CONFLICT, "PIONEER_STATE_INVALID");
    }

    /** 409 — 개척자 대상으로 켤 수 없는 게시판(공지·운영·비밀·익명·19금·일반 게시판 아님) */
    public static PioneerException boardNotAllowed() {
        return new PioneerException(HttpStatus.CONFLICT, "PIONEER_BOARD_NOT_ALLOWED");
    }

    /** 403 — 이 글을 강조할 수 없다(확정 개척자가 아니거나 그 게시판의 자기 글이 아님 · 기능 꺼짐) */
    public static PioneerException highlightNotAllowed() {
        return new PioneerException(HttpStatus.FORBIDDEN, "PIONEER_HIGHLIGHT_NOT_ALLOWED");
    }

    /** 409 — 이번 달 강조 횟수를 다 썼다 */
    public static PioneerException highlightNoneLeft() {
        return new PioneerException(HttpStatus.CONFLICT, "PIONEER_HIGHLIGHT_NONE_LEFT");
    }

    /** 409 — 이미 강조 중인 글이 있다(한 번에 한 글) */
    public static PioneerException highlightActive() {
        return new PioneerException(HttpStatus.CONFLICT, "PIONEER_HIGHLIGHT_ACTIVE");
    }

    /** 404 — 강조 중이 아니다(끄기) */
    public static PioneerException highlightNotFound() {
        return new PioneerException(HttpStatus.NOT_FOUND, "PIONEER_HIGHLIGHT_NOT_FOUND");
    }
}
