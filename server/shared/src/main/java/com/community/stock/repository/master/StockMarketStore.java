package com.community.stock.repository.master;

import com.community.stock.entity.QStockBarEntity;
import com.community.stock.entity.QStockFearGreedEntity;
import com.community.stock.entity.QStockFxRateEntity;
import com.community.stock.entity.QStockItemEntity;
import com.community.stock.entity.QStockQuoteEntity;
import com.community.stock.entity.QStockSnapshotEntity;
import com.community.stock.entity.QStockTickEntity;
import com.community.stock.entity.StockItemEntity;
import com.community.stock.entity.StockQuoteEntity;
import com.community.zconfiguration.jpa.IrobitRepositoryQDSL;
import com.querydsl.core.types.Projections;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 시세 표 읽기·쓰기 — 항목({@code stock_items}) · 최신 값({@code stock_quotes}) · 일봉({@code stock_bars}) · 5분 흐름({@code stock_ticks}) ·
 * 마감 스냅샷({@code stock_snapshots}) · ECB 원/달러({@code stock_fx_rates}), shared V300.
 * 읽기는 QueryDSL(공개 사이트 서버 여러 대가 같은 표를 읽는다), 쓰기는 관리자 서버의 수집기만 한다.
 *
 * <p>Native SQL 로 남긴 것: 몰아 쓰기({@code INSERT … ON CONFLICT … DO UPDATE} 를 JDBC {@code batchUpdate} 로 — 몇 초마다 항목 수십 줄을 한 번에 덮어쓴다.
 * 줄이 없을 수도 있어 upsert 가 필요하고, 일봉의 고가·저가는 {@code GREATEST}·{@code LEAST} 로 DB 가 합친다) · 스냅샷 넣기({@code ON CONFLICT DO NOTHING} — 먼저 찍힌 값을 지킨다).
 */
@Repository
public class StockMarketStore extends IrobitRepositoryQDSL {

    private static final QStockItemEntity I = QStockItemEntity.stockItemEntity;
    private static final QStockQuoteEntity Q = QStockQuoteEntity.stockQuoteEntity;
    private static final QStockBarEntity B = QStockBarEntity.stockBarEntity;
    private static final QStockTickEntity T = QStockTickEntity.stockTickEntity;
    private static final QStockSnapshotEntity S = QStockSnapshotEntity.stockSnapshotEntity;
    private static final QStockFxRateEntity FX = QStockFxRateEntity.stockFxRateEntity;
    private static final QStockFearGreedEntity FG = QStockFearGreedEntity.stockFearGreedEntity;

    /** 일봉 한 칸(읽기) */
    public record BarRow(String key, LocalDate date, BigDecimal open, BigDecimal high, BigDecimal low, BigDecimal close, Long volume, BigDecimal changePct) {
    }

    /** 5분 흐름 한 칸(읽기) */
    public record TickRow(Instant at, BigDecimal value) {
    }

    /** 마감 스냅샷 한 줄(읽기) */
    public record SnapRow(String key, LocalDate date, BigDecimal value) {
    }

    /** 최신 값 쓰기 — 등락·기준은 기준 스냅샷이 없으면 null */
    public record LiveWrite(String key, double value, Double changePct, boolean checking, String source, Double refValue, LocalDate refDate) {
    }

    /** 마감 스냅샷 한 줄 쓰기({@code origin} = {@code LIVE}·{@code CANDLE}) */
    public record SnapWrite(String key, LocalDate date, double value, String origin) {
    }

    /** 공포·탐욕 하루 값(읽기) */
    public record FearGreedRow(LocalDate date, int value) {
    }

    /** 5분 칸 쓰기(지난 캔들로 메울 때) */
    public record TickWrite(String key, Instant at, double value) {
    }

    /** 일봉 한 칸 쓰기(덮어쓰기) */
    public record BarWrite(String key, LocalDate date, double open, double high, double low, double close, Long volume, Double changePct) {
    }

    /** 실시간 항목의 그날 봉·5분 칸에 더할 값 */
    public record PointWrite(String key, LocalDate date, Instant tickAt, double value) {
    }

    private final JdbcTemplate jdbc;

    public StockMarketStore(JPAQueryFactory query, DataSource dataSource) {
        super(query);
        this.jdbc = new JdbcTemplate(dataSource);
    }

    // ── 읽기 ──

