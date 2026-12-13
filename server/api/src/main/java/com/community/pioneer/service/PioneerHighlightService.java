package com.community.pioneer.service;

import com.community.pioneer.dto.PioneerSettings;
import com.community.pioneer.dto.response.PioneerHighlightStartedView;
import com.community.pioneer.dto.response.PioneerHighlightStatusView;
import com.community.pioneer.entity.PioneerEntryEntity;
import com.community.pioneer.entity.PioneerHighlightEntity;
import com.community.pioneer.entity.PioneerStatus;
import com.community.pioneer.exception.PioneerException;
import com.community.pioneer.repository.master.PioneerHighlightRepository;
import com.community.pioneer.repository.master.PioneerQueries;
import com.community.post.entity.PostEntity;
import com.community.post.repository.master.PostRepository;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 개척자 강조(pioneer-history-contract 규칙 10) — 확정된 자리 주인이 자기가 개척자인 게시판의 자기 글 하나를 highlightDays 동안 목록에서 색으로 강조한다. 한 사람에 한 번에 한 글,
 * 한 달(1일 KST 리필) highlightPerMonth 번(끈 것도 한 번). 켜기·끄기는 회원마다 어드바이저리 잠금({@link PioneerQueries#lockHighlights}) 아래.
 */
@Service
public class PioneerHighlightService {

    private final PioneerSettingsReader settings;
    private final PioneerQueries queries;
    private final PioneerHighlightRepository highlights;
    private final PostRepository posts;
    private final PublicPioneerService pioneers;
    private final SnowflakeIdGenerator ids;
    private final Clock clock;

    public PioneerHighlightService(PioneerSettingsReader settings, PioneerQueries queries, PioneerHighlightRepository highlights, PostRepository posts,
                                   PublicPioneerService pioneers, SnowflakeIdGenerator ids, ObjectProvider<Clock> clocks) {
        this.settings = settings;
        this.queries = queries;
        this.highlights = highlights;
        this.posts = posts;
        this.pioneers = pioneers;
        this.ids = ids;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /** 이 글에 강조를 켤 수 있는가 · 지금 강조 중인가 · 남은 횟수(비로그인이면 모두 거짓·0) */
    @Transactional(readOnly = true)
    public PioneerHighlightStatusView status(String postIdText, Long userId) {
        PioneerSettings s = settings.current();
        Instant now = clock.instant();
        long postId = PublicPioneerService.parseId(postIdText);
        Optional<PioneerHighlightEntity> mine = queries.activeOfPost(postId).filter(h -> h.activeAt(now));
        if (userId == null) {
            return new PioneerHighlightStatusView(false, mine.isPresent(), mine.map(PioneerHighlightEntity::getEndsAt).orElse(null), 0);
        }
        int left = pioneers.highlightLeft(userId, s, now);
        PostEntity post = posts.findById(postId).orElse(null);
        boolean seat = post != null && s.enabled() && seatOf(post, userId, s, now).isPresent();
        boolean otherActive = queries.activeOfUser(userId).stream().anyMatch(h -> h.activeAt(now) && h.getPostId() != postId);
        boolean active = mine.isPresent() && mine.get().getUserId() == userId;
        return new PioneerHighlightStatusView(seat && !otherActive && !active && left > 0, mine.isPresent(), mine.map(PioneerHighlightEntity::getEndsAt).orElse(null), left);
    }

    /** 켜기 — 403 PIONEER_HIGHLIGHT_NOT_ALLOWED · 409 PIONEER_HIGHLIGHT_ACTIVE(다른 글 강조 중 · 이 글 이미 강조 중) · 409 PIONEER_HIGHLIGHT_NONE_LEFT */
    @Transactional
    public PioneerHighlightStartedView start(String postIdText, long userId) {
        PioneerSettings s = settings.current();
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        long postId = PublicPioneerService.parseId(postIdText);
        PostEntity post = posts.findById(postId).orElseThrow(PioneerException::highlightNotAllowed);
        if (!s.enabled()) {
            throw PioneerException.highlightNotAllowed();
        }
        queries.lockHighlights(userId);
        PioneerEntryEntity entry = seatOf(post, userId, s, now).orElseThrow(PioneerException::highlightNotAllowed);
        List<PioneerHighlightEntity> open = queries.activeOfUser(userId);
        for (PioneerHighlightEntity h : open) {
            if (h.activeAt(now)) {
                throw PioneerException.highlightActive();
            }
            h.end(PioneerHighlightEntity.EXPIRED, h.getEndsAt()); // 기간이 지났는데 배치가 아직 정리하지 않은 줄
        }
        if (pioneers.highlightLeft(userId, s, now) <= 0) {
            throw PioneerException.highlightNoneLeft();
        }
        Instant endsAt = now.plus(Duration.ofDays(s.highlightDays()));
        highlights.persist(PioneerHighlightEntity.start(ids.nextId(), entry.getId(), userId, post.getBoardId(), postId, now, endsAt));
        return new PioneerHighlightStartedView(endsAt);
    }

    /** 끄기 — 내 글의 끝나지 않은 강조. 없으면 404 PIONEER_HIGHLIGHT_NOT_FOUND. 끈 것도 한 번 쓴 것으로 센다 */
    @Transactional
    public void stop(String postIdText, long userId) {
        long postId = PublicPioneerService.parseId(postIdText);
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        queries.lockHighlights(userId);
        PioneerHighlightEntity h = queries.activeOfPost(postId).filter(x -> x.getUserId() == userId && x.activeAt(now))
                .orElseThrow(PioneerException::highlightNotFound);
        h.end(PioneerHighlightEntity.OFF, now);
    }

    /** 그 글로 강조할 수 있는 자리 — 내 글 · 살아 있는 글(지움·숨김 아님) · 그 게시판의 확정 자리 주인 */
    private Optional<PioneerEntryEntity> seatOf(PostEntity post, long userId, PioneerSettings s, Instant now) {
        if (post.getAuthorId() == null || post.getAuthorId() != userId || post.isAnonymous() || post.isGroupPost() || post.isGoneAt(now) || post.isHiddenAt(now)) {
            return Optional.empty();
        }
        return queries.nonVoid(post.getBoardId(), userId)
                .filter(e -> e.getStatus() == PioneerStatus.CONFIRMED && e.getRank() != null && e.getRank() <= s.slots());
    }
}
