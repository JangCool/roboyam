package com.community.stock.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 오늘 투표가 아닌 투표에 투표했다(날이 바뀜 — 409) */
public class StockVoteClosedException extends CommonException {

    public StockVoteClosedException() {
        super(HttpStatus.CONFLICT, "STOCK_VOTE_CLOSED", new MessageRef("error.STOCK_VOTE_CLOSED"));
    }
}
