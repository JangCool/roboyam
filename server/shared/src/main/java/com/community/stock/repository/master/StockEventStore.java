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

    /** {@code from}~{@code to}(양 끝 포함) */
    public List<StockEventEntity> between(LocalDate from, LocalDate to, int limit) {
        return query.selectFrom(E).where(E.eventDate.between(from, to)).orderBy(E.eventDate.asc(), E.eventAt.asc().nullsFirst(), E.id.asc()).limit(limit).fetch();
    }
}
