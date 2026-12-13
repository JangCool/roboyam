package com.community.pioneer.service;

import com.community.pioneer.dto.PioneerSettings;
import com.community.pioneer.entity.PioneerSettingEntity;
import com.community.pioneer.repository.master.PioneerSettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 개척자 설정 읽기 — 행 하나라 매번 읽는다(키 하나 조회). 행이 없으면 꺼짐 + 기본값 */
@Service
public class PioneerSettingsReader {

    private final PioneerSettingRepository settings;

    public PioneerSettingsReader(PioneerSettingRepository settings) {
        this.settings = settings;
    }

    @Transactional(readOnly = true)
    public PioneerSettings current() {
        return settings.findById(PioneerSettingEntity.ID).map(PioneerSettings::of).orElse(PioneerSettings.DEFAULTS);
    }
}
