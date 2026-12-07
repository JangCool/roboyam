package com.community.stock.repository.master;

import com.community.stock.entity.StockVoteEntity;
import com.community.zconfiguration.jpa.IrobitRepository;

/** 오늘의 투표(stock_votes) — 만들기는 StockVoteStore 의 ON CONFLICT 문장 */
public interface StockVoteRepository extends IrobitRepository<StockVoteEntity, Long> {
}
