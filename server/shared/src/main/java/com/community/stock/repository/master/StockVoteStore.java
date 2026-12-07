package com.community.stock.repository.master;

import com.community.stock.entity.QStockVoteBallotEntity;
import com.community.stock.entity.QStockVoteEntity;
import com.community.stock.entity.StockVoteChoice;
import com.community.stock.entity.StockVoteEntity;
import com.community.user.entity.QProfileEntity;
import com.community.user.entity.QUserEntity;
import com.community.user.entity.UserStatus;
import com.community.zconfiguration.jpa.IrobitRepositoryQDSL;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 오늘의 투표({@code stock_votes})·회원 투표({@code stock_vote_ballots}) 질의, shared V300. 공개 사이트 서버는 만들기·투표·결과 읽기, 관리자 배치는 판정을 한다.
 *
 * <p>Native SQL 로 남긴 것: 그날 투표 만들기와 회원 투표 넣기({@code INSERT … ON CONFLICT DO NOTHING} — 같은 날·같은 회원이 동시에 와도 한 줄, 넣었는지를 건수로 안다).
 */
@Repository
public class StockVoteStore extends IrobitRepositoryQDSL {

    private static final QStockVoteEntity V = QStockVoteEntity.stockVoteEntity;
    private static final QStockVoteBallotEntity BALLOT = QStockVoteBallotEntity.stockVoteBallotEntity;
    private static final QProfileEntity PROFILE = QProfileEntity.profileEntity;
    private static final QUserEntity USER = QUserEntity.userEntity;

    /** 적중왕 한 줄 */
    public record LeaderRow(long userId, String nickname, long hits, long total) {
    }

    /** 맞힌 수 · 판정된 투표 수 */
    public record Tally(long hits, long total) {
    }

    private final JdbcTemplate jdbc;

    public StockVoteStore(JPAQueryFactory query, DataSource dataSource) {
        super(query);
        this.jdbc = new JdbcTemplate(dataSource);
    }

    public Optional<StockVoteEntity> byDate(LocalDate date) {
        return Optional.ofNullable(query.selectFrom(V).where(V.voteDate.eq(date)).fetchOne());
    }

    /** 그날 투표가 없으면 만든다(이미 있으면 그대로 — 동시에 와도 한 줄) */
    public void createIfAbsent(long id, LocalDate date, LocalDate target, String question, Instant now) {
        jdbc.update("INSERT INTO stock_votes (id, vote_date, target_date, question, created_at) VALUES (?, ?, ?, ?, ?) ON CONFLICT (vote_date) DO NOTHING", id,
                Date.valueOf(date), Date.valueOf(target), question, Timestamp.from(now));
    }

    /** 회원 투표 넣기 — 넣었으면 true, 이미 있으면 false */
    public boolean insertBallot(long voteId, long userId, StockVoteChoice choice, Instant now) {
        return jdbc.update("INSERT INTO stock_vote_ballots (vote_id, user_id, choice, created_at) VALUES (?, ?, ?, ?) ON CONFLICT (vote_id, user_id) DO NOTHING", voteId,
                userId, choice.name(), Timestamp.from(now)) == 1;
    }

    public Optional<StockVoteChoice> ballotChoice(long voteId, long userId) {
        return Optional.ofNullable(query.select(BALLOT.choice).from(BALLOT).where(BALLOT.voteId.eq(voteId), BALLOT.userId.eq(userId)).fetchOne());
    }

    /** 고른 쪽 수 하나 올리기 */
    public void increment(long voteId, StockVoteChoice choice) {
        var update = query.update(V).where(V.id.eq(voteId));
        if (choice == StockVoteChoice.UP) {
            update.set(V.upCount, V.upCount.add(1));
        } else {
            update.set(V.downCount, V.downCount.add(1));
        }
        update.execute();
    }

    /** 수를 직접 넣는다(local 시드 전용) */
    public void seedCounts(long voteId, int up, int down) {
        query.update(V).set(V.upCount, up).set(V.downCount, down).where(V.id.eq(voteId)).execute();
    }

    /** 가장 최근에 판정된 투표 */
    public Optional<StockVoteEntity> lastSettled() {
        return Optional.ofNullable(query.selectFrom(V).where(V.result.isNotNull()).orderBy(V.voteDate.desc()).fetchFirst());
    }

    /** 판정할 날({@code target_date})이 {@code upTo} 이전인데 아직 판정하지 않은 투표(오래된 차례) */
    public List<StockVoteEntity> unsettled(LocalDate upTo) {
        return query.selectFrom(V).where(V.result.isNull(), V.targetDate.loe(upTo)).orderBy(V.voteDate.asc()).fetch();
    }

