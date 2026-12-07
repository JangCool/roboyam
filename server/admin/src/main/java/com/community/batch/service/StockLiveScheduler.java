package com.community.batch.service;

import com.community.batch.config.BatchProperties;
import com.community.batch.core.WorkerHeartbeats;
import com.community.stock.service.StockLiveCollector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 주식 페이지 실시간 수집(하이퍼리퀴드 — 키 없음)의 「언제 돌릴지」 — 관리자 서버, {@code irobit.stock.live-poll-millis}(기본 5초)마다 한 바퀴
 * (api 에는 예약이 없다 — 배치는 admin 또는 pg_cron 에서만). 한 바퀴의 일(받기 · 추정가 계산 · 가격 튐 거르기 · 몰아 쓰기)은 shared {@link StockLiveCollector} 가 한다.
 *
 * <ul>
 *   <li>{@code irobit.batch.enabled=false} 인 서버는 돌지 않는다. 배치를 켠 관리자 서버가 여럿이면 모두 같은 값을 덮어쓴다(UPSERT — 결과가 같다).</li>
 *   <li>바퀴마다 워커 기록({@code worker_heartbeats}, 키 {@value StockLiveCollector#WORKER_KEY}) — 출처 하나가 실패해도 나머지는 쓰고 성공으로 남긴다(실패 출처는 경고 로그).</li>
 * </ul>
 */
@Component
public class StockLiveScheduler {

    private static final Logger log = LoggerFactory.getLogger(StockLiveScheduler.class);

    private final BatchProperties properties;
    private final StockLiveCollector collector;
    private final WorkerHeartbeats heartbeats;

    public StockLiveScheduler(BatchProperties properties, StockLiveCollector collector, WorkerHeartbeats heartbeats) {
        this.properties = properties;
        this.collector = collector;
        this.heartbeats = heartbeats;
    }

    /** @return 이번 바퀴에 쓴 항목 수(배치를 끈 서버면 -1) */
    @Scheduled(initialDelayString = "${irobit.stock.live-poll-millis:5000}", fixedDelayString = "${irobit.stock.live-poll-millis:5000}")
    public int tick() {
        if (!properties.enabled()) {
            return -1;
        }
        try {
            int written = collector.runOnce().written();
            heartbeats.success(StockLiveCollector.WORKER_KEY, written);
            return written;
        } catch (RuntimeException e) {
            log.error("주식 실시간 수집 한 바퀴가 실패했다 원인={}", e.getClass().getSimpleName());
            heartbeats.failure(StockLiveCollector.WORKER_KEY, e);
            return 0;
        }
    }
}
