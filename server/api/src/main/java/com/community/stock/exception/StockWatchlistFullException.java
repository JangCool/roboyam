package com.community.stock.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 관심 항목이 한도(30개)에 찼다(409) */
public class StockWatchlistFullException extends CommonException {

    public StockWatchlistFullException(int limit) {
        super(HttpStatus.CONFLICT, "WATCHLIST_FULL", new MessageRef("error.WATCHLIST_FULL", String.valueOf(limit)));
    }
}