    /** 판정 결과를 회원 투표에 — 무효면 그대로(null) 둔다 */
    public long markHits(long voteId, StockVoteChoice result) {
        if (result == StockVoteChoice.VOID) {
            return 0;
        }
        return query.update(BALLOT).set(BALLOT.hit, new CaseBuilder().when(BALLOT.choice.eq(result)).then(true).otherwise(false)).where(BALLOT.voteId.eq(voteId))
                .execute();
    }

    /** {@code from}~{@code to}(투표한 날, 양 끝 포함) 적중 상위 — 맞힌 수 많은 차례, 같으면 투표 수 적은 차례. 탈퇴·지운 회원은 뺀다 */
    public List<LeaderRow> leaders(LocalDate from, LocalDate to, int limit) {
        NumberExpression<Long> hits = new CaseBuilder().when(BALLOT.hit.isTrue()).then(1L).otherwise(0L).sum();
        NumberExpression<Long> total = BALLOT.hit.count();
        return query.select(Projections.constructor(LeaderRow.class, BALLOT.userId, PROFILE.nickname, hits, total)).from(BALLOT)
                .join(V).on(V.id.eq(BALLOT.voteId))
                .join(USER).on(USER.id.eq(BALLOT.userId))
                .join(PROFILE).on(PROFILE.userId.eq(BALLOT.userId))
                .where(V.voteDate.between(from, to), BALLOT.hit.isNotNull(), USER.status.ne(UserStatus.WITHDRAWN), USER.deletedAt.isNull())
                .groupBy(BALLOT.userId, PROFILE.nickname)
                .having(hits.gt(0L))
                .orderBy(hits.desc(), total.asc(), BALLOT.userId.asc())
                .limit(limit).fetch();
    }

    /** 한 회원의 {@code from}~{@code to} 적중 */
    public Tally tally(long userId, LocalDate from, LocalDate to) {
        NumberExpression<Long> hits = new CaseBuilder().when(BALLOT.hit.isTrue()).then(1L).otherwise(0L).sum();
        var row = query.select(hits, BALLOT.hit.count()).from(BALLOT).join(V).on(V.id.eq(BALLOT.voteId))
                .where(BALLOT.userId.eq(userId), V.voteDate.between(from, to), BALLOT.hit.isNotNull()).fetchOne();
        if (row == null) {
            return new Tally(0, 0);
        }
        Long h = row.get(0, Long.class);
        Long t = row.get(1, Long.class);
        return new Tally(h == null ? 0 : h, t == null ? 0 : t);
    }

    /** 한 회원의 투표 한 줄(기록용) */
    public record BallotRow(long voteId, StockVoteChoice choice, Boolean hit) {
    }

    /** 투표 기록 — {@code before}(없으면 끝없이) 앞의 투표, 최근 차례로 {@code limit} 줄. {@code votedOnly} 면 한 사람 이상 투표한 날만 */
    public List<StockVoteEntity> history(LocalDate before, boolean votedOnly, int limit) {
        var where = new com.querydsl.core.BooleanBuilder();
        if (before != null) {
            where.and(V.voteDate.lt(before));
        }
        if (votedOnly) {
            where.and(V.upCount.add(V.downCount).gt(0));
        }
        return query.selectFrom(V).where(where).orderBy(V.voteDate.desc()).limit(limit).fetch();
    }

    /** 한 회원이 이 투표들에 낸 표 */
    public List<BallotRow> ballots(long userId, java.util.Collection<Long> voteIds) {
        if (voteIds.isEmpty()) {
            return List.of();
        }
        return query.select(Projections.constructor(BallotRow.class, BALLOT.voteId, BALLOT.choice, BALLOT.hit)).from(BALLOT)
                .where(BALLOT.userId.eq(userId), BALLOT.voteId.in(voteIds)).fetch();
    }

    /** {@code from}~{@code to}(투표한 날, 양 끝 포함)에 한 번이라도 투표한 회원 수 */
    public long participants(LocalDate from, LocalDate to) {
        Long n = query.select(BALLOT.userId.countDistinct()).from(BALLOT).join(V).on(V.id.eq(BALLOT.voteId)).where(V.voteDate.between(from, to)).fetchOne();
        return n == null ? 0 : n;
    }

    /** 한 회원의 최근 판정된 투표의 적중(최근 차례) — 연속 적중 셈 */
    public List<Boolean> recentHits(long userId, int limit) {
        return query.select(BALLOT.hit).from(BALLOT).join(V).on(V.id.eq(BALLOT.voteId)).where(BALLOT.userId.eq(userId), BALLOT.hit.isNotNull())
                .orderBy(V.voteDate.desc()).limit(limit).fetch();
    }
}
