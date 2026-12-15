package com.community.stock.repository.master;

import com.community.stock.entity.StockChatStickerEntity;
import com.community.zconfiguration.jpa.IrobitRepository;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;

/** 채팅 스티커 상품(stock_chat_stickers, shared V354) — 넣기는 persist, 고치기는 update */
public interface StockChatStickerRepository extends IrobitRepository<StockChatStickerEntity, Long> {

    /** 순서대로(켠 것 · 끈 것 모두) */
    List<StockChatStickerEntity> findAllByOrderBySortOrderAscIdAsc();

    /** 켠 것만 순서대로 */
    List<StockChatStickerEntity> findByEnabledTrueOrderBySortOrderAscIdAsc();

    /** 관리자 고치기 · 지우기 — 행을 잠그고 읽는다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StockChatStickerEntity> findWithLockById(Long id);
}
