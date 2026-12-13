package com.community.pioneer.repository.master;

import com.community.pioneer.entity.PioneerSettingEntity;
import com.community.zconfiguration.jpa.IrobitRepository;

/** 개척자 설정({@code pioneer_settings}, V342 — 행 하나) — 묶음 읽기는 QueryDSL 쪽 */
public interface PioneerSettingRepository extends IrobitRepository<PioneerSettingEntity, Integer> {
}
