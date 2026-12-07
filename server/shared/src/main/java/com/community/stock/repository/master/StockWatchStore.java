package com.community.stock.repository.master;

import com.community.stock.entity.QStockWatchEntity;
import com.community.zconfiguration.jpa.IrobitRepositoryQDSL;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import org.springframework.stereotype.Repository;

/** 회원 관심 항목({@code stock_watchlist}, shared V300) 질의 — 넣기는 {@link StockWatchRepository#persist} */
@Repository
public class StockWatchStore extends IrobitRepositoryQDSL {

    private static final QStockWatchEntity W = QStockWatchEntity.stockWatchEntity;

    public StockWatchStore(JPAQueryFactory query) {
        super(query);
    }

    /** 담은 차례의 항목 키 */
    public List<String> keys(long userId) {
        return query.select(W.itemKey).from(W).where(W.userId.eq(userId)).orderBy(W.createdAt.asc(), W.itemKey.asc()).fetch();
    }

    public long delete(long userId, String itemKey) {
        return query.delete(W).where(W.userId.eq(userId), W.itemKey.eq(itemKey)).execute();
    }
}
