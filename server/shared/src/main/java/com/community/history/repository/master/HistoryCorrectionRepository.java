package com.community.history.repository.master;

import com.community.history.entity.HistoryCorrectionEntity;
import com.community.zconfiguration.jpa.IrobitRepository;

/** 역사관 정정({@code history_corrections}, V342) — 묶음 읽기는 QueryDSL 쪽 */
public interface HistoryCorrectionRepository extends IrobitRepository<HistoryCorrectionEntity, Long> {
}
