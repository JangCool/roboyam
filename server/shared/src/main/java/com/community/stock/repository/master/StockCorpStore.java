package com.community.stock.repository.master;

import com.community.stock.entity.QStockCorpEntity;
import com.community.stock.entity.StockCorpEntity;
import com.community.zconfiguration.jpa.IrobitRepositoryQDSL;
import com.querydsl.core.types.Projections;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Repository;

/**
 * 국내 상장사({@code stock_corps}, shared V314) 질의 — 읽기는 공개 사이트 서버(채팅 종목 찾기·종목 칩 이름·보내기 검사), 확인 결과 쓰기는 관리자 서버의 {@code stock-corp-sync} 배치.
 */
@Repository
public class StockCorpStore extends IrobitRepositoryQDSL {

    private static final QStockCorpEntity C = QStockCorpEntity.stockCorpEntity;

    /** 이름 한 줄(프로젝션) */
    public record CorpName(String stockCode, String name, String nameEn) {
    }

    public StockCorpStore(JPAQueryFactory query) {
        super(query);
    }

    /** 모든 줄(엔티티 — 배치가 같은 트랜잭션에서 변경 감지로 고친다, 약 3,900줄) */
    public List<StockCorpEntity> all() {
        return query.selectFrom(C).fetch();
    }

    /** 상장 중인 회사 전부(약 2,700줄 — 공개 사이트 서버가 메모리에 잠시 둔다) */
    public List<CorpName> listed() {
        return query.select(Projections.constructor(CorpName.class, C.stockCode, C.name, C.nameEn)).from(C).where(C.listed.isTrue()).fetch();
    }

    /** 종목코드 → 이름(상장 여부와 상관없이 — 이미 붙은 메시지의 칩) */
    public List<CorpName> names(Collection<String> stockCodes) {
        if (stockCodes.isEmpty()) {
            return List.of();
        }
        return query.select(Projections.constructor(CorpName.class, C.stockCode, C.name, C.nameEn)).from(C).where(C.stockCode.in(stockCodes)).fetch();
    }

    /** 상장 중인가 */
    public boolean isListed(String stockCode) {
        return query.selectOne().from(C).where(C.stockCode.eq(stockCode), C.listed.isTrue()).fetchFirst() != null;
    }

    /** 상장 중인 회사 수 */
    public long countListed() {
        Long n = query.select(C.count()).from(C).where(C.listed.isTrue()).fetchOne();
        return n == null ? 0 : n;
    }

    /** 기업개황 확인 결과 쓰기 — 법인구분·상장 여부·확인 시각 */
    public long markChecked(String stockCode, String corpCls, boolean listed, Instant now) {
        return query.update(C).set(C.corpCls, corpCls).set(C.listed, listed).set(C.checkedAt, now).set(C.updatedAt, now)
                .where(C.stockCode.eq(stockCode)).execute();
    }
}
