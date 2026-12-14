package com.community.irobittalk.repository.master;

import com.community.comment.entity.CommentEntity;
import com.community.comment.entity.QCommentEntity;
import com.community.irobittalk.entity.IrobitTalkCandidateEntity;
import com.community.irobittalk.entity.QIrobitTalkCandidateEntity;
import com.community.post.entity.ContentFormat;
import com.community.post.entity.QPostEntity;
import com.community.post.repository.master.PostRepositoryQDSL;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.jpa.IrobitRepositoryQDSL;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/**
 * IROBIT 한 줄 토크 질의 — 질문 글(한 줄 토크 말머리 글) · 그 글의 최근 답(댓글) · 질문 후보 목록 · AI 초안 근거 글.
 *
 * <p><b>질문 글로 보이는 글</b>: 보이는 글({@link PostRepositoryQDSL#alive}) · 숨기지 않음({@link PostRepositoryQDSL#notHidden}) · 소모임 글 아님 · 비밀글 아님 · 19금 아님.
 * 말머리 ID 는 부르는 쪽이 게시판 카탈로그에서 고른다(공통 키 {@code IROBIT_TALK}).
 */
@Repository
public class IrobitTalkQueries extends IrobitRepositoryQDSL {

    private static final QPostEntity POST = QPostEntity.postEntity;
    private static final QCommentEntity COMMENT = QCommentEntity.commentEntity;
    private static final QIrobitTalkCandidateEntity CANDIDATE = QIrobitTalkCandidateEntity.irobitTalkCandidateEntity;

    private final EntityManager entityManager;

    public IrobitTalkQueries(JPAQueryFactory query, EntityManager entityManager) {
        super(query);
        this.entityManager = entityManager;
    }

    /** 질문 글 한 줄 */
    public record TalkPost(Long id, Long boardId, Long prefixId, Long authorId, String title, Integer commentCount, Instant createdAt) {

        public int comments() {
            return commentCount == null ? 0 : commentCount;
        }
    }

    /** AI 초안 근거 글 한 줄 */
    public record SourcePost(Long id, String title, String content, ContentFormat contentFormat, String contentText, Integer viewCount) {

        /** 본문의 보이는 글자 */
        public String plain() {
            return contentFormat == ContentFormat.HTML && contentText != null ? contentText : content == null ? "" : content;
        }

        public int views() {
            return viewCount == null ? 0 : viewCount;
        }
    }

    /** 질문 후보 한 쪽 */
    public record CandidatePage(List<IrobitTalkCandidateEntity> items, long total) {
    }

    /** 질문 글 한 쪽 */
    public record TalkPage(List<TalkPost> items, long total) {
    }

    private static BooleanExpression talkVisible(Collection<Long> prefixIds, Instant now) {
        return POST.prefixId.in(prefixIds).and(PostRepositoryQDSL.alive(POST, now)).and(PostRepositoryQDSL.notHidden(POST, now)).and(POST.groupId.isNull())
                .and(POST.secret.isFalse()).and(POST.adult.isFalse());
    }

    /**
     * 회원 한 명의 질문 제안을 줄 세운다(트랜잭션 끝까지) — 하루 한도 셈과 넣기가 겹치지 않게.
     * <p>Native SQL 인 이유: {@code pg_advisory_xact_lock} 은 PostgreSQL 함수다(잠글 줄이 아직 없다).
     */
    public void lockMemberSuggestions(long memberId) {
        entityManager.createNativeQuery("SELECT pg_advisory_xact_lock(hashtext(?1))::text").setParameter(1, "irobit-talk:" + memberId).getSingleResult();
    }

