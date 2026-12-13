package com.community.history.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 아이로빗 역사관(pioneer-history-contract) 업무 오류 */
public class HistoryException extends CommonException {

    private HistoryException(HttpStatus status, String code) {
        super(status, code, new MessageRef("error." + code));
    }

    /** 404 — 없는 기록(공개 쪽은 숨긴 기록도) */
    public static HistoryException notFound() {
        return new HistoryException(HttpStatus.NOT_FOUND, "HISTORY_NOT_FOUND");
    }

    /** 404 — 없는 게시판(게시판 연혁) */
    public static HistoryException boardNotFound() {
        return new HistoryException(HttpStatus.NOT_FOUND, "HISTORY_BOARD_NOT_FOUND");
    }
}
