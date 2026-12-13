package com.community.pioneer.repository.master;

import com.community.pioneer.entity.PioneerHighlightEntity;
import com.community.zconfiguration.jpa.IrobitRepository;

/** 개척자 강조({@code pioneer_highlights}, V342) — 묶음 읽기는 QueryDSL 쪽 */
public interface PioneerHighlightRepository extends IrobitRepository<PioneerHighlightEntity, Long> {
}
