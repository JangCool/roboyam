package com.community.stock.service;

import com.community.stock.dto.response.StockWatchlistView;
import com.community.stock.entity.StockWatchEntity;
import com.community.stock.exception.StockItemNotFoundException;
import com.community.stock.exception.StockWatchlistFullException;
import com.community.stock.repository.master.StockWatchRepository;
import com.community.stock.repository.master.StockWatchStore;
import com.community.user.repository.master.UserRepository;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ErrorCode;
import java.time.Clock;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원 관심 항목({@code GET·PUT·DELETE /api/stock/watchlist}) — 회원만(SecurityConfig), 한도 {@value #LIMIT}개(넘으면 409 {@code WATCHLIST_FULL}). 담기·빼기는 멱등이다.
 * 담기는 회원 행을 잠가 한도 검사와 넣기를 한 사람씩 한다(같은 회원이 여러 창에서 동시에 담아도 31개가 되지 않게 — 회원 행을 FK 로 가리키는 다른 넣기는 막지 않는다).
 */
@Service
@Transactional(readOnly = true)
public class StockWatchlistService {

    public static final int LIMIT = 30;

    private final StockWatchStore store;
    private final StockWatchRepository rows;
    private final UserRepository users;
    private final StockBoardService board;
    private final Clock clock;

    public StockWatchlistService(StockWatchStore store, StockWatchRepository rows, UserRepository users, StockBoardService board, ObjectProvider<Clock> clocks) {
        this.store = store;
        this.rows = rows;
        this.users = users;
        this.board = board;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    public StockWatchlistView list(long userId) {
        return new StockWatchlistView(store.keys(userId));
    }

    @Transactional
    public StockWatchlistView add(long userId, String key) {
        if (key == null || !board.exists(key)) {
            throw new StockItemNotFoundException();
        }
        users.findWithLockById(userId).orElseThrow(() -> new CommonException(ErrorCode.UNAUTHENTICATED));
        List<String> keys = store.keys(userId);
        if (keys.contains(key)) {
            return new StockWatchlistView(keys);
        }
        if (keys.size() >= LIMIT) {
            throw new StockWatchlistFullException(LIMIT);
        }
        rows.persist(StockWatchEntity.create(userId, key, clock.instant()));
        rows.flush();
        return new StockWatchlistView(store.keys(userId));
    }

    @Transactional
    public StockWatchlistView remove(long userId, String key) {
        if (key != null) {
            store.delete(userId, key);
        }
        return new StockWatchlistView(store.keys(userId));
    }
}
