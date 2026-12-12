package com.community.stock.repository.master;

import com.community.stock.entity.StockChatRestrictionEntity;
import com.community.zconfiguration.jpa.IrobitRepository;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;

/** 주식 채팅 강퇴 · 차단(stock_chat_restrictions, shared V332) — 넣기는 persist, 질의는 {@link StockChatRestrictionStore} */
public interface StockChatRestrictionRepository extends IrobitRepository<StockChatRestrictionEntity, Long> {

    /** 관리자 해제 — 행을 잠그고 읽는다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StockChatRestrictionEntity> findWithLockById(Long id);
}
