package com.community.stock.repository.master;

import com.community.stock.entity.StockChatMessageEntity;
import com.community.zconfiguration.jpa.IrobitRepository;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;

/** 주식 채팅 메시지(stock_chat_messages) — 넣기는 persist, 질의는 {@link StockChatStore} */
public interface StockChatMessageRepository extends IrobitRepository<StockChatMessageEntity, Long> {

    /** 운영자 가리기 — 행을 잠그고 읽는다(이 표를 FK 로 가리키는 표가 없어 표준 잠금으로 결과가 같다) */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StockChatMessageEntity> findWithLockById(Long id);
}
