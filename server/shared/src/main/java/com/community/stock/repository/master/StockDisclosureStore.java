package com.community.stock.repository.master;

import com.community.stock.entity.QStockDisclosureEntity;
import com.community.stock.entity.QStockSettingsEntity;
import com.community.stock.entity.StockDisclosureEntity;
import com.community.stock.entity.StockSettingsEntity;
import com.community.zconfiguration.jpa.IrobitRepositoryQDSL;
import com.querydsl.core.BooleanBuilder;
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
 * 공시 소식 읽기·쓰기({@code stock_disclosures} · {@code stock_settings} 의 DART 키 암호문·마지막 수집 시각, shared V300). 읽기는 QueryDSL(공개 사이트 서버),
 * 쓰기는 관리자 서버만 한다(공시 배치 · 주식 설정의 키 저장·지우기).
 *
 * <p>Native SQL 로 남긴 것: 새 공시 넣기({@code INSERT … ON CONFLICT DO NOTHING} 를 JDBC {@code batchUpdate} 로 — 10분마다 같은 목록을 다시 받으므로
 * 이미 있는 접수번호는 건너뛰어 처음 본 시각을 지킨다) · DART 키·마지막 수집 시각 쓰기(설정 엔티티는 이 칸들을 쓰지 않게 막아 두어 운영자 설정 저장과 섞이지 않는다 —
 * 엔티티 저장은 모든 칸을 다시 쓰므로, 막지 않으면 설정 저장이 그 사이 바뀐 키를 되돌릴 수 있다).
 */
@Repository
public class StockDisclosureStore extends IrobitRepositoryQDSL {

    private static final QStockDisclosureEntity D = QStockDisclosureEntity.stockDisclosureEntity;
    private static final QStockSettingsEntity ST = QStockSettingsEntity.stockSettingsEntity;

    /** 새 공시 한 줄(쓰기) */
    public record DisclosureWrite(String rcpNo, String corpName, String stockCode, String reportNm, String kind, String pblntfTy, String corpCls,
                                  LocalDate rceptDt) {
    }

    private final JdbcTemplate jdbc;

    public StockDisclosureStore(JPAQueryFactory query, DataSource dataSource) {
        super(query);
        this.jdbc = new JdbcTemplate(dataSource);
    }

    /** 접수번호로 한 줄(채팅 인용 확인) — 보관 기간이 지나 지워졌으면 빈 값 */
    public Optional<StockDisclosureEntity> one(String rcpNo) {
        return Optional.ofNullable(query.selectFrom(D).where(D.rcpNo.eq(rcpNo)).fetchOne());
    }

    /** 최근 공시(처음 본 시각 · 접수번호 내림차순) */
    public List<StockDisclosureEntity> recent(int limit) {
        return query.selectFrom(D).orderBy(D.receivedAt.desc(), D.rcpNo.desc()).limit(limit).fetch();
    }

    /**
     * 공시 목록 한 쪽(처음 본 시각 · 접수번호 내림차순 — 색인 {@code stock_disclosures_received_idx} 차례).
     *
     * @param kind   이 종류만(null 이면 전체)
     * @param before 이 접수번호 줄보다 뒤(오래된) 줄만(null 이면 처음부터). 그 줄이 없으면(보관 기간이 지나 지워졌으면) 빈 목록 — 그보다 오래된 줄도 이미 지워졌다
     * @param limit  읽을 줄 수(다음 쪽이 있는지 보려면 쪽 크기 + 1)
     */
    public List<StockDisclosureEntity> page(String kind, String before, int limit) {
        BooleanBuilder where = new BooleanBuilder();
        if (kind != null) {
            where.and(D.kind.eq(kind));
        }
        if (before != null) {
            Instant at = query.select(D.receivedAt).from(D).where(D.rcpNo.eq(before)).fetchOne();
            if (at == null) {
                return List.of();
            }
            where.and(D.receivedAt.lt(at).or(D.receivedAt.eq(at).and(D.rcpNo.lt(before))));
        }
        return query.selectFrom(D).where(where).orderBy(D.receivedAt.desc(), D.rcpNo.desc()).limit(limit).fetch();
    }

    /** 공시 수집이 마지막으로 성공한 시각 */
    public Optional<Instant> collectedAt() {
        return Optional.ofNullable(query.select(ST.disclosureCollectedAt).from(ST).where(ST.id.eq(StockSettingsEntity.ID)).fetchOne());
    }

    /** DART 인증키 암호문(없으면 null) — 풀기는 {@code StockDartKeys} 가 한다 */
    public String dartKeyCipher() {
        return query.select(ST.dartKeyCipher).from(ST).where(ST.id.eq(StockSettingsEntity.ID)).fetchOne();
    }

    /** DART 인증키 암호문 저장 */
    public void saveDartKey(String cipher, long operatorId, Instant now) {
        jdbc.update("UPDATE stock_settings SET dart_key_cipher = ?, dart_key_updated_at = ?, dart_key_updated_by = ? WHERE id = ?", cipher, Timestamp.from(now), operatorId,
                StockSettingsEntity.ID);
    }

    /** DART 인증키 지우기 — 마지막 수집 시각도 지운다(공개 화면의 공시 카드가 숨는다). 키가 있었으면 true */
    public boolean clearDartKey(long operatorId, Instant now) {
        return jdbc.update("""
                UPDATE stock_settings SET dart_key_cipher = NULL, dart_key_updated_at = ?, dart_key_updated_by = ?, disclosure_collected_at = NULL
                WHERE id = ? AND dart_key_cipher IS NOT NULL""", Timestamp.from(now), operatorId, StockSettingsEntity.ID) > 0;
    }

    /** 새 공시 넣기 — 이미 있는 접수번호는 건너뛴다. 넣은 줄 수 */
    public int insertNew(List<DisclosureWrite> rows, Instant receivedAt) {
        if (rows.isEmpty()) {
            return 0;
        }
        Timestamp at = Timestamp.from(receivedAt);
        int[][] counts = jdbc.batchUpdate("""
                INSERT INTO stock_disclosures (rcp_no, corp_name, stock_code, report_nm, kind, pblntf_ty, corp_cls, rcept_dt, received_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT (rcp_no) DO NOTHING""", rows, rows.size(), (ps, r) -> {
            ps.setString(1, r.rcpNo());
            ps.setString(2, r.corpName());
            ps.setString(3, r.stockCode());
            ps.setString(4, r.reportNm());
            ps.setString(5, r.kind());
            ps.setString(6, r.pblntfTy());
            ps.setString(7, r.corpCls());
            ps.setDate(8, Date.valueOf(r.rceptDt()));
            ps.setTimestamp(9, at);
        });
        int n = 0;
        for (int[] batch : counts) {
            for (int c : batch) {
                n += Math.max(c, 0);
            }
        }
        return n;
    }

    /** 마지막 수집 성공 시각 쓰기 */
    public void markCollected(Instant at) {
        jdbc.update("UPDATE stock_settings SET disclosure_collected_at = ? WHERE id = ?", Timestamp.from(at), StockSettingsEntity.ID);
    }

    /** 처음 본 지 오래된 줄 지우기 */
    public long deleteBefore(Instant before) {
        return query.delete(D).where(D.receivedAt.lt(before)).execute();
    }
}
