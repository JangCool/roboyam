package com.community.history.repository.master;

import com.community.history.entity.HistoryCorrectionEntity;
import com.community.history.entity.HistoryEntryEntity;
import com.community.history.entity.HistoryKind;
import com.community.history.entity.QHistoryCorrectionEntity;
import com.community.history.entity.QHistoryEntryBoardEntity;
import com.community.history.entity.QHistoryEntryEntity;
import com.community.groupbuy.entity.GroupBuyStatus;
import com.community.groupbuy.entity.QGroupBuyEntity;
import com.community.post.entity.PostEntity;
import com.community.post.entity.QPostEntity;
import com.community.user.entity.QUserEntity;
import com.community.zconfiguration.jpa.IrobitRepositoryQDSL;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Repository;

/** 역사관 기록 읽기(pioneer-history-contract) — 연표(키셋), 열쇠, 정정, 게시판 기록 수. 모두 QueryDSL */
@Repository
public class HistoryQueries extends IrobitRepositoryQDSL {

    private static final QHistoryEntryEntity H = QHistoryEntryEntity.historyEntryEntity;
    private static final QHistoryEntryBoardEntity HB = QHistoryEntryBoardEntity.historyEntryBoardEntity;
    private static final QHistoryCorrectionEntity C = QHistoryCorrectionEntity.historyCorrectionEntity;

    public HistoryQueries(JPAQueryFactory query) {
        super(query);
    }

    /** 그 열쇠의 기록 */
    public Optional<HistoryEntryEntity> byKey(String key) {
        return Optional.ofNullable(query.selectFrom(H).where(H.milestoneKey.eq(key)).fetchFirst());
    }

    /**
     * 연표 한 쪽 — 종류(비면 전체)·게시판(null 이면 전체)·숨김 포함 여부. 정렬 (occurred_at, id) 내림(asc 면 오름), 커서 다음부터 {@code limit} 개.
     */
    public List<HistoryEntryEntity> page(Set<HistoryKind> kinds, Long boardId, boolean includeHidden, Instant cursorAt, Long cursorId, int limit, boolean asc) {
        BooleanBuilder where = new BooleanBuilder();
        if (!kinds.isEmpty()) {
            where.and(H.kind.in(kinds));
        }
        if (boardId != null) {
            where.and(JPAExpressions.selectOne().from(HB).where(HB.entryId.eq(H.id), HB.boardId.eq(boardId)).exists());
        }
        if (!includeHidden) {
            where.and(H.hidden.isFalse());
        }
        if (cursorAt != null && cursorId != null) {
            where.and(asc ? H.occurredAt.gt(cursorAt).or(H.occurredAt.eq(cursorAt).and(H.id.gt(cursorId)))
                    : H.occurredAt.lt(cursorAt).or(H.occurredAt.eq(cursorAt).and(H.id.lt(cursorId))));
        }
        return query.selectFrom(H).where(where)
                .orderBy(asc ? H.occurredAt.asc() : H.occurredAt.desc(), asc ? H.id.asc() : H.id.desc()).limit(limit).fetch();
    }

    /** 그 기록들의 정정 — 덧붙인 차례 */
    public List<HistoryCorrectionEntity> corrections(Collection<Long> entryIds) {
        if (entryIds.isEmpty()) {
            return List.of();
        }
        return query.selectFrom(C).where(C.entryId.in(entryIds)).orderBy(C.createdAt.asc(), C.id.asc()).fetch();
    }

    /** 그 게시판에 걸린 보이는 기록 수 */
    public long countForBoard(long boardId) {
        Long n = query.select(H.id.count()).from(H).where(H.hidden.isFalse(), JPAExpressions.selectOne().from(HB).where(HB.entryId.eq(H.id), HB.boardId.eq(boardId)).exists())
                .fetchOne();
        return n == null ? 0 : n;
    }

    /** 그 게시판의 가장 이른 게시판 열림 기록 시각 */
    public Optional<Instant> openedAt(long boardId) {
        return Optional.ofNullable(query.select(H.occurredAt.min()).from(H)
                .where(H.kind.eq(HistoryKind.BOARD_OPEN), JPAExpressions.selectOne().from(HB).where(HB.entryId.eq(H.id), HB.boardId.eq(boardId)).exists()).fetchOne());
    }

    // ── 자동 기록 후보(배치) ─────────────────────────────────────────────────

    /** 그 게시판의 첫 글 — 공개(PUBLISHED)·지워지지 않음·소모임 글 아님·비밀글 아님 중 가장 먼저 쓴 글 */
    public Optional<PostEntity> firstPost(long boardId) {
        QPostEntity p = QPostEntity.postEntity;
        return Optional.ofNullable(query.selectFrom(p)
                .where(p.boardId.eq(boardId), p.status.eq(PostEntity.PUBLISHED), p.deletedAt.isNull(), p.groupId.isNull(), p.secret.isFalse())
                .orderBy(p.createdAt.asc(), p.id.asc()).fetchFirst());
    }

    /** 그 게시판의 보이는 글 수(공개·지워지지 않음·소모임 글 아님) — 게시판 연혁 카드 */
    public long postCount(long boardId) {
        QPostEntity p = QPostEntity.postEntity;
        Long n = query.select(p.id.count()).from(p).where(p.boardId.eq(boardId), p.status.eq(PostEntity.PUBLISHED), p.deletedAt.isNull(), p.groupId.isNull()).fetchOne();
        return n == null ? 0 : n;
    }

    /** n 번째로 가입한 회원의 가입 시각(없으면 빈 — 아직 n 명이 안 됐다) */
    public Optional<Instant> nthMemberAt(long n) {
        QUserEntity u = QUserEntity.userEntity;
        return Optional.ofNullable(query.select(u.createdAt).from(u).orderBy(u.createdAt.asc(), u.id.asc()).offset(n - 1).limit(1).fetchFirst());
    }

    /** n 번째로 쓴 공개 글(소모임 글 제외, 지운 글 포함 — 그때 쓰인 글 수)의 시각 */
    public Optional<Instant> nthPostAt(long n) {
        QPostEntity p = QPostEntity.postEntity;
        return Optional.ofNullable(query.select(p.createdAt).from(p).where(p.status.eq(PostEntity.PUBLISHED), p.groupId.isNull())
                .orderBy(p.createdAt.asc(), p.id.asc()).offset(n - 1).limit(1).fetchFirst());
    }

    /** 첫 공동구매가 열린 시각 — 임시저장·취소 밖에서 가장 이른 시작 */
    public Optional<Instant> firstGroupBuyAt() {
        QGroupBuyEntity g = QGroupBuyEntity.groupBuyEntity;
        return Optional.ofNullable(query.select(g.startAt.min()).from(g).where(g.status.notIn(GroupBuyStatus.DRAFT, GroupBuyStatus.CANCELED), g.startAt.isNotNull()).fetchOne());
    }
}
