package com.community.stock.repository.master;

import com.community.stock.entity.QStockKospiFgiEntity;
import com.community.stock.entity.StockKospiFgiEntity;
import com.community.zconfiguration.jpa.IrobitRepositoryQDSL;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.sql.Date;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 코스피 공포·탐욕 자체 지수({@code stock_kospi_fgi}, shared V308) 읽기·쓰기. 읽기는 QueryDSL(공개 사이트 서버 여러 대), 쓰기는 관리자 서버의 하루 배치만 한다.
 *
 * <p>Native SQL 로 남긴 것: 몰아 쓰기({@code INSERT … ON CONFLICT … DO UPDATE} 를 JDBC {@code batchUpdate} 로) — 처음 한 번은 지난 기록 수백 줄을 한꺼번에 넣고,
 * 그 뒤엔 최근 몇 줄을 다시 계산해 덮어쓴다(멱등).
 */
@Repository
public class StockKospiFgiStore extends IrobitRepositoryQDSL {

    private static final QStockKospiFgiEntity K = QStockKospiFgiEntity.stockKospiFgiEntity;

    /** 한 시점 쓰기 — 지수·점수는 모자라면 null */
    public record FgiWrite(LocalDate date, String session, double price, Double funding, Double value, Integer momentum, Integer volatility, Integer strength,
                           Integer fundingScore, Integer fx, Instant computedAt) {
    }

    private final JdbcTemplate jdbc;

    public StockKospiFgiStore(JPAQueryFactory query, DataSource dataSource) {
        super(query);
        this.jdbc = new JdbcTemplate(dataSource);
    }

    /** {@code from} 이후 모든 시점(날짜 · DAY → NIGHT 차례) */
    public List<StockKospiFgiEntity> since(LocalDate from) {
        return query.selectFrom(K).where(K.sessionDate.goe(from)).orderBy(K.sessionDate.asc(), K.session.asc()).fetch();
    }

    /** 지수가 있는 최근 {@code limit} 시점(최근 차례 — 같은 날이면 NIGHT 가 먼저) */
    public List<StockKospiFgiEntity> latestWithValue(int limit) {
        return query.selectFrom(K).where(K.value.isNotNull()).orderBy(K.sessionDate.desc(), K.session.desc()).limit(limit).fetch();
    }

    /** {@code from}~{@code to} 의 정규장 마감(DAY) 지수(날짜 차례 — 지수가 있는 줄만) */
    public List<StockKospiFgiEntity> daysWithValue(LocalDate from, LocalDate to) {
        return query.selectFrom(K).where(K.session.eq("DAY"), K.value.isNotNull(), K.sessionDate.goe(from), K.sessionDate.loe(to)).orderBy(K.sessionDate.asc()).fetch();
    }

    /** 시점 덮어쓰기 */
    public void upsert(List<FgiWrite> rows) {
        if (rows.isEmpty()) {
            return;
        }
        jdbc.batchUpdate("""
                INSERT INTO stock_kospi_fgi (session_date, session, price, funding, value, momentum_score, volatility_score, strength_score, funding_score, fx_score, computed_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (session_date, session) DO UPDATE SET price = EXCLUDED.price, funding = EXCLUDED.funding, value = EXCLUDED.value,
                    momentum_score = EXCLUDED.momentum_score, volatility_score = EXCLUDED.volatility_score, strength_score = EXCLUDED.strength_score,
                    funding_score = EXCLUDED.funding_score, fx_score = EXCLUDED.fx_score, computed_at = EXCLUDED.computed_at
                """, rows, rows.size(), (ps, r) -> {
            ps.setDate(1, Date.valueOf(r.date()));
            ps.setString(2, r.session());
            ps.setDouble(3, r.price());
            setDouble(ps, 4, r.funding());
            setDouble(ps, 5, r.value());
            setInt(ps, 6, r.momentum());
            setInt(ps, 7, r.volatility());
            setInt(ps, 8, r.strength());
            setInt(ps, 9, r.fundingScore());
            setInt(ps, 10, r.fx());
            ps.setTimestamp(11, Timestamp.from(r.computedAt()));
        });
    }

    private static void setDouble(java.sql.PreparedStatement ps, int i, Double v) throws java.sql.SQLException {
        if (v == null) {
            ps.setNull(i, Types.NUMERIC);
        } else {
            ps.setDouble(i, v);
        }
    }

    private static void setInt(java.sql.PreparedStatement ps, int i, Integer v) throws java.sql.SQLException {
        if (v == null) {
            ps.setNull(i, Types.SMALLINT);
        } else {
            ps.setInt(i, v);
        }
    }
}