    /** 그 말머리들의 가장 최근 질문 글(없으면 빈 값) */
    public Optional<TalkPost> latest(Collection<Long> prefixIds, Instant now) {
        if (prefixIds == null || prefixIds.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(query.select(talkRow()).from(POST).where(talkVisible(prefixIds, now)).orderBy(POST.id.desc()).limit(1).fetchFirst());
    }

    /** 지난 질문 글(최신순) 한 쪽 */
    public TalkPage history(Collection<Long> prefixIds, long offset, int limit, Instant now) {
        if (prefixIds == null || prefixIds.isEmpty()) {
            return new TalkPage(List.of(), 0);
        }
        BooleanExpression where = talkVisible(prefixIds, now);
        Long total = query.select(POST.id.count()).from(POST).where(where).fetchOne();
        List<TalkPost> items = query.select(talkRow()).from(POST).where(where).orderBy(POST.id.desc()).offset(offset).limit(limit).fetch();
        return new TalkPage(items, total == null ? 0 : total);
    }

    /** 그 시각 뒤에 올라온 질문 글 제목(최신순, 최대 {@code limit}) — AI 초안이 겹치지 않게 */
    public List<String> titlesSince(Collection<Long> prefixIds, Instant since, int limit, Instant now) {
        if (prefixIds == null || prefixIds.isEmpty()) {
            return List.of();
        }
        return query.select(POST.title).from(POST)
                .where(POST.prefixId.in(prefixIds), POST.id.goe(SnowflakeIdGenerator.floorIdAt(since)), PostRepositoryQDSL.alive(POST, now))
                .orderBy(POST.id.desc()).limit(limit).fetch();
    }

    /** 글 하나의 최근 보이는 댓글(지우지 않음 · 숨기지 않음, 최신순, 최대 {@code limit}) */
    public List<CommentEntity> recentComments(long postId, int limit, Instant now) {
        return query.selectFrom(COMMENT)
                .where(COMMENT.postId.eq(postId), COMMENT.deletedAt.isNull(),
                        COMMENT.hiddenAt.isNull().or(COMMENT.hiddenUntil.isNotNull().and(COMMENT.hiddenUntil.loe(now))))
                .orderBy(COMMENT.id.desc()).limit(limit).fetch();
    }

    /**
     * AI 초안 근거 글 — 그 게시판에서 [{@code from}, {@code to}) 사이에 쓴 보이는 글 중 조회수 순 상위 {@code limit}. 고정 공지·비밀글·숨긴 글·19금·소모임 글과 {@code excludePrefixIds}
     * (공지·한 줄 토크 말머리) 글은 뺀다.
     */
    public List<SourcePost> topViewed(long boardId, Instant from, Instant to, Collection<Long> excludePrefixIds, int limit, Instant now) {
        BooleanExpression where = POST.boardId.eq(boardId).and(POST.id.goe(SnowflakeIdGenerator.floorIdAt(from))).and(POST.id.lt(SnowflakeIdGenerator.floorIdAt(to)))
                .and(PostRepositoryQDSL.alive(POST, now)).and(PostRepositoryQDSL.notHidden(POST, now)).and(POST.groupId.isNull()).and(POST.secret.isFalse())
                .and(POST.adult.isFalse()).and(POST.pinnedAt.isNull());
        if (excludePrefixIds != null && !excludePrefixIds.isEmpty()) {
            where = where.and(POST.prefixId.isNull().or(POST.prefixId.notIn(excludePrefixIds)));
        }
        return query.select(Projections.constructor(SourcePost.class, POST.id, POST.title, POST.content, POST.contentFormat, POST.contentText, POST.viewCount)).from(POST).where(where)
                .orderBy(POST.viewCount.desc(), POST.id.desc()).limit(limit).fetch();
    }

    /**
     * 질문 후보 한 쪽(최신순) — 출처({@code null} = 전체) · 주제({@code null} = 전체) · 상태.
     */
    public CandidatePage candidates(String source, String topic, String status, long offset, int limit) {
        BooleanExpression where = CANDIDATE.status.eq(status);
        if (source != null) {
            where = where.and(CANDIDATE.source.eq(source));
        }
        if (topic != null) {
            where = where.and(CANDIDATE.topic.eq(topic));
        }
        Long total = query.select(CANDIDATE.id.count()).from(CANDIDATE).where(where).fetchOne();
        List<IrobitTalkCandidateEntity> items = query.selectFrom(CANDIDATE).where(where).orderBy(CANDIDATE.id.desc()).offset(offset).limit(limit).fetch();
        return new CandidatePage(items, total == null ? 0 : total);
    }

    /** 그 상태·주제의 출처별 후보 수 — 출처 → 수 */
    public java.util.Map<String, Long> countsBySource(String topic, String status) {
        BooleanExpression where = CANDIDATE.status.eq(status);
        if (topic != null) {
            where = where.and(CANDIDATE.topic.eq(topic));
        }
        java.util.Map<String, Long> out = new java.util.HashMap<>();
        query.select(CANDIDATE.source, CANDIDATE.id.count()).from(CANDIDATE).where(where).groupBy(CANDIDATE.source).fetch()
                .forEach(t -> out.put(t.get(CANDIDATE.source), t.get(CANDIDATE.id.count())));
        return out;
    }

    private static com.querydsl.core.types.ConstructorExpression<TalkPost> talkRow() {
        return Projections.constructor(TalkPost.class, POST.id, POST.boardId, POST.prefixId, POST.authorId, POST.title, POST.commentCount, POST.createdAt);
    }
}