    /** 항목 — 켜진 것만(또는 전부), 묶음 안 차례 */
    public List<StockItemEntity> items(boolean enabledOnly) {
        var q = query.selectFrom(I);
        if (enabledOnly) {
            q.where(I.enabled.isTrue());
        }
        return q.orderBy(I.groupKey.asc(), I.sortOrder.asc(), I.itemKey.asc()).fetch();
    }

    public List<StockQuoteEntity> quotes() {
        return query.selectFrom(Q).fetch();
    }

    /** 여러 항목의 {@code from} 이후 일봉(항목·날짜 차례) — 작은 선·실현 변동성 */
    public List<BarRow> barsSince(Collection<String> keys, LocalDate from) {
        if (keys.isEmpty()) {
            return List.of();
        }
        return query.select(barRow()).from(B).where(B.itemKey.in(keys), B.barDate.goe(from)).orderBy(B.itemKey.asc(), B.barDate.asc()).fetch();
    }

    /** 한 항목의 마지막 {@code limit} 일봉(오래된 차례) */
    public List<BarRow> lastBars(String key, int limit) {
        List<BarRow> rows = new ArrayList<>(query.select(barRow()).from(B).where(B.itemKey.eq(key)).orderBy(B.barDate.desc()).limit(limit).fetch());
        Collections.reverse(rows);
        return rows;
    }

    /** 한 항목의 그날 일봉 */
    public Optional<BarRow> bar(String key, LocalDate date) {
        return Optional.ofNullable(query.select(barRow()).from(B).where(B.itemKey.eq(key), B.barDate.eq(date)).fetchOne());
    }

    /** 한 항목의 {@code from} 이상 {@code to} 미만 5분 칸(시각 차례) */
    public List<TickRow> ticks(String key, Instant from, Instant to) {
        return query.select(Projections.constructor(TickRow.class, T.tickAt, T.value)).from(T).where(T.itemKey.eq(key), T.tickAt.goe(from), T.tickAt.lt(to))
                .orderBy(T.tickAt.asc()).fetch();
    }

    /** 항목마다 {@code from} 이후 가장 최근 마감 스냅샷 */
    public Map<String, SnapRow> latestSnapshots(Collection<String> keys, LocalDate from) {
        Map<String, SnapRow> out = new HashMap<>();
        if (keys.isEmpty()) {
            return out;
        }
        for (SnapRow r : query.select(snapRow()).from(S).where(S.itemKey.in(keys), S.snapDate.goe(from)).orderBy(S.snapDate.asc()).fetch()) {
            out.put(r.key(), r); // 날짜 차례라 마지막이 가장 최근
        }
        return out;
    }

    /** 한 항목의 {@code from}~{@code to} 마감 스냅샷(날짜 차례) */
    public List<SnapRow> snapshots(String key, LocalDate from, LocalDate to) {
        return query.select(snapRow()).from(S).where(S.itemKey.eq(key), S.snapDate.goe(from), S.snapDate.loe(to)).orderBy(S.snapDate.asc()).fetch();
    }

    /** 여러 항목의 {@code from} 이후 스냅샷이 있는 「항목@날짜」 — 빠진 날 메우기 */
    public List<SnapRow> snapshotsSince(Collection<String> keys, LocalDate from) {
        if (keys.isEmpty()) {
            return List.of();
        }
        return query.select(snapRow()).from(S).where(S.itemKey.in(keys), S.snapDate.goe(from)).fetch();
    }

    /** 가장 최근 ECB 원/달러 */
    public Optional<BigDecimal> latestUsdKrw() {
        return Optional.ofNullable(query.select(FX.usdKrw).from(FX).orderBy(FX.rateDate.desc()).fetchFirst());
    }

    /** {@code from} 이후 ECB 원/달러(날짜 차례) — 지난 일봉 환산은 그날 또는 그 앞 가장 가까운 고시를 쓴다 */
    public NavigableMap<LocalDate, Double> usdKrwSince(LocalDate from) {
        NavigableMap<LocalDate, Double> out = new TreeMap<>();
        query.select(FX.rateDate, FX.usdKrw).from(FX).where(FX.rateDate.goe(from)).fetch()
                .forEach(t -> out.put(t.get(FX.rateDate), t.get(FX.usdKrw).doubleValue()));
        return out;
    }

    /** 가장 오래된 ECB 원/달러 날짜(없으면 빈 값) */
    public Optional<LocalDate> firstFxDate() {
        return Optional.ofNullable(query.select(FX.rateDate.min()).from(FX).fetchOne());
    }

