package com.community.irobittalk.service;

import com.community.board.dto.BoardCatalogSnapshot;
import com.community.home.dto.GadgetSpec;
import com.community.home.entity.GadgetEntity;
import com.community.home.repository.master.GadgetRepository;
import com.community.home.service.GadgetKinds;
import com.community.home.service.HomeLayoutDefaults;
import com.community.site.entity.SiteSettingEntity;
import com.community.site.repository.master.SiteSettingRepository;
import com.community.site.service.SiteThemes;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/**
 * 지금 사이트 홈의 「IROBIT 한 줄 토크」 주제 → 게시판(irobit-talk-contract) — 사이트 테마의 홈 가젯 중 첫 IROBIT_TALK 가젯 설정({@code topics}), 홈에 그 가젯이 없거나
 * 배치를 저장하지 않았으면 기본 게시판({@link IrobitTalk#DEFAULT_SLUGS}). 질문 제안(api)·관리자 「지금 걸린 질문」·AI 초안(admin)이 같은 기준을 쓴다.
 */
@Component
public class IrobitTalkTopics {

    private final SiteSettingRepository siteSettings;
    private final GadgetRepository gadgets;

    public IrobitTalkTopics(SiteSettingRepository siteSettings, GadgetRepository gadgets) {
        this.siteSettings = siteSettings;
        this.gadgets = gadgets;
    }

    @Transactional(readOnly = true)
    public List<IrobitTalk.Topic> current(BoardCatalogSnapshot s) {
        return IrobitTalk.topics(config(), s);
    }

    /** 홈 IROBIT_TALK 가젯 설정(없으면 null — 기본 게시판) */
    private JsonNode config() {
        String theme = SiteThemes.normalize(siteSettings.findById(SiteSettingEntity.ROW_ID).map(SiteSettingEntity::getTheme).orElse(null));
        List<GadgetEntity> stored = gadgets.findByThemeAndPageIdIsNullAndBoardLayoutFalseOrderByIdAsc(theme);
        List<GadgetSpec> specs = stored.isEmpty() ? HomeLayoutDefaults.of(theme).gadgets() : stored.stream().map(GadgetEntity::toSpec).toList();
        return specs.stream().filter(g -> GadgetKinds.IROBIT_TALK.equals(g.type())).findFirst().map(GadgetSpec::config).orElse(null);
    }
}
