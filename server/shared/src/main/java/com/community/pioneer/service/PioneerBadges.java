package com.community.pioneer.service;

import com.community.pioneer.dto.PioneerBadge;
import com.community.pioneer.dto.PioneerSettings;
import com.community.pioneer.repository.master.PioneerQueries;
import com.community.title.entity.MemberTitlePrefEntity;
import com.community.title.repository.master.MemberTitlePrefRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 작성자 줄의 개척자 깃발(pioneer-history-contract 규칙 11·12) — 그 게시판 목록 · 그 게시판 글 · 그 글의 댓글에서만. 표시 규칙을 서버가 적용한다:
 * {@code PIONEER_ONLY}(기본) = 깃발 + 대표 칭호 숨김 · {@code BOTH} = 둘 다 · {@code TITLE_ONLY} 또는 대표 칭호 「안 보이기」 = 깃발 없음. 기능이 꺼져 있으면 아무것도 없다.
 */
@Service
public class PioneerBadges {

    /** 깃발(회원 ID → 표시)과 대표 칭호를 숨길 회원 */
    public record Display(Map<Long, PioneerBadge> badges, Set<Long> hideTitle) {
        public static final Display NONE = new Display(Map.of(), Set.of());

        public PioneerBadge badge(Long userId) {
            return userId == null ? null : badges.get(userId);
        }

        public boolean hidesTitle(Long userId) {
            return userId != null && hideTitle.contains(userId);
        }
    }

    private final PioneerSettingsReader settings;
    private final PioneerQueries queries;
    private final MemberTitlePrefRepository prefs;

    public PioneerBadges(PioneerSettingsReader settings, PioneerQueries queries, MemberTitlePrefRepository prefs) {
        this.settings = settings;
        this.queries = queries;
        this.prefs = prefs;
    }

    /** 그 게시판에서 그 작성자들의 깃발 */
    @Transactional(readOnly = true)
    public Display forBoard(long boardId, Collection<Long> authorIds) {
        PioneerSettings s = settings.current();
        if (!s.enabled() || authorIds.isEmpty()) {
            return Display.NONE;
        }
        Map<Long, PioneerBadge> found = queries.badges(boardId, new HashSet<>(authorIds), s.slots());
        if (found.isEmpty()) {
            return Display.NONE;
        }
        Map<Long, MemberTitlePrefEntity> pref = prefs.findAllById(found.keySet()).stream().collect(Collectors.toMap(MemberTitlePrefEntity::getUserId, Function.identity()));
        Map<Long, PioneerBadge> badges = new HashMap<>();
        Set<Long> hide = new HashSet<>();
        for (Map.Entry<Long, PioneerBadge> e : found.entrySet()) {
            MemberTitlePrefEntity p = pref.get(e.getKey());
            String display = p == null ? MemberTitlePrefEntity.PIONEER_ONLY : p.getPioneerDisplay();
            if ((p != null && p.isHidden()) || MemberTitlePrefEntity.TITLE_ONLY.equals(display)) {
                continue;
            }
            badges.put(e.getKey(), e.getValue());
            if (MemberTitlePrefEntity.PIONEER_ONLY.equals(display)) {
                hide.add(e.getKey());
            }
        }
        return new Display(badges, hide);
    }

    /** 그 글들 중 지금 강조 중인 글(기능이 꺼져 있으면 없음) */
    @Transactional(readOnly = true)
    public Set<Long> highlighted(Collection<Long> postIds, Instant now) {
        if (postIds.isEmpty() || !settings.current().enabled()) {
            return Set.of();
        }
        return queries.highlightedPosts(postIds, now);
    }
}
