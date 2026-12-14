package com.community.irobittalk.service;

import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.BoardCatalog;
import com.community.irobittalk.entity.IrobitTalkCandidateEntity;
import com.community.irobittalk.exception.IrobitTalkSuggestionLimitException;
import com.community.irobittalk.repository.master.IrobitTalkCandidateRepository;
import com.community.irobittalk.repository.master.IrobitTalkQueries;
import com.community.post.entity.PostEntity;
import com.community.post.repository.master.PostRepository;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.message.MessageRef;
import com.community.zconfiguration.time.ServiceTime;
import java.time.Clock;
import java.time.Instant;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원의 「IROBIT 한 줄 토크」 질문 제안(irobit-talk-contract) — 관리자 후보함(출처 MEMBER · 검토 대기)에 들어간다.
 * 회원만(비로그인은 보안 설정이 401) · 1~100자 · 한 사람 하루(한국 시각) {@value #DAILY_MAX}개(넘으면 429 {@code IROBIT_TALK_SUGGESTION_LIMIT}).
 * 지금 보던 글이 한 줄 토크 글이면 그 글의 게시판과 (홈 가젯 기준) 주제를 붙인다.
 */
@Service
public class IrobitTalkSuggestionService {

    public static final int DAILY_MAX = 5;

    private final IrobitTalkCandidateRepository candidates;
    private final IrobitTalkQueries queries;
    private final IrobitTalkTopics topics;
    private final PostRepository posts;
    private final BoardCatalog catalog;
    private final SnowflakeIdGenerator ids;
    private final Clock clock;

    public IrobitTalkSuggestionService(IrobitTalkCandidateRepository candidates, IrobitTalkQueries queries, IrobitTalkTopics topics, PostRepository posts,
                                       BoardCatalog catalog, SnowflakeIdGenerator ids, ObjectProvider<Clock> clocks) {
        this.candidates = candidates;
        this.queries = queries;
        this.topics = topics;
        this.posts = posts;
        this.catalog = catalog;
        this.ids = ids;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /** @return 새 후보 ID */
    @Transactional
    public long suggest(long memberId, String rawBody, String postIdText) {
        String body = rawBody == null ? "" : rawBody.strip();
        int len = body.codePointCount(0, body.length());
        if (len < IrobitTalk.BODY_MIN || len > IrobitTalk.BODY_MAX) {
            throw ValidationException.of("body", new MessageRef("irobitTalk.body.length", IrobitTalk.BODY_MIN, IrobitTalk.BODY_MAX));
        }
        Instant now = clock.instant();
        queries.lockMemberSuggestions(memberId);
        Instant dayStart = ServiceTime.dateOf(now).atStartOfDay(ServiceTime.ZONE).toInstant();
        if (candidates.countByMemberIdAndCreatedAtGreaterThanEqual(memberId, dayStart) >= DAILY_MAX) {
            throw new IrobitTalkSuggestionLimitException(DAILY_MAX);
        }
        Long boardId = null;
        String topic = null;
        Long postId = parseId(postIdText);
        if (postId != null) {
            BoardCatalogSnapshot s = catalog.snapshot();
            PostEntity post = posts.findById(postId).orElse(null);
            EffectiveBoard b = post == null || post.getDeletedAt() != null ? null : s.board(post.getBoardId()).orElse(null);
            if (b != null && IrobitTalk.isTalkPrefix(b, post.getPrefixId())) {
                boardId = b.id();
                topic = IrobitTalk.topicOfBoard(topics.current(s), b.id()).orElse(null);
            }
        }
        IrobitTalkCandidateEntity row = IrobitTalkCandidateEntity.member(ids.nextId(), memberId, topic, body, boardId, now);
        candidates.persist(row);
        return row.getId();
    }

    private static Long parseId(String text) {
        if (text == null || !text.strip().matches("\\d{1,19}")) {
            return null;
        }
        try {
            return Long.parseLong(text.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
