package com.community.stock.repository.master;

import com.community.stock.entity.QStockEventEntity;
import com.community.stock.entity.StockEventEntity;
import com.community.zconfiguration.jpa.IrobitRepositoryQDSL;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Repository;

/** 경제 일정({@code stock_events}, shared V300) 질의 — 날짜 차례(같은 날은 시각 미정 먼저, 그다음 시각 차례) */
@Repository
public class StockEventStore extends IrobitRepositoryQDSL {

    private static final QStockEventEntity E = QStockEventEntity.stockEventEntity;

    public StockEventStore(JPAQueryFactory query) {
        super(query);
    }

    /** {@code from}~{@code to}(양 끝 포함) — 숨긴 줄(운영자가 지운 자동 줄)은 뺀다 */
    public List<StockEventEntity> between(LocalDate from, LocalDate to, int limit) {
        return query.selectFrom(E).where(E.eventDate.between(from, to), E.hidden.isFalse()).orderBy(E.eventDate.asc(), E.eventAt.asc().nullsFirst(), E.id.asc()).limit(limit).fetch();
    }

    /** 한 줄(숨긴 줄은 없다고 본다) — 「채팅에 인용」 확인 */
    public java.util.Optional<StockEventEntity> one(long id) {
        return java.util.Optional.ofNullable(query.selectFrom(E).where(E.id.eq(id), E.hidden.isFalse()).fetchFirst());
    }

    /**
     * 자동 채우기 배치가 맞춰 볼 줄 — {@code from}~{@code to}(양 끝 포함)의 모든 줄 + 키가 {@code keys} 중 하나인 줄(날짜가 범위 밖으로 옮겨진 자동 줄).
     * 범위는 올해·내년 정도라 수백 줄이다(엔티티 — 같은 트랜잭션에서 변경 감지로 고친다).
     */
    public List<StockEventEntity> forSync(LocalDate from, LocalDate to, java.util.Collection<String> keys) {
        return query.selectFrom(E).where(keys.isEmpty() ? E.eventDate.between(from, to) : E.eventDate.between(from, to).or(E.sourceKey.in(keys))).fetch();
    }
}
