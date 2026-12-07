package com.community.stock.repository.master;

import com.community.stock.entity.StockEventEntity;
import com.community.zconfiguration.jpa.IrobitRepository;

/** 경제 일정(stock_events) — 넣기는 persist */
public interface StockEventRepository extends IrobitRepository<StockEventEntity, Long> {
}
