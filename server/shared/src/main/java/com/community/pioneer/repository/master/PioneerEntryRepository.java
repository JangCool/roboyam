package com.community.pioneer.repository.master;

import com.community.pioneer.entity.PioneerEntryEntity;
import com.community.zconfiguration.jpa.IrobitRepository;

/** 개척자 줄({@code pioneer_entries}, V342) — 묶음 읽기는 QueryDSL 쪽 */
public interface PioneerEntryRepository extends IrobitRepository<PioneerEntryEntity, Long> {
}
