package com.community.stock.repository.master;

import com.community.stock.entity.StockChatImageEntity;
import com.community.zconfiguration.jpa.IrobitRepository;

/** 주식 채팅 이미지(stock_chat_images) — 넣기는 persist, 질의·붙이기·정리는 {@link StockChatStore} */
public interface StockChatImageRepository extends IrobitRepository<StockChatImageEntity, Long> {
}
