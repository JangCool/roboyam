package com.community.stock.repository.master;

import com.community.stock.entity.StockSettingsEntity;
import com.community.zconfiguration.jpa.IrobitRepository;

/** 주식 페이지 설정 1행(stock_settings) */
public interface StockSettingsRepository extends IrobitRepository<StockSettingsEntity, Short> {
}