    /** 한 항목의 가장 오래된 일봉 날짜(없으면 빈 값) */
    public Optional<LocalDate> firstBarDate(String key) {
        return Optional.ofNullable(query.select(B.barDate.min()).from(B).where(B.itemKey.eq(key)).fetchOne());
    }

    /** 한 대상의 공포·탐욕 최근 {@code limit}일(최근 차례) */
    public List<FearGreedRow> fearGreed(String target, int limit) {
        return query.select(FG.indexDate, FG.value).from(FG).where(FG.target.eq(target)).orderBy(FG.indexDate.desc()).limit(limit).fetch().stream()
                .map(t -> new FearGreedRow(t.get(FG.indexDate), t.get(FG.value))).toList();
    }

    private static com.querydsl.core.types.ConstructorExpression<SnapRow> snapRow() {
        return Projections.constructor(SnapRow.class, S.itemKey, S.snapDate, S.value);
    }

    private static com.querydsl.core.types.ConstructorExpression<BarRow> barRow() {
        return Projections.constructor(BarRow.class, B.itemKey, B.barDate, B.open, B.high, B.low, B.close, B.volume, B.changePct);
    }

    // ── 쓰기(관리자 서버의 수집기) ──

    /** 최신 값 몰아 쓰기 — 등락과 그 기준(마감 스냅샷)을 함께 덮는다(기준이 없으면 null) */
    public void upsertLive(List<LiveWrite> rows, Instant now) {
        if (rows.isEmpty()) {
            return;
        }
        Timestamp at = Timestamp.from(now);
        jdbc.batchUpdate("INSERT INTO stock_quotes (item_key, value, change_pct, checking, source, ref_value, ref_date, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?) "
                        + "ON CONFLICT (item_key) DO UPDATE SET value = EXCLUDED.value, change_pct = EXCLUDED.change_pct, checking = EXCLUDED.checking, "
                        + "source = EXCLUDED.source, ref_value = EXCLUDED.ref_value, ref_date = EXCLUDED.ref_date, updated_at = EXCLUDED.updated_at",
                rows, rows.size(), (ps, r) -> {
                    ps.setString(1, r.key());
                    ps.setDouble(2, r.value());
                    setDouble(ps, 3, r.changePct());
                    ps.setBoolean(4, r.checking());
                    ps.setString(5, r.source());
                    setDouble(ps, 6, r.refValue());
                    if (r.refDate() == null) {
                        ps.setNull(7, Types.DATE);
                    } else {
                        ps.setDate(7, Date.valueOf(r.refDate()));
                    }
                    ps.setTimestamp(8, at);
                });
    }

    /** 마감 스냅샷 넣기 — 이미 있는 날은 그대로 둔다(먼저 찍힌 값) */
    public void insertSnapshots(List<SnapWrite> rows) {
        if (rows.isEmpty()) {
            return;
        }
        jdbc.batchUpdate("INSERT INTO stock_snapshots (item_key, snap_date, value, origin) VALUES (?, ?, ?, ?) ON CONFLICT (item_key, snap_date) DO NOTHING",
                rows, rows.size(), (ps, r) -> {
                    ps.setString(1, r.key());
                    ps.setDate(2, Date.valueOf(r.date()));
                    ps.setDouble(3, r.value());
                    ps.setString(4, r.origin());
                });
    }

    /** 5분 칸 덮어쓰기(지난 캔들로 메울 때) */
    public void upsertTicks(List<TickWrite> rows) {
        if (rows.isEmpty()) {
            return;
        }
        jdbc.batchUpdate("INSERT INTO stock_ticks (item_key, tick_at, value) VALUES (?, ?, ?) ON CONFLICT (item_key, tick_at) DO UPDATE SET value = EXCLUDED.value",
                rows, rows.size(), (ps, r) -> {
                    ps.setString(1, r.key());
                    ps.setTimestamp(2, Timestamp.from(r.at()));
                    ps.setDouble(3, r.value());
                });
    }

