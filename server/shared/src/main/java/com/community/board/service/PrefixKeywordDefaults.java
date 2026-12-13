package com.community.board.service;

import com.community.board.entity.PrefixKeywordDefaultEntity;
import com.community.board.repository.master.PrefixKeywordDefaultRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * 말머리 이름별 기본 찾는 말 사전({@code prefix_keyword_defaults}, V344 — prefix-auto-contract) 읽기.
 * 새 말머리(게시판 만들기·설치 프리셋·관리자 추가·AI 상담)를 만들 때 찾는 말을 받지 않았으면 같은 이름의 값으로 채운다. 사전에 없는 이름은 빈 목록.
 * 체험단 말머리({@link BoardFields#TRIAL_PREFIX})는 채우지 않는다(자동 대상 아님).
 */
@Component
public class PrefixKeywordDefaults {

    private final PrefixKeywordDefaultRepository repository;

    public PrefixKeywordDefaults(PrefixKeywordDefaultRepository repository) {
        this.repository = repository;
    }

    /** 이 이름의 기본 찾는 말 — 없으면 빈 목록 */
    public List<String> keywordsFor(String name) {
        if (name == null || name.isBlank()) {
            return List.of();
        }
        return repository.findById(name.strip()).map(PrefixKeywordDefaultEntity::getKeywords).orElse(List.of());
    }

    /** 사전 전부(이름 → 찾는 말) — 말머리를 여러 개 만들 때 한 번에 읽는다 */
    public Lookup lookup() {
        Map<String, List<String>> map = new HashMap<>();
        for (PrefixKeywordDefaultEntity row : repository.findAll()) {
            map.put(row.getName(), row.getKeywords());
        }
        return new Lookup(Map.copyOf(map));
    }

    /** 한 번 읽은 사전 */
    public record Lookup(Map<String, List<String>> byName) {

        /** 이 이름의 기본 찾는 말 — 없으면 빈 목록 */
        public List<String> keywordsFor(String name) {
            if (name == null) {
                return List.of();
            }
            return byName.getOrDefault(name.strip(), List.of());
        }
    }
}
