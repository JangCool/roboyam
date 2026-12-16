package com.community.batch.service;

import com.community.batch.config.BatchProperties;
import com.community.batch.core.BatchLockService;
import com.community.batch.core.WorkerHeartbeats;
import com.community.stock.service.StockLiveCollector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 주식 페이지 실시간 수집(하이퍼리퀴드 — 키 없음)의 「언제 돌릴지」 — 관리자 서버, {@code irobit.stock.live-poll-millis}(기본 30초 — 화면이 가장 자주 읽는 곳이 홈 주식 띠 60초라 그 절반, 2026-12-16 5초에서 늘림)마다 한 바퀴
 * (api 에는 예약이 없다 — 배치는 admin 또는 pg_cron 에서만). 한 바퀴의 일(받기 · 추정가 계산 · 가격 튐 거르기 · 몰아 쓰기)은 shared {@link StockLiveCollector} 가 한다.
 *
 * <ul>
 *   <li>{@code irobit.batch.enabled=false} 인 서버, 상시 작업 스위치({@link WorkerSwitches})가 꺼진 동안은 돌지 않는다(시세는 쌓이지 않고 값만 멈춘다).</li>
 *   <li>배치를 켠 관리자 서버가 여럿이어도 DB 어드바이저리 잠금({@link BatchLockService}, 키 {@value StockLiveCollector#WORKER_KEY})으로 한 바퀴는 한 곳에서만 돈다 — 잡지 못한
 *       서버는 그 바퀴를 건너뛰고 -1({@code AiMemberScheduler} 와 같은 방식, 배치 합치기 2026-12-16). 쓰기는 UPSERT 라 겹쳐도 결과는 같지만 외부 호출을 서버 수만큼 하지 않게 한다.</li>
 *   <li>바퀴마다 워커 기록({@code worker_heartbeats}, 키 {@value StockLiveCollector#WORKER_KEY}) — 출처 하나가 실패해도 나머지는 쓰고 성공으로 남긴다(실패 출처는 경고 로그).</li>
 * </ul>
 */
@Component
public class StockLiveScheduler {

    private static final Logger log = LoggerFactory.getLogger(StockLiveScheduler.class);

    private final BatchProperties properties;
    private final StockLiveCollector collector;
    private final WorkerHeartbeats heartbeats;
    private final BatchLockService locks;
    private final WorkerSwitches switches;

    public StockLiveScheduler(BatchProperties properties, StockLiveCollector collector, WorkerHeartbeats heartbeats, BatchLockService locks, WorkerSwitches switches) {
        this.properties = properties;
        this.collector = collector;
        this.heartbeats = heartbeats;
        this.locks = locks;
        this.switches = switches;
    }

    /** @return 이번 바퀴에 쓴 항목 수(배치를 끈 서버·상시 작업 스위치가 꺼졌거나 다른 서버가 도는 중이면 -1) */
    @Scheduled(initialDelayString = "${irobit.stock.live-poll-millis:30000}", fixedDelayString = "${irobit.stock.live-poll-millis:30000}")
    public int tick() {
        if (!properties.enabled() || !switches.isOn(StockLiveCollector.WORKER_KEY)) {
            return -1;
        }
        try (BatchLockService.BatchLock lock = locks.tryAcquire(StockLiveCollector.WORKER_KEY).orElse(null)) {
            if (lock == null) {
                return -1; // 다른 관리자 서버가 돌고 있다
            }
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