    /** 공포·탐욕 하루 값 덮어쓰기(날짜 → 0~100) */
    public void upsertFearGreed(String target, Map<LocalDate, Integer> rows) {
        if (rows.isEmpty()) {
            return;
        }
        List<Map.Entry<LocalDate, Integer>> list = List.copyOf(rows.entrySet());
        jdbc.batchUpdate("INSERT INTO stock_fear_greed (target, index_date, value) VALUES (?, ?, ?) ON CONFLICT (target, index_date) DO UPDATE SET value = EXCLUDED.value",
                list, list.size(), (ps, e) -> {
                    ps.setString(1, target);
                    ps.setDate(2, Date.valueOf(e.getKey()));
                    ps.setInt(3, e.getValue());
                });
    }

    /** ECB 원/달러 덮어쓰기(날짜 → 값) */
    public void upsertUsdKrw(Map<LocalDate, Double> rows) {
        if (rows.isEmpty()) {
            return;
        }
        List<Map.Entry<LocalDate, Double>> list = List.copyOf(rows.entrySet());
        jdbc.batchUpdate("INSERT INTO stock_fx_rates (rate_date, usd_krw) VALUES (?, ?) ON CONFLICT (rate_date) DO UPDATE SET usd_krw = EXCLUDED.usd_krw",
                list, list.size(), (ps, e) -> {
                    ps.setDate(1, Date.valueOf(e.getKey()));
                    ps.setDouble(2, e.getValue());
                });
    }

    /** 실시간 항목의 그날 봉(시가 = 첫 값 · 고가/저가 합침 · 종가 = 마지막 값)과 5분 칸(마지막 값) 갱신 */
    public void touchPoints(List<PointWrite> rows, boolean ticks) {
        if (rows.isEmpty()) {
            return;
        }
        jdbc.batchUpdate("INSERT INTO stock_bars (item_key, bar_date, open, high, low, close, volume, change_pct) VALUES (?, ?, ?, ?, ?, ?, NULL, NULL) "
                        + "ON CONFLICT (item_key, bar_date) DO UPDATE SET high = GREATEST(stock_bars.high, EXCLUDED.high), low = LEAST(stock_bars.low, EXCLUDED.low), "
                        + "close = EXCLUDED.close",
                rows, rows.size(), (ps, r) -> {
                    ps.setString(1, r.key());
                    ps.setDate(2, Date.valueOf(r.date()));
                    ps.setDouble(3, r.value());
                    ps.setDouble(4, r.value());
                    ps.setDouble(5, r.value());
                    ps.setDouble(6, r.value());
                });
        if (!ticks) {
            return;
        }
        jdbc.batchUpdate("INSERT INTO stock_ticks (item_key, tick_at, value) VALUES (?, ?, ?) ON CONFLICT (item_key, tick_at) DO UPDATE SET value = EXCLUDED.value",
                rows, rows.size(), (ps, r) -> {
                    ps.setString(1, r.key());
                    ps.setTimestamp(2, Timestamp.from(r.tickAt()));
                    ps.setDouble(3, r.value());
                });
    }

    /** 일봉 덮어쓰기(거래소 캔들로 받은 지난 흐름) */
    public void upsertBars(List<BarWrite> rows) {
        if (rows.isEmpty()) {
            return;
        }
        jdbc.batchUpdate("INSERT INTO stock_bars (item_key, bar_date, open, high, low, close, volume, change_pct) VALUES (?, ?, ?, ?, ?, ?, ?, ?) "
                        + "ON CONFLICT (item_key, bar_date) DO UPDATE SET open = EXCLUDED.open, high = EXCLUDED.high, low = EXCLUDED.low, close = EXCLUDED.close, "
                        + "volume = EXCLUDED.volume, change_pct = EXCLUDED.change_pct",
                rows, rows.size(), (ps, r) -> {
                    ps.setString(1, r.key());
                    ps.setDate(2, Date.valueOf(r.date()));
                    ps.setDouble(3, r.open());
                    ps.setDouble(4, r.high());
                    ps.setDouble(5, r.low());
                    ps.setDouble(6, r.close());
                    if (r.volume() == null) {
                        ps.setNull(7, Types.BIGINT);
                    } else {
                        ps.setLong(7, r.volume());
                    }
                    setDouble(ps, 8, r.changePct());
                });
    }

    /** {@code before} 보다 오래된 5분 칸 지우기 */
    public long deleteTicksBefore(Instant before) {
        return query.delete(T).where(T.tickAt.lt(before)).execute();
    }

    private static void setDouble(java.sql.PreparedStatement ps, int index, Double value) throws java.sql.SQLException {
        if (value == null) {
            ps.setNull(index, Types.NUMERIC);
        } else {
            ps.setDouble(index, value);
        }
    }
}
