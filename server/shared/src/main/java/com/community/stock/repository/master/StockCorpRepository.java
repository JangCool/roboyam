package com.community.stock.repository.master;

import com.community.stock.entity.StockCorpEntity;
import com.community.zconfiguration.jpa.IrobitRepository;

/** 국내 상장사(stock_corps, shared V314) — 넣기는 persist, 고치기는 변경 감지(배치 한 트랜잭션) */
public interface StockCorpRepository extends IrobitRepository<StockCorpEntity, String> {
}
