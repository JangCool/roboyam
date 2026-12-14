package com.community.pioneer.repository.master;

import com.community.pioneer.dto.PioneerBadge;
import com.community.pioneer.entity.PioneerEntryEntity;
import com.community.pioneer.entity.PioneerHighlightEntity;
import com.community.pioneer.entity.PioneerStatus;
import com.community.pioneer.entity.QPioneerEntryEntity;
import com.community.pioneer.entity.QPioneerHighlightEntity;
import com.community.post.entity.PostEntity;
import com.community.post.entity.QPostEntity;
import com.community.user.entity.QUserEntity;
import com.community.user.entity.UserStatus;
import com.community.zconfiguration.jpa.IrobitRepositoryQDSL;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Repository;

/**
 * 개척자 줄·강조의 묶음 읽기(pioneer-history-contract) — 모두 QueryDSL. 트랜잭션은 부르는 서비스가 연다. 줄 순서를 바꾸는 쓰기는 게시판 잠금({@code PioneerQueueService}) 아래에서만 한다.
 */
@Repository
public class PioneerQueries extends IrobitRepositoryQDSL {

    private static final QPioneerEntryEntity E = QPioneerEntryEntity.pioneerEntryEntity;
    private static final QPioneerHighlightEntity H = QPioneerHighlightEntity.pioneerHighlightEntity;
    private static final QPostEntity P = QPostEntity.postEntity;

    private final EntityManager entityManager;

    public PioneerQueries(JPAQueryFactory query, EntityManager entityManager) {
        super(query);
        this.entityManager = entityManager;
    }

    /**
     * 그 게시판의 개척자 줄을 트랜잭션 끝까지 잠근다 — 줄 서기·순위 다시 세기·내려놓기·박탈·탈퇴·확정이 게시판마다 한 줄로 선다(API 서버 2~3대).
     *
     * <p>Native SQL 인 이유: {@code pg_advisory_xact_lock} 은 PostgreSQL 함수다(처음 줄을 넣을 때는 잠글 행이 없다 — MemberAddressStore 와 같은 사유).
     */
    public void lockBoard(long boardId) {
        entityManager.createNativeQuery("SELECT pg_advisory_xact_lock(hashtext(?1))::text").setParameter(1, "pioneer:" + boardId).getSingleResult();
    }

    /**
     * 그 회원의 강조를 트랜잭션 끝까지 잠근다 — 「한 번에 한 글」·한 달 횟수가 두 요청에서 함께 새지 않게(API 서버 2~3대).
     *
     * <p>Native SQL 인 이유: {@code pg_advisory_xact_lock} 은 PostgreSQL 함수다(잠글 행이 없을 수 있다).
     */
    public void lockHighlights(long userId) {
        entityManager.createNativeQuery("SELECT pg_advisory_xact_lock(hashtext(?1))::text").setParameter(1, "pioneer-hl:" + userId).getSingleResult();
    }

    /** 게시판마다 자리 주인 수·대기 명단 수 */
    public record BoardCounts(long holders, long waiting) {
        public static final BoardCounts NONE = new BoardCounts(0, 0);
    }

    // ── 줄 ──────────────────────────────────────────────────────────────

    /** 그 게시판의 살아 있는 줄(대기·확정·전설) — 줄 순서(queued_at, id) */
    public List<PioneerEntryEntity> ranked(long boardId) {
        return query.selectFrom(E).where(E.boardId.eq(boardId), E.status.in(PioneerStatus.RANKED)).orderBy(E.queuedAt.asc(), E.id.asc()).fetch();
    }

    /** 그 게시판의 줄 전부(끝난 줄·무효 포함) — 순위 있는 줄 먼저(순위 차례), 그 뒤 줄 순서 */
    public List<PioneerEntryEntity> allOfBoard(long boardId) {
        return query.selectFrom(E).where(E.boardId.eq(boardId)).orderBy(E.rank.asc().nullsLast(), E.queuedAt.asc(), E.id.asc()).fetch();
    }

    /** 그 게시판에 그 회원의 무효가 아닌 줄이 있는가(살아 있거나 내려놓음·박탈·전설 — 다시 서지 못한다) */
    public Optional<PioneerEntryEntity> nonVoid(long boardId, long userId) {
        return Optional.ofNullable(query.selectFrom(E).where(E.boardId.eq(boardId), E.userId.eq(userId), E.status.ne(PioneerStatus.VOID)).fetchFirst());
    }

