package com.community.history.repository.master;

import com.community.history.entity.HistoryEntryEntity;
import com.community.zconfiguration.jpa.IrobitRepository;

/** 역사관 기록({@code history_entries}, V342) — 묶음 읽기는 QueryDSL 쪽 */
public interface HistoryEntryRepository extends IrobitRepository<HistoryEntryEntity, Long> {
}
