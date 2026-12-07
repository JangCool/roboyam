package com.community.stock.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 오늘 이미 다른 쪽에 투표했다(하루 한 번 — 409). 같은 쪽을 다시 보내면 200(멱등) */
public class StockAlreadyVotedException extends CommonException {

    public StockAlreadyVotedException() {
        super(HttpStatus.CONFLICT, "STOCK_ALREADY_VOTED", new MessageRef("error.STOCK_ALREADY_VOTED"));
    }
}