    /**
     * 그 회원의 살아 있는 글 수(줄 서기 최소 글 수 — V352) — 지우지 않았고 공개이며 신고 숨김이 아닌 글({@link PostEntity#isGoneAt}·{@link PostEntity#isHiddenAt} 과 같은 뜻),
     * 게시판·익명 여부와 상관없이. 예약 삭제 시각은 보지 않는다(드문 경우 — 확정 판정이 다시 본다).
     *
     * @param excludePostId 세지 않을 글(이미 만든 줄 서는 글 — 부르는 쪽이 +1 한다). 없으면 null
     */
    public long livePostsOf(long userId, Long excludePostId, Instant now) {
        var where = P.authorId.eq(userId).and(P.deletedAt.isNull()).and(P.status.eq(PostEntity.PUBLISHED))
                .and(P.hiddenAt.isNull().or(P.hiddenUntil.isNotNull().and(P.hiddenUntil.loe(now))));
        if (excludePostId != null) {
            where = where.and(P.id.ne(excludePostId));
        }
        Long n = query.select(P.id.count()).from(P).where(where).fetchOne();
        return n == null ? 0 : n;
    }

    /** 그 회원이 자리 주인(순위 1~slots, 대기·확정)인 게시판 수 */
    public long heldSlots(long userId, int slots) {
        Long n = query.select(E.id.count()).from(E).where(E.userId.eq(userId), E.status.in(PioneerStatus.OPEN), E.rank.loe(slots)).fetchOne();
        return n == null ? 0 : n;
    }

    /** 그 회원의 진행 중인 줄(대기·확정) — 게시판 차례 없이 줄 순서 */
    public List<PioneerEntryEntity> openOfUser(long userId) {
        return query.selectFrom(E).where(E.userId.eq(userId), E.status.in(PioneerStatus.OPEN)).orderBy(E.queuedAt.asc(), E.id.asc()).fetch();
    }

    /** 줄 하나의 열쇠 — 잠그기 전에 엔티티를 읽지 않으려고(잠근 뒤 읽어야 최신이다) */
    public record Ref(long id, long boardId, Instant queuedAt) {
    }

    /** 대기(PENDING) 줄의 열쇠 — 줄 순서 키셋({@code afterQueuedAt}, {@code afterId}) 다음부터 {@code limit} 개 */
    public List<Ref> pending(Instant afterQueuedAt, long afterId, int limit) {
        var where = E.status.eq(PioneerStatus.PENDING);
        if (afterQueuedAt != null) {
            where = where.and(E.queuedAt.gt(afterQueuedAt).or(E.queuedAt.eq(afterQueuedAt).and(E.id.gt(afterId))));
        }
        return query.select(com.querydsl.core.types.Projections.constructor(Ref.class, E.id, E.boardId, E.queuedAt)).from(E).where(where)
                .orderBy(E.queuedAt.asc(), E.id.asc()).limit(limit).fetch();
    }

    /** 그 회원의 진행 중인 줄(대기·확정)의 열쇠 */
    public List<Ref> openRefsOfUser(long userId) {
        return query.select(com.querydsl.core.types.Projections.constructor(Ref.class, E.id, E.boardId, E.queuedAt)).from(E)
                .where(E.userId.eq(userId), E.status.in(PioneerStatus.OPEN)).orderBy(E.queuedAt.asc(), E.id.asc()).fetch();
    }

    /** 진행 중인 줄(대기·확정)이 남은 탈퇴 회원(탈퇴 완료 훅이 놓친 것 — 배치가 쓸어 담는다) */
    public List<Long> goneUsersWithOpenEntries(int limit) {
        QUserEntity u = QUserEntity.userEntity;
        return query.select(E.userId).distinct().from(E).join(u).on(u.id.eq(E.userId))
                .where(E.status.in(PioneerStatus.OPEN), u.status.eq(UserStatus.WITHDRAWN).or(u.deletedAt.isNotNull())).limit(limit).fetch();
    }

    /** 그 줄의 게시판(없으면 빈) — 잠그기 전에 */
    public Optional<Long> boardOf(long entryId) {
        return Optional.ofNullable(query.select(E.boardId).from(E).where(E.id.eq(entryId)).fetchFirst());
    }

    /** 그 게시판들의 자리 주인 수(순위 ≤ slots)·대기 명단 수(순위 > slots) */
    public Map<Long, BoardCounts> counts(Collection<Long> boardIds, int slots) {
        Map<Long, BoardCounts> out = new HashMap<>();
        if (boardIds.isEmpty()) {
            return out;
        }
        NumberExpression<Long> holders = new CaseBuilder().when(E.rank.loe(slots)).then(1L).otherwise(0L).sum();
        NumberExpression<Long> waiting = new CaseBuilder().when(E.rank.gt(slots)).then(1L).otherwise(0L).sum();
        for (Tuple t : query.select(E.boardId, holders, waiting).from(E).where(E.boardId.in(boardIds), E.status.in(PioneerStatus.RANKED)).groupBy(E.boardId).fetch()) {
            Long h = t.get(holders);
            Long w = t.get(waiting);
            out.put(t.get(E.boardId), new BoardCounts(h == null ? 0 : h, w == null ? 0 : w));
        }
        return out;
    }

