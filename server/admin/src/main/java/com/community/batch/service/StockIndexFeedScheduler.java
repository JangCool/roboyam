package com.community.batch.service;

import com.community.batch.config.BatchProperties;
import com.community.batch.core.BatchLockService;
import com.community.batch.core.WorkerHeartbeats;
import com.community.stock.service.StockIndexFeed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 주식 채팅 지수 소식(연합뉴스 증권 피드의 코스피 · 코스닥 개장 · 장종료, 뉴욕증시 마감 → 채팅 「지수」 카드)의 「언제 돌릴지」 — 관리자 서버, {@code irobit.stock.index-feed-millis}(기본 1분)마다 한 바퀴
 * (api 에는 예약이 없다 — 배치는 admin 또는 pg_cron 에서만). 한 바퀴의 일은 {@link StockIndexFeed} 가 한다.
 *
 * <ul>
 *   <li>{@code irobit.batch.enabled=false} 인 서버, 상시 작업 스위치({@link WorkerSwitches})가 꺼진 동안은 돌지 않는다(카드가 올라가지 않는다 — 켰을 때 {@value StockIndexFeed#FRESH_MINUTES}분 안 기사만 올린다).</li>
 *   <li>관리자 서버가 여럿이어도 DB 어드바이저리 잠금({@link BatchLockService}, 키 {@value StockIndexFeed#WORKER_KEY})으로 한 바퀴는 한 곳에서만 돈다 — 잡지 못한 서버는 건너뛰고 -1.
 *       같은 카드가 두 번 올라가지 않는 것은 잠금이 아니라 {@code stock_chat_index_posts} 의 PK 가 막는다.</li>
 *   <li>바퀴마다 워커 기록({@code worker_heartbeats}, 키 {@value StockIndexFeed#WORKER_KEY}) — 피드 받기 실패는 경고 로그만 남기고 0건 성공으로 둔다(다음 바퀴에 다시 받는다).</li>
 * </ul>
 */
@Component
public class StockIndexFeedScheduler {

    private static final Logger log = LoggerFactory.getLogger(StockIndexFeedScheduler.class);

    private final BatchProperties properties;
    private final StockIndexFeed feed;
    private final WorkerHeartbeats heartbeats;
    private final BatchLockService locks;
    private final WorkerSwitches switches;

    public StockIndexFeedScheduler(BatchProperties properties, StockIndexFeed feed, WorkerHeartbeats heartbeats, BatchLockService locks, WorkerSwitches switches) {
        this.properties = properties;
        this.feed = feed;
        this.heartbeats = heartbeats;
        this.locks = locks;
        this.switches = switches;
    }

    /** @return 이번 바퀴에 올린 카드 수(배치를 끈 서버·상시 작업 스위치가 꺼졌거나 다른 서버가 도는 중이면 -1) */
    @Scheduled(initialDelayString = "${irobit.stock.index-feed-millis:60000}", fixedDelayString = "${irobit.stock.index-feed-millis:60000}")
    public int tick() {
        if (!properties.enabled() || !switches.isOn(StockIndexFeed.WORKER_KEY)) {
            return -1;
        }
        try (BatchLockService.BatchLock lock = locks.tryAcquire(StockIndexFeed.WORKER_KEY).orElse(null)) {
            if (lock == null) {
                return -1; // 다른 관리자 서버가 돌고 있다
            }
            int added = feed.runOnce();
            heartbeats.success(StockIndexFeed.WORKER_KEY, added);
            return added;
        } catch (RuntimeException e) {
            log.error("주식 채팅 지수 소식 한 바퀴가 실패했다 원인={}", e.getClass().getSimpleName());
            heartbeats.failure(StockIndexFeed.WORKER_KEY, e);
            return 0;
        }
    }
}
