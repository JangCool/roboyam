package com.community.history.repository.master;

import com.community.history.entity.HistoryEntryBoardEntity;
import com.community.zconfiguration.jpa.IrobitRepository;

/** 역사관 기록의 게시판({@code history_entry_boards}, V342) — 묶음 읽기는 QueryDSL 쪽 */
public interface HistoryEntryBoardRepository extends IrobitRepository<HistoryEntryBoardEntity, HistoryEntryBoardEntity.Key> {
}
