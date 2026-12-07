package com.community.stock.repository.master;

import com.community.stock.entity.StockItemEntity;
import com.community.zconfiguration.jpa.IrobitRepository;

/** 시세 항목 설정 표(stock_items) */
public interface StockItemRepository extends IrobitRepository<StockItemEntity, String> {
}