    /** 줄이 하나라도 있는 게시판 ID(게시판 이름 사본 맞추기) */
    public List<Long> boardsWithEntries() {
        return query.select(E.boardId).distinct().from(E).fetch();
    }

    /** 그 게시판 줄의 게시판 이름 사본을 지금 이름으로(다르면) — 바꾼 줄 수 */
    public long renameBoard(long boardId, String name) {
        return query.update(E).set(E.boardNameSnapshot, name).where(E.boardId.eq(boardId), E.boardNameSnapshot.ne(name)).execute();
    }

    /**
     * 작성자 줄의 개척자 표시 — 그 게시판에서 그 회원들 중 자리 주인(순위 1~slots)이고 확정·전설인 줄. 대기(확정 전)는 표시하지 않는다.
     */
    public Map<Long, PioneerBadge> badges(long boardId, Collection<Long> userIds, int slots) {
        Map<Long, PioneerBadge> out = new HashMap<>();
        if (userIds.isEmpty()) {
            return out;
        }
        for (Tuple t : query.select(E.userId, E.rank, E.status).from(E)
                .where(E.boardId.eq(boardId), E.userId.in(userIds), E.status.in(PioneerStatus.CONFIRMED, PioneerStatus.DEAD), E.rank.loe(slots)).fetch()) {
            int rank = t.get(E.rank);
            out.put(t.get(E.userId), new PioneerBadge(rank, rank == 1, t.get(E.status) == PioneerStatus.DEAD));
        }
        return out;
    }

    /** 그 회원들 중 전설이 된 개척자의 박제 닉네임(회원 ID → 닉네임 — 박제가 없으면 빠진다) */
    public Map<Long, String> legendNames(Collection<Long> userIds) {
        Map<Long, String> out = new HashMap<>();
        if (userIds.isEmpty()) {
            return out;
        }
        for (Tuple t : query.select(E.userId, E.nicknameSnapshot).from(E).where(E.userId.in(userIds), E.status.eq(PioneerStatus.DEAD), E.nicknameSnapshot.isNotNull()).fetch()) {
            out.putIfAbsent(t.get(E.userId), t.get(E.nicknameSnapshot));
        }
        return out;
    }

    /** 박제 닉네임(전설이 된 개척자)인가 — 대소문자 무시 */
    public boolean legendNickname(String nickname) {
        if (nickname == null || nickname.isBlank()) {
            return false;
        }
        return query.selectOne().from(E).where(E.status.eq(PioneerStatus.DEAD), E.nicknameSnapshot.lower().eq(nickname.strip().toLowerCase(Locale.ROOT))).fetchFirst() != null;
    }

    // ── 강조 ─────────────────────────────────────────────────────────────

    /** 그 글들 중 지금 강조 중인 글 ID */
    public Set<Long> highlightedPosts(Collection<Long> postIds, Instant now) {
        if (postIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(query.select(H.postId).from(H).where(H.postId.in(postIds), H.endedAt.isNull(), H.endsAt.gt(now)).fetch());
    }

    /** 그 줄의 끝나지 않은 강조 */
    public Optional<PioneerHighlightEntity> activeOfEntry(long entryId) {
        return Optional.ofNullable(query.selectFrom(H).where(H.entryId.eq(entryId), H.endedAt.isNull()).fetchFirst());
    }

    /** 그 회원의 끝나지 않은 강조들 */
    public List<PioneerHighlightEntity> activeOfUser(long userId) {
        return query.selectFrom(H).where(H.userId.eq(userId), H.endedAt.isNull()).fetch();
    }

    /** 그 글의 끝나지 않은 강조 */
    public Optional<PioneerHighlightEntity> activeOfPost(long postId) {
        return Optional.ofNullable(query.selectFrom(H).where(H.postId.eq(postId), H.endedAt.isNull()).fetchFirst());
    }

    /** {@code since} 뒤에 시작한 강조 수(끈 것 포함 — 한 달 횟수) */
    public long usedSince(long userId, Instant since) {
        Long n = query.select(H.id.count()).from(H).where(H.userId.eq(userId), H.startedAt.goe(since)).fetchOne();
        return n == null ? 0 : n;
    }

    /** 끝나지 않은 강조 전부(배치 — 기간 끝·숨김 정리). 수가 적다(회원마다 한 번에 하나) */
    public List<PioneerHighlightEntity> allActive() {
        return query.selectFrom(H).where(H.endedAt.isNull()).orderBy(H.endsAt.asc(), H.id.asc()).fetch();
    }
}
