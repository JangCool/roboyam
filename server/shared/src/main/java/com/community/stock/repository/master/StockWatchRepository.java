package com.community.stock.repository.master;

import com.community.stock.entity.StockWatchEntity;
import com.community.zconfiguration.jpa.IrobitRepository;

/** 회원 관심 항목(stock_watchlist) — 넣기는 persist, 질의는 {@link StockWatchStore} */
public interface StockWatchRepository extends IrobitRepository<StockWatchEntity, StockWatchEntity.Key> {
}
