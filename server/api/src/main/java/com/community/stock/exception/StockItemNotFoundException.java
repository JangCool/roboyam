package com.community.stock.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.http.HttpStatus;

/** 없거나 꺼진 시세 항목(404) */
public class StockItemNotFoundException extends CommonException {

    public StockItemNotFoundException() {
        super(HttpStatus.NOT_FOUND, "STOCK_ITEM_NOT_FOUND", new MessageRef("error.STOCK_ITEM_NOT_FOUND"));
    }
}
